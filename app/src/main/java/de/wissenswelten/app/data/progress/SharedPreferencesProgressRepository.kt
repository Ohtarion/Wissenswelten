package de.wissenswelten.app.data.progress

import android.content.Context
import android.content.SharedPreferences
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.progress.ProgressRepository
import de.wissenswelten.app.domain.progress.QuizAnswerSelection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

class SharedPreferencesProgressRepository(
    private val preferences: SharedPreferences
) : ProgressRepository {

    constructor(context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private val _progress = MutableStateFlow(readFromPreferences())
    override val progress: StateFlow<LearningProgress> = _progress.asStateFlow()

    override fun load(): LearningProgress {
        val loaded = readFromPreferences()
        _progress.value = loaded
        return loaded
    }

    fun loadLearningData(): LearningProgress = readFromPreferences(includeLegacyXp = false)

    override fun recordAnswer(selection: QuizAnswerSelection, xpPerCorrect: Int): LearningProgress {
        if (!selection.isCorrect) {
            return load()
        }
        var updated = load()
        addAnswerXp(xpPerCorrect) { updated = it }
        return updated
    }

    override fun addAnswerXp(amount: Int, update: (LearningProgress) -> Unit) {
        val next = readFromPreferences().let { it.copy(xp = Math.addExact(it.xp, amount.toLong())) }
        preferences.edit().putInt(KEY_XP, Math.toIntExact(next.xp)).apply()
        _progress.value = next
        update(next)
    }

    override fun finishLesson(lesson: Lesson, correctAnswers: Int, update: (LearningProgress) -> Unit) {
        val current = readFromPreferences()
        val alreadyAwarded = lesson.id in current.bonusAwardedLessonIds
        val completed = current.completedLessonIds + lesson.id
        val bonuses = current.bonusAwardedLessonIds + lesson.id
        val scores = current.bestQuizScores + (
            lesson.id to maxOf(current.bestQuizScores[lesson.id] ?: 0, correctAnswers)
        )
        val next = current.copy(
            xp = Math.addExact(current.xp, if (alreadyAwarded) 0L else lesson.completionBonus.toLong()),
            completedLessonIds = completed,
            bestQuizScores = scores,
            bonusAwardedLessonIds = bonuses
        )
        val scoreJson = JSONObject().apply { next.bestQuizScores.forEach { (id, value) -> put(id, value) } }
        preferences.edit()
            .putInt(KEY_XP, Math.toIntExact(next.xp))
            .putStringSet(KEY_COMPLETED, next.completedLessonIds)
            .putStringSet(KEY_BONUS_AWARDED, next.bonusAwardedLessonIds)
            .putString(KEY_BEST_SCORES, scoreJson.toString())
            .apply()
        _progress.value = next
        update(next)
    }

    fun saveLessonProgress(lesson: Lesson, correctAnswers: Int): LearningProgress {
        return saveLessonProgress(lesson.id, correctAnswers)
    }

    fun saveLessonProgress(lessonId: String, correctAnswers: Int): LearningProgress {
        val current = readFromPreferences(includeLegacyXp = false)
        val next = current.copy(
            completedLessonIds = current.completedLessonIds + lessonId,
            bestQuizScores = current.bestQuizScores + (
                lessonId to maxOf(current.bestQuizScores[lessonId] ?: 0, correctAnswers)
            ),
            bonusAwardedLessonIds = current.bonusAwardedLessonIds + lessonId
        )
        val scoreJson = JSONObject().apply { next.bestQuizScores.forEach { (id, value) -> put(id, value) } }
        val saved = preferences.edit()
            .putStringSet(KEY_COMPLETED, next.completedLessonIds)
            .putStringSet(KEY_BONUS_AWARDED, next.bonusAwardedLessonIds)
            .putString(KEY_BEST_SCORES, scoreJson.toString())
            .commit()
        check(saved) { "Lernfortschritt konnte nicht dauerhaft gespeichert werden." }
        _progress.value = next
        return next
    }

    private fun readFromPreferences(includeLegacyXp: Boolean = true): LearningProgress {
        val completed = preferences.getStringSet(KEY_COMPLETED, emptySet()).orEmpty()
            .map(::canonicalLessonId)
            .toSet()
        val scores = runCatching {
            val json = JSONObject(preferences.getString(KEY_BEST_SCORES, "{}") ?: "{}")
            buildMap {
                json.keys().forEach { oldId ->
                    val id = canonicalLessonId(oldId)
                    put(id, maxOf(get(id) ?: 0, json.optInt(oldId, 0)))
                }
            }
        }.getOrDefault(emptyMap())
        val storedBonuses = preferences.getStringSet(KEY_BONUS_AWARDED, null)
        val bonusIds = storedBonuses?.map(::canonicalLessonId)?.toSet() ?: completed
        return LearningProgress(
            xp = if (includeLegacyXp) preferences.getInt(KEY_XP, 0).toLong() else 0L,
            completedLessonIds = completed,
            bestQuizScores = scores,
            bonusAwardedLessonIds = bonusIds
        )
    }

    private fun canonicalLessonId(id: String): String = when (id) {
        // phys_v was used by an earlier release for the same speed lesson.
        "phys_v" -> "phys_motion"
        else -> id
    }

    companion object {
        const val PREFS_NAME = "learning"
        const val KEY_XP = "xp"
        const val KEY_COMPLETED = "completed"
        const val KEY_BEST_SCORES = "best_scores"
        const val KEY_BONUS_AWARDED = "bonus_awarded"
    }
}
