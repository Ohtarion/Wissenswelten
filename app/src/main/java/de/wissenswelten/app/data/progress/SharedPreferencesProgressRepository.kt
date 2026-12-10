package de.wissenswelten.app.data.progress

import android.content.Context
import org.json.JSONObject
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.Lesson

class SharedPreferencesProgressRepository(context: Context) {
    private val preferences = context.getSharedPreferences("learning", Context.MODE_PRIVATE)

    fun load(): LearningProgress {
        val completed = preferences.getStringSet("completed", emptySet()).orEmpty()
            .map(::canonicalLessonId)
            .toSet()
        val scores = runCatching {
            val json = JSONObject(preferences.getString("best_scores", "{}") ?: "{}")
            buildMap {
                json.keys().forEach { oldId ->
                    val id = canonicalLessonId(oldId)
                    put(id, maxOf(get(id) ?: 0, json.optInt(oldId, 0)))
                }
            }
        }.getOrDefault(emptyMap())
        val storedBonuses = preferences.getStringSet("bonus_awarded", null)
        val bonusIds = storedBonuses?.map(::canonicalLessonId)?.toSet() ?: completed
        return LearningProgress(
            xp = preferences.getInt("xp", 0),
            completedLessonIds = completed,
            bestQuizScores = scores,
            bonusAwardedLessonIds = bonusIds
        )
    }

    fun addAnswerXp(amount: Int, update: (LearningProgress) -> Unit) {
        val next = load().let { it.copy(xp = it.xp + amount) }
        preferences.edit().putInt("xp", next.xp).apply()
        update(next)
    }

    fun finishLesson(lesson: Lesson, correctAnswers: Int, update: (LearningProgress) -> Unit) {
        val current = load()
        val alreadyAwarded = lesson.id in current.bonusAwardedLessonIds
        val completed = current.completedLessonIds + lesson.id
        val bonuses = current.bonusAwardedLessonIds + lesson.id
        val scores = current.bestQuizScores + (
            lesson.id to maxOf(current.bestQuizScores[lesson.id] ?: 0, correctAnswers)
        )
        val next = current.copy(
            xp = current.xp + if (alreadyAwarded) 0 else lesson.completionBonus,
            completedLessonIds = completed,
            bestQuizScores = scores,
            bonusAwardedLessonIds = bonuses
        )
        val scoreJson = JSONObject().apply { next.bestQuizScores.forEach { (id, value) -> put(id, value) } }
        preferences.edit()
            .putInt("xp", next.xp)
            .putStringSet("completed", next.completedLessonIds)
            .putStringSet("bonus_awarded", next.bonusAwardedLessonIds)
            .putString("best_scores", scoreJson.toString())
            .apply()
        update(next)
    }

    private fun canonicalLessonId(id: String): String = when (id) {
        // phys_v was used by an earlier release for the same speed lesson.
        "phys_v" -> "phys_motion"
        else -> id
    }
}
