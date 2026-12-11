package de.wissenswelten.app.data.progress

import android.content.SharedPreferences
import de.wissenswelten.app.domain.content.Difficulty
import de.wissenswelten.app.domain.content.LearningObjective
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.LessonSection
import de.wissenswelten.app.domain.content.QuizAnswer
import de.wissenswelten.app.domain.content.QuizQuestion
import de.wissenswelten.app.domain.content.SectionType
import de.wissenswelten.app.domain.progress.QuizAnswerSelection
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedPreferencesProgressRepositoryTest {

    @Test
    fun initialLoadReturnsEmptyProgressWhenPreferencesAreEmpty() {
        val prefs = InMemorySharedPreferences()
        val repository = SharedPreferencesProgressRepository(prefs)

        val progress = repository.load()

        assertEquals(0L, progress.xp)
        assertTrue(progress.completedLessonIds.isEmpty())
        assertTrue(progress.bestQuizScores.isEmpty())
        assertTrue(progress.bonusAwardedLessonIds.isEmpty())
        assertEquals(progress, repository.progress.value)
    }

    @Test
    fun addAnswerXpPersistsCumulativeXpAndUpdatesStateFlow() {
        val prefs = InMemorySharedPreferences()
        val repository = SharedPreferencesProgressRepository(prefs)

        repository.addAnswerXp(5)
        repository.addAnswerXp(5)

        val loaded = repository.load()
        assertEquals(10L, loaded.xp)
        assertEquals(10, prefs.getInt(SharedPreferencesProgressRepository.KEY_XP, -1))
        assertEquals(10L, repository.progress.value.xp)
    }

    @Test
    fun learningProgressUpdatesDoNotReadOrChangeLegacyXp() {
        val prefs = InMemorySharedPreferences().apply {
            edit().putInt(SharedPreferencesProgressRepository.KEY_XP, 123).apply()
        }
        val repository = SharedPreferencesProgressRepository(prefs)

        assertEquals(0L, repository.loadLearningData().xp)
        repository.saveLessonProgress("vectors_intro", correctAnswers = 2)

        assertEquals(123, prefs.getInt(SharedPreferencesProgressRepository.KEY_XP, -1))
    }

    @Test
    fun finishLessonPersistsCompletedLessonBestScoreAndCompletionBonus() {
        val prefs = InMemorySharedPreferences()
        val repository = SharedPreferencesProgressRepository(prefs)
        val lesson = testLesson(id = "vectors_intro", completionBonus = 20)

        var callbackXp = -1L
        repository.finishLesson(lesson, correctAnswers = 4) { updated ->
            callbackXp = updated.xp
        }

        val loaded = repository.load()
        assertEquals(20L, callbackXp)
        assertEquals(20L, loaded.xp)
        assertEquals(setOf("vectors_intro"), loaded.completedLessonIds)
        assertEquals(setOf("vectors_intro"), loaded.bonusAwardedLessonIds)
        assertEquals(mapOf("vectors_intro" to 4), loaded.bestQuizScores)

        val storedJson = JSONObject(prefs.getString(SharedPreferencesProgressRepository.KEY_BEST_SCORES, "{}")!!)
        assertEquals(4, storedJson.getInt("vectors_intro"))
    }

    @Test
    fun finishLessonTwiceDoesNotAwardDuplicateBonusAndKeepsHighestScore() {
        val prefs = InMemorySharedPreferences()
        val repository = SharedPreferencesProgressRepository(prefs)
        val lesson = testLesson(id = "fractions", completionBonus = 20)

        repository.addAnswerXp(15)
        repository.finishLesson(lesson, correctAnswers = 3)
        repository.finishLesson(lesson, correctAnswers = 2)
        repository.finishLesson(lesson, correctAnswers = 5)

        val loaded = repository.load()
        assertEquals(35L, loaded.xp) // 15 answer XP + single 20 completion bonus
        assertEquals(mapOf("fractions" to 5), loaded.bestQuizScores)
        assertEquals(setOf("fractions"), loaded.completedLessonIds)
        assertEquals(setOf("fractions"), loaded.bonusAwardedLessonIds)
    }

    @Test
    fun legacyPreferencesWithoutBonusAwardedKeyTreatCompletedLessonsAsBonusAwarded() {
        val prefs = InMemorySharedPreferences().apply {
            edit()
                .putInt(SharedPreferencesProgressRepository.KEY_XP, 45)
                .putStringSet(SharedPreferencesProgressRepository.KEY_COMPLETED, setOf("math_n"))
                .putString(SharedPreferencesProgressRepository.KEY_BEST_SCORES, """{"math_n":5}""")
                .apply()
        }
        val repository = SharedPreferencesProgressRepository(prefs)
        val lesson = testLesson(id = "math_n", completionBonus = 20)

        val initial = repository.load()
        assertEquals(setOf("math_n"), initial.bonusAwardedLessonIds)

        repository.finishLesson(lesson, correctAnswers = 5)

        assertEquals(45L, repository.load().xp)
    }

    @Test
    fun migratesLegacyPhysVToPhysMotionAcrossCompletedScoresAndBonuses() {
        val prefs = InMemorySharedPreferences().apply {
            edit()
                .putInt(SharedPreferencesProgressRepository.KEY_XP, 40)
                .putStringSet(SharedPreferencesProgressRepository.KEY_COMPLETED, setOf("phys_v"))
                .putStringSet(SharedPreferencesProgressRepository.KEY_BONUS_AWARDED, setOf("phys_v"))
                .putString(
                    SharedPreferencesProgressRepository.KEY_BEST_SCORES,
                    """{"phys_v":4,"phys_motion":3}"""
                )
                .apply()
        }
        val repository = SharedPreferencesProgressRepository(prefs)

        val loaded = repository.load()
        assertEquals(setOf("phys_motion"), loaded.completedLessonIds)
        assertEquals(setOf("phys_motion"), loaded.bonusAwardedLessonIds)
        assertEquals(mapOf("phys_motion" to 4), loaded.bestQuizScores)

        repository.finishLesson(testLesson(id = "phys_motion", completionBonus = 20), correctAnswers = 5)

        val afterReplay = repository.load()
        assertEquals(40L, afterReplay.xp)
        assertEquals(mapOf("phys_motion" to 5), afterReplay.bestQuizScores)
    }

    @Test
    fun recordAnswerOnlyAwardsXpWhenSelectedAnswerIsCorrect() {
        val prefs = InMemorySharedPreferences()
        val repository = SharedPreferencesProgressRepository(prefs)

        repository.recordAnswer(
            QuizAnswerSelection(
                lessonId = "vectors_intro",
                questionId = "q1",
                selectedAnswerId = "a2",
                contentVersion = "1.2.0",
                isCorrect = false
            ),
            xpPerCorrect = 5
        )
        assertEquals(0L, repository.load().xp)

        repository.recordAnswer(
            QuizAnswerSelection(
                lessonId = "vectors_intro",
                questionId = "q1",
                selectedAnswerId = "a1",
                contentVersion = "1.2.0",
                isCorrect = true
            ),
            xpPerCorrect = 5
        )
        assertEquals(5L, repository.load().xp)
    }

    private fun testLesson(id: String, completionBonus: Int = 20): Lesson = Lesson(
        id = id,
        worldId = "math",
        moduleId = "test_module",
        title = "Test",
        subtitle = "Subtitle",
        symbol = "∑",
        difficulty = Difficulty.BEGINNER,
        estimatedMinutes = 5,
        order = 1,
        learningObjectives = listOf(LearningObjective("${id}_obj", "Objective")),
        introduction = "Intro",
        sections = listOf(LessonSection(SectionType.CONCEPT, "Heading", "Content")),
        summary = listOf("Summary"),
        questions = listOf(
            QuizQuestion(
                id = "${id}_q1",
                prompt = "Prompt",
                answers = listOf(
                    QuizAnswer("a1", "Correct", true),
                    QuizAnswer("a2", "Wrong 1", false),
                    QuizAnswer("a3", "Wrong 2", false),
                    QuizAnswer("a4", "Wrong 3", false)
                ),
                explanation = "Explanation"
            )
        ),
        xpPerCorrect = 5,
        completionBonus = completionBonus,
        sources = emptyList()
    )

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()
        private val listeners = linkedSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()

        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues

        override fun getInt(key: String?, defValue: Int): Int =
            (data[key] as? Int) ?: defValue

        override fun getLong(key: String?, defValue: Long): Long =
            (data[key] as? Long) ?: defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            (data[key] as? Float) ?: defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue

        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = Editor()

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
            if (listener != null) listeners += listener
        }

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
            if (listener != null) listeners -= listener
        }

        private inner class Editor : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var clearRequested = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values?.toSet()
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }

            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = null
            }

            override fun clear(): SharedPreferences.Editor = apply {
                clearRequested = true
            }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearRequested) {
                    data.clear()
                }
                val changed = mutableListOf<String>()
                pending.forEach { (key, value) ->
                    if (value == null) data.remove(key) else data[key] = value
                    changed += key
                }
                changed.forEach { key ->
                    listeners.forEach { it.onSharedPreferenceChanged(this@InMemorySharedPreferences, key) }
                }
            }
        }
    }
}
