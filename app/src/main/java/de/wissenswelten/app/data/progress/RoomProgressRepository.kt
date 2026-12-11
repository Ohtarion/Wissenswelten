package de.wissenswelten.app.data.progress

import androidx.room.withTransaction
import de.wissenswelten.app.domain.content.ContentCatalog
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.progress.AnswerRewardResult
import de.wissenswelten.app.domain.progress.AttemptProgress
import de.wissenswelten.app.domain.progress.DailyGoalProgress
import de.wissenswelten.app.domain.progress.LevelUpEvent
import de.wissenswelten.app.domain.progress.LevelCalculator
import de.wissenswelten.app.domain.progress.ProgressRepository
import de.wissenswelten.app.domain.progress.QuizAnswerSelection
import de.wissenswelten.app.domain.progress.XpEventKind
import de.wissenswelten.app.domain.progress.XpRewardPolicy
import de.wissenswelten.app.domain.progress.XpEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class RoomProgressRepository(
    private val database: GamificationDatabase,
    private val legacyProgress: SharedPreferencesProgressRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val localZoneProvider: () -> ZoneId = { ZoneId.systemDefault() }
) : ProgressRepository {
    private val dao = database.gamificationDao()
    private val mutableProgress = MutableStateFlow(LearningProgress())
    private val mutableDailyGoalProgress = MutableStateFlow(DailyGoalProgress())
    private val mutableXpHistory = MutableStateFlow<List<XpEvent>>(emptyList())
    private val mutablePendingLevelUps = MutableStateFlow<List<LevelUpEvent>>(emptyList())
    override val progress: StateFlow<LearningProgress> = mutableProgress.asStateFlow()

    override fun observeDailyGoalProgress() = mutableDailyGoalProgress.asStateFlow()

    override fun observeXpHistory() = mutableXpHistory.asStateFlow()

    override fun observePendingLevelUps() = mutablePendingLevelUps.asStateFlow()

    override fun load(): LearningProgress = mutableProgress.value

    override suspend fun refreshGamificationData() {
        publishProgress()
    }

    override suspend fun acknowledgeLevelUp(eventId: String) {
        database.withTransaction {
            if (dao.nextPendingLevelUp()?.eventId != eventId) return@withTransaction
            check(dao.acknowledgeLevelUp(eventId) == 1) {
                "Levelaufstieg konnte nicht bestätigt werden: $eventId"
            }
        }
        publishProgress()
    }

    override suspend fun initialize(catalog: ContentCatalog): LearningProgress {
        migrateLegacyProgress(catalog)
        recoverPendingCompletions()
        return publishProgress()
    }

    override suspend fun currentAttemptId(lessonId: String, contentVersion: String): String =
        database.withTransaction {
            val now = clock.millis()
            dao.getCurrentAttempt(lessonId)?.let { existing ->
                return@withTransaction existing.attemptId
            }
            val attemptId = UUID.randomUUID().toString()
            dao.putCurrentAttempt(
                CurrentAttemptEntity(
                    lessonId = lessonId,
                    attemptId = attemptId,
                    contentVersion = contentVersion,
                    startedAtEpochMillis = now,
                    completedAtEpochMillis = null,
                    lastUpdatedEpochMillis = now
                )
            )
            attemptId
        }

    override suspend fun restartAttempt(lessonId: String, contentVersion: String): String =
        database.withTransaction {
            val now = clock.millis()
            val attemptId = UUID.randomUUID().toString()
            dao.putCurrentAttempt(
                CurrentAttemptEntity(
                    lessonId = lessonId,
                    attemptId = attemptId,
                    contentVersion = contentVersion,
                    startedAtEpochMillis = now,
                    completedAtEpochMillis = null,
                    lastUpdatedEpochMillis = now
                )
            )
            attemptId
        }

    override suspend fun attemptProgress(lessonId: String, attemptId: String): AttemptProgress =
        database.withTransaction {
            val current = dao.getCurrentAttempt(lessonId)
            if (current?.attemptId != attemptId) {
                return@withTransaction AttemptProgress()
            }
            AttemptProgress(
                correctQuestionIds = dao.correctQuestionIds(attemptId, lessonId).toSet(),
                incorrectQuestionIds = dao.incorrectQuestionIds(attemptId, lessonId).toSet(),
                isCompleted = current.completedAtEpochMillis != null,
                xpAwarded = dao.xpForAttempt(attemptId)
            )
        }

    override suspend fun recordAttemptAnswer(
        selection: QuizAnswerSelection,
        attemptId: String
    ): AnswerRewardResult {
        val now = clock.millis()
        val zone = localZoneProvider()
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()
        val answerKey = "${selection.lessonId}:${selection.questionId}"
        val answerEntity = AnsweredQuestionEntity(
            attemptId = attemptId,
            lessonId = selection.lessonId,
            questionId = selection.questionId,
            contentVersion = selection.contentVersion,
            processedAtEpochMillis = now
        )

        val result = database.withTransaction {
            if (!selection.isCorrect) {
                dao.upsertAttemptQuestionHistory(
                    AttemptQuestionHistoryEntity(
                        attemptId = attemptId,
                        lessonId = selection.lessonId,
                        questionId = selection.questionId,
                        hadIncorrectAnswer = true,
                        updatedAtEpochMillis = now
                    )
                )
                return@withTransaction AnswerRewardResult(0L, false, false)
            }

            if (dao.insertAnsweredQuestion(answerEntity) == -1L) {
                return@withTransaction AnswerRewardResult(0L, true, false)
            }

            val firstClaimKey = "first_answer:$answerKey"
            val eventId: String
            val claimKey: String
            val eventKind: XpEventKind
            val amount: Long
            if (dao.getClaim(firstClaimKey) == null) {
                eventId = firstClaimKey
                claimKey = firstClaimKey
                eventKind = XpEventKind.CORRECT_ANSWER
                amount = XpRewardPolicy.FIRST_CORRECT_ANSWER
            } else {
                claimKey = "repeat_answer:$attemptId:$answerKey"
                if (dao.getClaim(claimKey) != null) {
                    return@withTransaction AnswerRewardResult(0L, true, false)
                }
                val repeatTotal = dao.dailyXpByKind(date, XpEventKind.REPEAT_CORRECT_ANSWER)
                if (repeatTotal >= XpRewardPolicy.DAILY_REPEAT_LIMIT) {
                    return@withTransaction AnswerRewardResult(0L, false, true)
                }
                eventId = claimKey
                eventKind = XpEventKind.REPEAT_CORRECT_ANSWER
                amount = XpRewardPolicy.REPEAT_CORRECT_ANSWER
            }

            val event = newEvent(
                eventId = eventId,
                kind = eventKind,
                amount = amount,
                now = now,
                date = date,
                zone = zone,
                lessonId = selection.lessonId,
                questionId = selection.questionId,
                attemptId = attemptId,
                contentVersion = selection.contentVersion
            )
            insertXpEventAndQueueLevelUps(event)
            check(
                dao.insertClaim(
                    newClaim(
                        claimKey = claimKey,
                        kind = eventKind.name,
                        source = "v1.3",
                        lessonId = selection.lessonId,
                        questionId = selection.questionId,
                        attemptId = attemptId,
                        now = now,
                        contentVersion = selection.contentVersion
                    )
                ) != -1L
            ) { "Reward-Claim ist bereits vergeben: $claimKey" }
            val dailyGoalBonus = maybeAwardDailyGoal(now, date, zone, selection.contentVersion)
            AnswerRewardResult(amount + dailyGoalBonus, false, false)
        }
        publishProgress()
        return result
    }

    override suspend fun finishAttempt(
        lesson: Lesson,
        correctAnswers: Int,
        attemptId: String,
        isPerfect: Boolean,
        moduleLessonIds: Map<String, Set<String>>
    ): Long {
        val xpBeforeCompletion = dao.lifetimeXp()
        val now = clock.millis()
        val zone = localZoneProvider()
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()
        val progressBefore = legacyProgress.loadLearningData()
        val previouslyCreditedLessons =
            progressBefore.completedLessonIds + progressBefore.bonusAwardedLessonIds
        val completedAfter = previouslyCreditedLessons + lesson.id
        val newlyCompletedModules = moduleLessonIds
            .filter { (_, requiredLessons) ->
                lesson.id in requiredLessons &&
                    requiredLessons.isNotEmpty() &&
                    requiredLessons.any { it !in previouslyCreditedLessons } &&
                    requiredLessons.all { it in completedAfter }
            }
            .keys
        val completionId = "completion:$attemptId"
        val moduleIdsJson = JSONArray(newlyCompletedModules.sorted()).toString()

        val pending = database.withTransaction {
            val currentAttempt = dao.getCurrentAttempt(lesson.id)
            check(currentAttempt?.attemptId == attemptId) {
                "Der Quizversuch wurde inzwischen durch einen neuen Versuch ersetzt."
            }
            val existingPending = dao.getPendingCompletion(completionId)
            if (currentAttempt.completedAtEpochMillis != null && existingPending == null) {
                return@withTransaction null
            }
            val answeredCount = dao.answeredQuestionCount(attemptId, lesson.id)
            val hadErrors = dao.attemptHadIncorrectAnswer(attemptId, lesson.id)
            val isActuallyPerfect =
                isPerfect && answeredCount == lesson.questions.size && !hadErrors
            check(dao.markAttemptCompleted(lesson.id, attemptId, now) == 1) {
                "Der Quizversuch konnte nicht als abgeschlossen markiert werden."
            }
            val completion = PendingCompletionEntity(
                completionId = completionId,
                lessonId = lesson.id,
                correctAnswers = correctAnswers,
                attemptId = attemptId,
                isPerfect = isActuallyPerfect,
                moduleIdsJson = moduleIdsJson,
                contentVersion = currentAttempt.contentVersion,
                occurredAtEpochMillis = now,
                localDate = date,
                timezoneId = zone.id
            )
            dao.insertPendingCompletion(completion)
            dao.getPendingCompletion(completionId)
                ?: error("Abschlussvorgang konnte nicht dauerhaft gespeichert werden.")
        }

        if (pending == null) return 0L
        if (!pending.preferencesSaved) {
            legacyProgress.saveLessonProgress(pending.lessonId, pending.correctAnswers)
            database.withTransaction {
                dao.markPreferencesSaved(pending.completionId)
            }
        }
        finalizePendingCompletion(pending.completionId)
        val after = publishProgress()
        return (after.xp - xpBeforeCompletion).coerceAtLeast(0L)
    }

    private suspend fun migrateLegacyProgress(catalog: ContentCatalog) {
        if (dao.getMigrationState(LEGACY_MIGRATION_KEY)?.status == MIGRATION_COMPLETED) return
        val legacy = legacyProgress.load()
        require(legacy.xp >= 0L) { "Der gespeicherte v1.2-XP-Wert ist ungültig." }
        val lessonsById = catalog.worlds.flatMap { it.lessons }.associateBy(Lesson::id)
        database.withTransaction {
            val migrationKey = LEGACY_MIGRATION_KEY
            if (dao.getMigrationState(migrationKey)?.status == MIGRATION_COMPLETED) {
                return@withTransaction
            }
            val legacyEventId = "legacy_migration_v1_2"
            if (dao.getEvent(legacyEventId) == null) {
                check(
                    dao.insertXpEvent(
                        XpEventEntity(
                            eventId = legacyEventId,
                            kind = XpEventKind.LEGACY_MIGRATION,
                            amount = legacy.xp,
                            occurredAtEpochMillis = null,
                            localDate = null,
                            timezoneId = null,
                            lessonId = null,
                            questionId = null,
                            moduleId = null,
                            attemptId = null,
                            contentVersion = "1.2",
                            schemaVersion = 1
                        )
                    ) != -1L
                ) { "Legacy-Migrations-Event konnte nicht angelegt werden." }
            }

            val historicalLessonIds = legacy.completedLessonIds + legacy.bonusAwardedLessonIds
            historicalLessonIds.forEach { lessonId ->
                dao.insertClaim(
                    newClaim(
                        claimKey = "lesson_completion:$lessonId",
                        kind = "LESSON_COMPLETION",
                        source = "v1.2",
                        lessonId = lessonId,
                        now = clock.millis(),
                        contentVersion = catalog.contentVersion,
                        isHistorical = true
                    )
                )
                lessonsById[lessonId]?.questions.orEmpty().forEach { question ->
                    dao.insertClaim(
                        newClaim(
                            claimKey = "first_answer:$lessonId:${question.id}",
                            kind = "CORRECT_ANSWER",
                            source = "v1.2",
                            lessonId = lessonId,
                            questionId = question.id,
                            now = clock.millis(),
                            contentVersion = catalog.contentVersion,
                            isHistorical = true
                        )
                    )
                }
                val lesson = lessonsById[lessonId]
                if (
                    lesson != null &&
                    legacy.bestQuizScores[lessonId] == lesson.questions.size
                ) {
                    dao.insertClaim(
                        newClaim(
                            claimKey = "perfect_lesson:$lessonId",
                            kind = "PERFECT_LESSON",
                            source = "v1.2",
                            lessonId = lessonId,
                            now = clock.millis(),
                            contentVersion = catalog.contentVersion,
                            isHistorical = true
                        )
                    )
                }
            }
            dao.putMigrationState(
                MigrationStateEntity(
                    migrationKey = migrationKey,
                    status = MIGRATION_COMPLETED,
                    schemaVersion = 1,
                    legacyXp = legacy.xp,
                    appliedAtEpochMillis = clock.millis()
                )
            )
        }
    }

    private suspend fun recoverPendingCompletions() {
        dao.pendingCompletions().forEach { pending ->
            if (!pending.preferencesSaved) {
                legacyProgress.saveLessonProgress(pending.lessonId, pending.correctAnswers)
                database.withTransaction {
                    dao.markPreferencesSaved(pending.completionId)
                }
            }
            finalizePendingCompletion(pending.completionId)
        }
    }

    private suspend fun finalizePendingCompletion(completionId: String) {
        database.withTransaction {
            val pending = dao.getPendingCompletion(completionId) ?: return@withTransaction
            check(pending.preferencesSaved) {
                "Lernfortschritt ist vor dem XP-Abschluss noch nicht dauerhaft gespeichert."
            }
            awardOnce(
                claimKey = "lesson_completion:${pending.lessonId}",
                kind = XpEventKind.LESSON_COMPLETION,
                amount = XpRewardPolicy.LESSON_COMPLETION,
                now = pending.occurredAtEpochMillis,
                date = pending.localDate,
                timezoneId = pending.timezoneId,
                lessonId = pending.lessonId,
                attemptId = pending.attemptId,
                contentVersion = pending.contentVersion
            )
            if (pending.isPerfect) {
                awardOnce(
                    claimKey = "perfect_lesson:${pending.lessonId}",
                    kind = XpEventKind.PERFECT_LESSON,
                    amount = XpRewardPolicy.PERFECT_LESSON,
                    now = pending.occurredAtEpochMillis,
                    date = pending.localDate,
                    timezoneId = pending.timezoneId,
                    lessonId = pending.lessonId,
                    attemptId = pending.attemptId,
                    contentVersion = pending.contentVersion
                )
            }
            JSONArray(pending.moduleIdsJson).let { modules ->
                for (index in 0 until modules.length()) {
                    val moduleId = modules.getString(index)
                    awardOnce(
                        claimKey = "module_completion:$moduleId",
                        kind = XpEventKind.MODULE_COMPLETION,
                        amount = XpRewardPolicy.MODULE_COMPLETION,
                        now = pending.occurredAtEpochMillis,
                        date = pending.localDate,
                        timezoneId = pending.timezoneId,
                        lessonId = pending.lessonId,
                        moduleId = moduleId,
                        attemptId = pending.attemptId,
                        contentVersion = pending.contentVersion
                    )
                }
            }
            maybeAwardDailyGoal(
                now = pending.occurredAtEpochMillis,
                date = pending.localDate,
                zone = ZoneId.of(pending.timezoneId),
                contentVersion = pending.contentVersion
            )
            dao.deletePendingCompletion(completionId)
        }
    }

    private suspend fun awardOnce(
        claimKey: String,
        kind: XpEventKind,
        amount: Long,
        now: Long,
        date: String,
        timezoneId: String,
        lessonId: String,
        attemptId: String,
        contentVersion: String,
        moduleId: String? = null
    ) {
        if (dao.getClaim(claimKey) != null) return
        insertXpEventAndQueueLevelUps(
            XpEventEntity(
                eventId = claimKey,
                kind = kind,
                amount = amount,
                occurredAtEpochMillis = now,
                localDate = date,
                timezoneId = timezoneId,
                lessonId = lessonId,
                questionId = null,
                moduleId = moduleId,
                attemptId = attemptId,
                contentVersion = contentVersion,
                schemaVersion = 1
            )
        )
        check(
            dao.insertClaim(
                newClaim(
                    claimKey = claimKey,
                    kind = kind.name,
                    source = "v1.3",
                    lessonId = lessonId,
                    moduleId = moduleId,
                    attemptId = attemptId,
                    now = now,
                    contentVersion = contentVersion
                )
            ) != -1L
        ) { "Reward-Claim ist bereits vergeben: $claimKey" }
    }

    private suspend fun maybeAwardDailyGoal(
        now: Long,
        date: String,
        zone: ZoneId,
        contentVersion: String
    ): Long {
        val claimKey = "daily_goal:$date"
        if (dao.getClaim(claimKey) != null) return 0L
        val eligibleTotal = dao.dailyEligibleXp(
            date,
            XpRewardPolicy.dailyGoalEventKinds.toList()
        )
        if (eligibleTotal < XpRewardPolicy.DAILY_GOAL_TARGET) return 0L
        insertXpEventAndQueueLevelUps(
            XpEventEntity(
                eventId = claimKey,
                kind = XpEventKind.DAILY_GOAL,
                amount = XpRewardPolicy.DAILY_GOAL,
                occurredAtEpochMillis = now,
                localDate = date,
                timezoneId = zone.id,
                lessonId = null,
                questionId = null,
                moduleId = null,
                attemptId = null,
                contentVersion = contentVersion,
                schemaVersion = 1
            )
        )
        check(
            dao.insertClaim(
                newClaim(
                    claimKey = claimKey,
                    kind = XpEventKind.DAILY_GOAL.name,
                    source = "v1.3",
                    now = now,
                    contentVersion = contentVersion
                )
            ) != -1L
        ) { "Tagesziel-Claim konnte nicht gespeichert werden." }
        return XpRewardPolicy.DAILY_GOAL
    }

    private fun newEvent(
        eventId: String,
        kind: XpEventKind,
        amount: Long,
        now: Long,
        date: String,
        zone: ZoneId,
        lessonId: String,
        questionId: String?,
        attemptId: String,
        contentVersion: String
    ) = XpEventEntity(
        eventId = eventId,
        kind = kind,
        amount = amount,
        occurredAtEpochMillis = now,
        localDate = date,
        timezoneId = zone.id,
        lessonId = lessonId,
        questionId = questionId,
        moduleId = null,
        attemptId = attemptId,
        contentVersion = contentVersion,
        schemaVersion = 1
    )

    private fun newClaim(
        claimKey: String,
        kind: String,
        source: String,
        now: Long,
        contentVersion: String?,
        lessonId: String? = null,
        questionId: String? = null,
        moduleId: String? = null,
        attemptId: String? = null,
        isHistorical: Boolean = false
    ) = RewardClaimEntity(
        claimKey = claimKey,
        kind = kind,
        source = source,
        lessonId = lessonId,
        questionId = questionId,
        moduleId = moduleId,
        attemptId = attemptId,
        recordedAtEpochMillis = now,
        isHistorical = isHistorical,
        contentVersion = contentVersion
    )

    private suspend fun insertXpEventAndQueueLevelUps(event: XpEventEntity) {
        val xpBefore = dao.lifetimeXp()
        check(dao.insertXpEvent(event) != -1L) {
            "XP-Event-ID ist bereits vergeben: ${event.eventId}"
        }
        if (event.kind == XpEventKind.LEGACY_MIGRATION) return

        val xpAfter = Math.addExact(xpBefore, event.amount)
        val previousLevel = LevelCalculator.levelForLifetimeXp(xpBefore)
        val reachedLevel = LevelCalculator.levelForLifetimeXp(xpAfter)
        for (level in previousLevel + 1..reachedLevel) {
            val levelUpId = "level_up:${event.eventId}:$level"
            check(
                dao.insertLevelUpEvent(
                    LevelUpEventEntity(
                        eventId = levelUpId,
                        reachedLevel = level,
                        previousLevel = level - 1,
                        triggeringXpEventId = event.eventId,
                        lifetimeXpAtLevelUp = xpAfter,
                        occurredAtEpochMillis = event.occurredAtEpochMillis
                            ?: error("Reguläres XP-Event benötigt einen Zeitpunkt."),
                        acknowledged = false
                    )
                ) != -1L
            ) { "Levelaufstieg konnte nicht gespeichert werden: $levelUpId" }
        }
    }

    private suspend fun publishProgress(): LearningProgress {
        val now = clock.millis()
        val zone = localZoneProvider()
        val localDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()
        val snapshot = database.withTransaction {
            val dailyXp = dao.dailyEligibleXp(localDate, XpRewardPolicy.dailyGoalEventKinds.toList())
            val dailyGoalClaimed = dao.getClaim("daily_goal:$localDate") != null
            val recentEvents = dao.recentXpEvents(20).map { it.toDomain() }
            val legacyEvent = dao.legacyXpEvent()?.toDomain()
            GamificationSnapshot(
                lifetimeXp = dao.lifetimeXp(),
                dailyGoalProgress = DailyGoalProgress(localDate, dailyXp, dailyGoalClaimed),
                xpHistory = recentEvents + listOfNotNull(legacyEvent),
                pendingLevelUps = dao.pendingLevelUps().map { it.toDomain() }
            )
        }
        val stored = legacyProgress.loadLearningData()
        return stored.copy(xp = snapshot.lifetimeXp).also {
            mutableProgress.value = it
            mutableDailyGoalProgress.value = snapshot.dailyGoalProgress
            mutableXpHistory.value = snapshot.xpHistory
            mutablePendingLevelUps.value = snapshot.pendingLevelUps
        }
    }

    private data class GamificationSnapshot(
        val lifetimeXp: Long,
        val dailyGoalProgress: DailyGoalProgress,
        val xpHistory: List<XpEvent>,
        val pendingLevelUps: List<LevelUpEvent>
    )

    private fun XpEventEntity.toDomain() = XpEvent(
        eventId = eventId,
        kind = kind,
        amount = amount,
        occurredAtEpochMillis = occurredAtEpochMillis,
        localDate = localDate,
        timezoneId = timezoneId,
        lessonId = lessonId,
        questionId = questionId,
        moduleId = moduleId,
        attemptId = attemptId,
        contentVersion = contentVersion,
        schemaVersion = schemaVersion
    )

    private fun LevelUpEventEntity.toDomain() = LevelUpEvent(
        eventId = eventId,
        previousLevel = previousLevel,
        reachedLevel = reachedLevel,
        triggeringXpEventId = triggeringXpEventId,
        lifetimeXpAtLevelUp = lifetimeXpAtLevelUp,
        occurredAtEpochMillis = occurredAtEpochMillis
    )

    companion object {
        const val LEGACY_MIGRATION_KEY = "legacy-v1.2"
        const val MIGRATION_COMPLETED = "COMPLETED"
    }
}
