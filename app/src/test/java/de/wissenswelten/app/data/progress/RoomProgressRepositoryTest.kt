package de.wissenswelten.app.data.progress

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.wissenswelten.app.domain.content.ContentCatalog
import de.wissenswelten.app.domain.content.Difficulty
import de.wissenswelten.app.domain.content.LearningModule
import de.wissenswelten.app.domain.content.LearningObjective
import de.wissenswelten.app.domain.content.LearningWorld
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.LessonSection
import de.wissenswelten.app.domain.content.QuizAnswer
import de.wissenswelten.app.domain.content.QuizQuestion
import de.wissenswelten.app.domain.content.SectionType
import de.wissenswelten.app.domain.progress.QuizAnswerSelection
import de.wissenswelten.app.domain.progress.XpEventKind
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomProgressRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: GamificationDatabase
    private lateinit var preferences: android.content.SharedPreferences
    private lateinit var clock: MutableClock
    private lateinit var lesson: Lesson
    private lateinit var catalog: ContentCatalog

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, GamificationDatabase::class.java).build()
        preferences = context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE)
        clock = MutableClock(Instant.parse("2026-12-11T12:00:00Z"), ZoneId.of("Europe/Berlin"))
        lesson = testLesson()
        catalog = testCatalog(lesson)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun firstCorrectAnswerIsIdempotentAndWrongAnswerDoesNotConsumeIt() = runBlocking {
        val repository = repository()
        repository.initialize(catalog)
        val attemptId = repository.currentAttemptId(lesson.id, catalog.contentVersion)

        repository.recordAttemptAnswer(selection(isCorrect = false), attemptId)
        val firstCorrect = repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)
        val duplicate = repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)

        assertEquals(5L, firstCorrect.xpAwarded)
        assertEquals(0L, duplicate.xpAwarded)
        assertTrue(duplicate.duplicate)
        assertEquals(5L, repository.progress.value.xp)
        val attempt = repository.attemptProgress(lesson.id, attemptId)
        assertTrue(attempt.incorrectQuestionIds.contains("q1"))
        assertTrue(attempt.correctQuestionIds.contains("q1"))

        val restartedRepository = repository()
        restartedRepository.initialize(catalog)
        assertEquals(attemptId, restartedRepository.currentAttemptId(lesson.id, catalog.contentVersion))
        val newAttemptId = restartedRepository.restartAttempt(lesson.id, catalog.contentVersion)
        assertNotEquals(attemptId, newAttemptId)
        assertEquals(
            1L,
            restartedRepository.recordAttemptAnswer(selection(isCorrect = true), newAttemptId).xpAwarded
        )
    }

    @Test
    fun repeatLimitProcessesAnswerAndDoesNotPayItAfterMidnight() = runBlocking {
        val repository = repository()
        repository.initialize(catalog)
        val date = "2026-12-11"
        val dao = database.gamificationDao()
        dao.insertClaim(
            RewardClaimEntity(
                claimKey = "first_answer:${lesson.id}:q1",
                kind = XpEventKind.CORRECT_ANSWER.name,
                source = "test",
                lessonId = lesson.id,
                questionId = "q1",
                moduleId = null,
                attemptId = null,
                recordedAtEpochMillis = clock.millis(),
                isHistorical = true,
                contentVersion = catalog.contentVersion
            )
        )
        repeat(25) { index ->
            dao.insertXpEvent(
                XpEventEntity(
                    eventId = "seed-repeat-$index",
                    kind = XpEventKind.REPEAT_CORRECT_ANSWER,
                    amount = 1L,
                    occurredAtEpochMillis = clock.millis(),
                    localDate = date,
                    timezoneId = clock.zone.id,
                    lessonId = lesson.id,
                    questionId = "seed-$index",
                    moduleId = null,
                    attemptId = "seed-attempt-$index",
                    contentVersion = catalog.contentVersion,
                    schemaVersion = 1
                )
            )
        }

        val attemptId = repository.currentAttemptId(lesson.id, catalog.contentVersion)
        val capped = repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)
        assertEquals(0L, capped.xpAwarded)
        assertTrue(capped.dailyRepeatLimitReached)
        assertTrue(dao.hasAnsweredQuestion(attemptId, lesson.id, "q1"))

        clock.advanceSeconds(24 * 60 * 60)
        val afterMidnight = repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)
        assertEquals(0L, afterMidnight.xpAwarded)
        assertTrue(afterMidnight.duplicate)
        assertEquals(25L, dao.dailyXpByKind(date, XpEventKind.REPEAT_CORRECT_ANSWER))
    }

    @Test
    fun concurrentRepeatAnswersCannotExceedTheDailyLimit() = runBlocking {
        val repository = repository()
        repository.initialize(catalog)
        val dao = database.gamificationDao()
        dao.insertClaim(
            RewardClaimEntity(
                claimKey = "first_answer:${lesson.id}:q1",
                kind = XpEventKind.CORRECT_ANSWER.name,
                source = "test",
                lessonId = lesson.id,
                questionId = "q1",
                moduleId = null,
                attemptId = null,
                recordedAtEpochMillis = clock.millis(),
                isHistorical = true,
                contentVersion = catalog.contentVersion
            )
        )

        (1..40).map { index ->
            async(Dispatchers.IO) {
                repository.recordAttemptAnswer(
                    selection(isCorrect = true),
                    "parallel-attempt-$index"
                )
            }
        }.awaitAll()

        assertEquals(25L, dao.dailyXpByKind("2026-12-11", XpEventKind.REPEAT_CORRECT_ANSWER))
        assertEquals(40, dao.correctQuestionIdsForLesson(lesson.id).size)
    }

    @Test
    fun dailyGoalProgressCountsEligibleEventsCapsAtTargetAndAwardsBonusOnce() = runBlocking {
        preferences.edit().putInt(SharedPreferencesProgressRepository.KEY_XP, 999).commit()
        val repository = repository()
        repository.initialize(catalog)
        assertEquals(0L, repository.observeDailyGoalProgress().first().earnedXp)

        seedXpEvent("eligible-first", XpEventKind.CORRECT_ANSWER, 25L)
        repository.refreshGamificationData()
        assertEquals(25L, repository.observeDailyGoalProgress().first().earnedXp)

        seedXpEvent("ignored-legacy", XpEventKind.LEGACY_MIGRATION, 300L)
        seedXpEvent("eligible-repeat", XpEventKind.REPEAT_CORRECT_ANSWER, 24L)
        repository.refreshGamificationData()
        assertEquals(49L, repository.observeDailyGoalProgress().first().earnedXp)
        assertEquals(1L, repository.observeDailyGoalProgress().first().remainingXp)

        seedXpEvent("eligible-completion", XpEventKind.LESSON_COMPLETION, 1L)
        repository.refreshGamificationData()
        val reached = repository.observeDailyGoalProgress().first()
        assertEquals(50L, reached.displayedXp)
        assertTrue(reached.isComplete)
        assertFalse(reached.bonusAwarded)

        val attemptId = repository.currentAttemptId(lesson.id, catalog.contentVersion)
        repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)
        val rewarded = repository.observeDailyGoalProgress().first()
        assertEquals(55L, rewarded.earnedXp)
        assertEquals(50L, rewarded.displayedXp)
        assertTrue(rewarded.bonusAwarded)
        assertEquals(25L, database.gamificationDao().dailyXpByKind("2026-12-11", XpEventKind.DAILY_GOAL))

        seedXpEvent("ignored-daily-goal", XpEventKind.DAILY_GOAL, 75L)
        repository.refreshGamificationData()
        assertEquals(55L, repository.observeDailyGoalProgress().first().earnedXp)
        assertEquals(100L, database.gamificationDao().dailyXpByKind("2026-12-11", XpEventKind.DAILY_GOAL))

        seedXpEvent("eligible-module", XpEventKind.MODULE_COMPLETION, 100L)
        repository.refreshGamificationData()
        assertEquals(155L, repository.observeDailyGoalProgress().first().earnedXp)
        assertEquals(50L, repository.observeDailyGoalProgress().first().displayedXp)
        assertEquals(100L, database.gamificationDao().dailyXpByKind("2026-12-11", XpEventKind.DAILY_GOAL))
    }

    @Test
    fun dailyGoalProgressResetsWhenTheLocalDateChanges() = runBlocking {
        val repository = repository()
        repository.initialize(catalog)
        seedXpEvent("today-answer", XpEventKind.CORRECT_ANSWER, 25L)
        repository.refreshGamificationData()
        assertEquals(25L, repository.observeDailyGoalProgress().first().earnedXp)

        clock.advanceSeconds(24 * 60 * 60)
        repository.refreshGamificationData()
        val nextDay = repository.observeDailyGoalProgress().first()
        assertEquals("2026-12-12", nextDay.localDate)
        assertEquals(0L, nextDay.earnedXp)
    }

    @Test
    fun levelUpQueueIgnoresLegacyXpPersistsInOrderAndAcknowledgesOneAtATime() = runBlocking {
        preferences.edit().putInt(SharedPreferencesProgressRepository.KEY_XP, 99).commit()
        val repository = repository()
        repository.initialize(catalog)
        assertTrue(repository.observePendingLevelUps().first().isEmpty())

        val attemptId = repository.currentAttemptId(lesson.id, catalog.contentVersion)
        repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)
        val firstLevelUp = repository.observePendingLevelUps().first().single()
        assertEquals(1, firstLevelUp.previousLevel)
        assertEquals(2, firstLevelUp.reachedLevel)
        assertEquals("first_answer:${lesson.id}:q1", firstLevelUp.triggeringXpEventId)
        assertEquals(104L, firstLevelUp.lifetimeXpAtLevelUp)

        repository.finishAttempt(
            lesson = lesson,
            correctAnswers = 1,
            attemptId = attemptId,
            isPerfect = true,
            moduleLessonIds = mapOf("module1" to setOf(lesson.id))
        )
        val queue = repository.observePendingLevelUps().first()
        assertEquals(listOf(2, 3), queue.map { it.reachedLevel })
        assertEquals("daily_goal:2026-12-11", queue.last().triggeringXpEventId)

        val restartedRepository = repository()
        restartedRepository.initialize(catalog)
        assertEquals(queue, restartedRepository.observePendingLevelUps().first())
        restartedRepository.acknowledgeLevelUp(queue.first().eventId)
        assertEquals(listOf(3), restartedRepository.observePendingLevelUps().first().map { it.reachedLevel })
        restartedRepository.acknowledgeLevelUp(queue.last().eventId)
        assertTrue(restartedRepository.observePendingLevelUps().first().isEmpty())
        assertTrue(database.gamificationDao().allLevelUpEvents().all { it.acknowledged })
    }

    @Test
    fun xpEventAndLevelUpInsertionRollBackTogether() = runBlocking {
        preferences.edit().putInt(SharedPreferencesProgressRepository.KEY_XP, 95).commit()
        val repository = repository()
        repository.initialize(catalog)
        val attemptId = repository.currentAttemptId(lesson.id, catalog.contentVersion)
        val dao = database.gamificationDao()
        dao.insertLevelUpEvent(
            LevelUpEventEntity(
                eventId = "level_up:first_answer:${lesson.id}:q1:2",
                reachedLevel = 2,
                previousLevel = 1,
                triggeringXpEventId = "reserved",
                lifetimeXpAtLevelUp = 100L,
                occurredAtEpochMillis = clock.millis()
            )
        )

        var failed = false
        try {
            repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)
        } catch (_: IllegalStateException) {
            failed = true
        }

        assertTrue(failed)
        assertEquals(null, dao.getEvent("first_answer:${lesson.id}:q1"))
        assertEquals(null, dao.getClaim("first_answer:${lesson.id}:q1"))
        assertFalse(dao.hasAnsweredQuestion(attemptId, lesson.id, "q1"))
        assertEquals(95L, dao.lifetimeXp())
    }

    @Test
    fun rewardHistoryIsRecentFirstAndKeepsLegacyDateUnknownAndClaimsOut() = runBlocking {
        preferences.edit().putInt(SharedPreferencesProgressRepository.KEY_XP, 444).commit()
        val repository = repository()
        repository.initialize(catalog)
        val dao = database.gamificationDao()
        dao.insertClaim(
            RewardClaimEntity(
                claimKey = "perfect_lesson:claim-only",
                kind = XpEventKind.PERFECT_LESSON.name,
                source = "v1.2",
                lessonId = "claim-only",
                questionId = null,
                moduleId = null,
                attemptId = null,
                recordedAtEpochMillis = clock.millis(),
                isHistorical = true,
                contentVersion = catalog.contentVersion
            )
        )
        repeat(23) { index ->
            seedXpEvent(
                eventId = "history-$index",
                kind = XpEventKind.CORRECT_ANSWER,
                amount = (index + 1).toLong(),
                occurredAt = clock.millis() + index * 1_000L
            )
        }
        repository.refreshGamificationData()

        val history = repository.observeXpHistory().first()
        assertEquals(21, history.size)
        assertEquals("history-22", history.first().eventId)
        assertEquals("history-3", history[19].eventId)
        assertEquals(XpEventKind.LEGACY_MIGRATION, history.last().kind)
        assertEquals(444L, history.last().amount)
        assertEquals(null, history.last().occurredAtEpochMillis)
        assertEquals(null, history.last().localDate)
        assertFalse(history.any { it.lessonId == "claim-only" })
    }

    @Test
    fun migrationTransfersLegacyXpAndHistoricalClaimsWithoutAddingRewards() = runBlocking {
        preferences.edit()
            .putInt(SharedPreferencesProgressRepository.KEY_XP, 123)
            .putStringSet(SharedPreferencesProgressRepository.KEY_COMPLETED, setOf(lesson.id))
            .putStringSet(SharedPreferencesProgressRepository.KEY_BONUS_AWARDED, setOf(lesson.id, "unknown_lesson"))
            .putString("""${SharedPreferencesProgressRepository.KEY_BEST_SCORES}""", """{"${lesson.id}":1}""")
            .commit()

        val repository = repository()
        repository.initialize(catalog)
        repository.initialize(catalog)

        assertEquals(123L, repository.load().xp)
        val dao = database.gamificationDao()
        assertEquals(123L, dao.lifetimeXp())
        assertEquals(123L, dao.getEvent("legacy_migration_v1_2")?.amount)
        assertEquals(null, dao.getEvent("legacy_migration_v1_2")?.occurredAtEpochMillis)
        assertEquals("COMPLETED", dao.getMigrationState(RoomProgressRepository.LEGACY_MIGRATION_KEY)?.status)
        assertTrue(dao.getClaim("lesson_completion:${lesson.id}")?.isHistorical == true)
        assertTrue(dao.getClaim("first_answer:${lesson.id}:q1")?.isHistorical == true)
        assertTrue(dao.getClaim("perfect_lesson:${lesson.id}")?.isHistorical == true)
        assertTrue(dao.getClaim("lesson_completion:unknown_lesson")?.isHistorical == true)
        assertEquals(null, dao.getClaim("module_completion:module1"))
        assertEquals(123, preferences.getInt(SharedPreferencesProgressRepository.KEY_XP, -1))
    }

    @Test
    fun completionPerfectModuleAndDailyGoalAwardsAreAtomicAndOnceOnly() = runBlocking {
        val repository = repository()
        repository.initialize(catalog)
        val attemptId = repository.currentAttemptId(lesson.id, catalog.contentVersion)
        repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)

        repository.finishAttempt(
            lesson = lesson,
            correctAnswers = 1,
            attemptId = attemptId,
            isPerfect = true,
            moduleLessonIds = mapOf("module1" to setOf(lesson.id))
        )
        repository.finishAttempt(
            lesson = lesson,
            correctAnswers = 1,
            attemptId = attemptId,
            isPerfect = true,
            moduleLessonIds = mapOf("module1" to setOf(lesson.id))
        )

        val dao = database.gamificationDao()
        assertEquals(175L, dao.lifetimeXp())
        assertEquals(25L, dao.dailyXpByKind("2026-12-11", XpEventKind.DAILY_GOAL))
        assertTrue(dao.getClaim("perfect_lesson:${lesson.id}") != null)
        assertTrue(dao.getClaim("module_completion:module1") != null)
        assertFalse(preferences.contains(SharedPreferencesProgressRepository.KEY_XP))
        assertEquals(0, dao.pendingCompletions().size)
    }

    @Test
    fun attemptWithAnyWrongAnswerCannotEarnPerfectReward() = runBlocking {
        val repository = repository()
        repository.initialize(catalog)
        val attemptId = repository.currentAttemptId(lesson.id, catalog.contentVersion)
        repository.recordAttemptAnswer(selection(isCorrect = false), attemptId)
        repository.recordAttemptAnswer(selection(isCorrect = true), attemptId)

        repository.finishAttempt(
            lesson = lesson,
            correctAnswers = 1,
            attemptId = attemptId,
            isPerfect = true,
            moduleLessonIds = emptyMap()
        )

        assertEquals(null, database.gamificationDao().getClaim("perfect_lesson:${lesson.id}"))
        assertEquals(35L, database.gamificationDao().lifetimeXp())
    }

    @Test
    fun pendingCompletionIsRecoveredAfterPreferenceWriteBeforeRoomFinalization() = runBlocking {
        repository().initialize(catalog)
        val dao = database.gamificationDao()
        dao.insertPendingCompletion(
            PendingCompletionEntity(
                completionId = "recovery-attempt",
                lessonId = lesson.id,
                correctAnswers = 1,
                attemptId = "recovery-attempt",
                isPerfect = false,
                moduleIdsJson = "[]",
                contentVersion = catalog.contentVersion,
                occurredAtEpochMillis = clock.millis(),
                localDate = "2026-12-11",
                timezoneId = clock.zone.id,
                preferencesSaved = false
            )
        )

        repository().initialize(catalog)

        assertTrue(preferences.getStringSet(SharedPreferencesProgressRepository.KEY_COMPLETED, emptySet())
            .orEmpty().contains(lesson.id))
        assertEquals(30L, dao.lifetimeXp())
        assertTrue(dao.pendingCompletions().isEmpty())
    }

    private suspend fun seedXpEvent(
        eventId: String,
        kind: XpEventKind,
        amount: Long,
        occurredAt: Long = clock.millis()
    ) {
        val zone = clock.zone
        val localDate = Instant.ofEpochMilli(occurredAt).atZone(zone).toLocalDate().toString()
        database.gamificationDao().insertXpEvent(
            XpEventEntity(
                eventId = eventId,
                kind = kind,
                amount = amount,
                occurredAtEpochMillis = occurredAt,
                localDate = localDate,
                timezoneId = zone.id,
                lessonId = lesson.id,
                questionId = null,
                moduleId = null,
                attemptId = null,
                contentVersion = catalog.contentVersion,
                schemaVersion = 1
            )
        )
    }

    private fun repository() = RoomProgressRepository(
        database = database,
        legacyProgress = SharedPreferencesProgressRepository(preferences),
        clock = clock,
        localZoneProvider = { clock.zone }
    )

    private suspend fun GamificationDao.correctQuestionIdsForLesson(lessonId: String): List<String> =
        (1..40).flatMap { attemptNumber ->
            correctQuestionIds("parallel-attempt-$attemptNumber", lessonId)
        }

    private fun selection(isCorrect: Boolean) = QuizAnswerSelection(
        lessonId = lesson.id,
        questionId = "q1",
        selectedAnswerId = if (isCorrect) "a1" else "a2",
        contentVersion = catalog.contentVersion,
        isCorrect = isCorrect
    )

    private fun testLesson() = Lesson(
        id = "lesson1",
        worldId = "world1",
        moduleId = "module1",
        title = "Test",
        subtitle = "",
        symbol = "T",
        difficulty = Difficulty.BEGINNER,
        estimatedMinutes = 1,
        order = 0,
        learningObjectives = listOf(LearningObjective("objective1", "Objective")),
        introduction = "Intro",
        sections = listOf(LessonSection(SectionType.CONCEPT, "Concept", "Text")),
        summary = listOf("Summary"),
        questions = listOf(
            QuizQuestion(
                id = "q1",
                prompt = "Question",
                answers = listOf(
                    QuizAnswer("a1", "Correct", true),
                    QuizAnswer("a2", "Wrong", false),
                    QuizAnswer("a3", "Wrong", false),
                    QuizAnswer("a4", "Wrong", false)
                ),
                explanation = "Explanation"
            )
        ),
        xpPerCorrect = 5,
        completionBonus = 20,
        sources = emptyList()
    )

    private fun testCatalog(lesson: Lesson) = ContentCatalog(
        schemaVersion = 1,
        contentVersion = "1.3.0",
        worlds = listOf(
            LearningWorld(
                id = "world1",
                name = "World",
                emoji = "*",
                colorHex = "#123456",
                description = "World",
                order = 0,
                modules = listOf(
                    LearningModule(
                        id = "module1",
                        worldId = "world1",
                        title = "Module",
                        description = "Module",
                        order = 0,
                        difficulty = Difficulty.BEGINNER,
                        lessons = listOf(lesson)
                    )
                )
            )
        )
    )

    private class MutableClock(
        private var currentInstant: Instant,
        private val currentZone: ZoneId
    ) : Clock() {
        override fun getZone(): ZoneId = currentZone
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant

        fun advanceSeconds(seconds: Long) {
            currentInstant = currentInstant.plusSeconds(seconds)
        }
    }
}
