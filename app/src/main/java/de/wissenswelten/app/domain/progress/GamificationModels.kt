package de.wissenswelten.app.domain.progress

enum class XpEventKind {
    CORRECT_ANSWER,
    REPEAT_CORRECT_ANSWER,
    LESSON_COMPLETION,
    PERFECT_LESSON,
    DAILY_GOAL,
    MODULE_COMPLETION,
    LEGACY_MIGRATION
}

data class XpEvent(
    val eventId: String,
    val kind: XpEventKind,
    val amount: Long,
    val occurredAtEpochMillis: Long?,
    val localDate: String?,
    val timezoneId: String?,
    val lessonId: String? = null,
    val questionId: String? = null,
    val moduleId: String? = null,
    val attemptId: String? = null,
    val contentVersion: String? = null,
    val schemaVersion: Int = 1
)

data class DailyGoalProgress(
    val localDate: String = "",
    val earnedXp: Long = 0L,
    val bonusAwarded: Boolean = false
) {
    val targetXp: Long
        get() = XpRewardPolicy.DAILY_GOAL_TARGET
    val displayedXp: Long
        get() = earnedXp.coerceIn(0L, targetXp)
    val remainingXp: Long
        get() = (targetXp - earnedXp).coerceAtLeast(0L)
    val isComplete: Boolean
        get() = earnedXp >= targetXp
    val progressFraction: Float
        get() = (displayedXp.toDouble() / targetXp).toFloat()
}

data class LevelUpEvent(
    val eventId: String,
    val previousLevel: Int,
    val reachedLevel: Int,
    val triggeringXpEventId: String,
    val lifetimeXpAtLevelUp: Long,
    val occurredAtEpochMillis: Long
)

data class LevelProgress(
    val level: Int,
    val xpInLevel: Long,
    val xpForLevel: Long,
    val xpRemaining: Long
) {
    val progressFraction: Float
        get() = if (xpForLevel == 0L) 0f else (xpInLevel.toDouble() / xpForLevel).toFloat()
}

object XpRewardPolicy {
    const val FIRST_CORRECT_ANSWER = 5L
    const val REPEAT_CORRECT_ANSWER = 1L
    const val LESSON_COMPLETION = 30L
    const val PERFECT_LESSON = 15L
    const val DAILY_GOAL = 25L
    const val MODULE_COMPLETION = 100L
    const val DAILY_REPEAT_LIMIT = 25L
    const val DAILY_GOAL_TARGET = 50L

    val dailyGoalEventKinds = setOf(
        XpEventKind.CORRECT_ANSWER,
        XpEventKind.REPEAT_CORRECT_ANSWER,
        XpEventKind.LESSON_COMPLETION,
        XpEventKind.PERFECT_LESSON,
        XpEventKind.MODULE_COMPLETION
    )
}

object LevelCalculator {
    fun lifetimeXp(events: List<XpEvent>): Long =
        events.fold(0L) { total, event -> Math.addExact(total, event.amount) }

    fun xpAtLevel(level: Int): Long {
        require(level >= 1) { "Level muss mindestens 1 sein." }
        val n = level.toLong() - 1L
        return Math.multiplyExact(Math.multiplyExact(25L, n), Math.addExact(n, 3L))
    }

    fun levelForLifetimeXp(lifetimeXp: Long): Int {
        require(lifetimeXp >= 0L) { "Lifetime-XP dürfen nicht negativ sein." }
        var low = 1L
        var high = Int.MAX_VALUE.toLong()
        while (low < high) {
            val mid = low + (high - low + 1L) / 2L
            val threshold = try {
                xpAtLevel(mid.toInt())
            } catch (_: ArithmeticException) {
                null
            }
            if (threshold != null && threshold <= lifetimeXp) low = mid else high = mid - 1L
        }
        return low.toInt()
    }

    fun progressForLifetimeXp(lifetimeXp: Long): LevelProgress {
        val level = levelForLifetimeXp(lifetimeXp)
        val currentThreshold = xpAtLevel(level)
        val nextThreshold = try {
            xpAtLevel(Math.addExact(level, 1))
        } catch (_: ArithmeticException) {
            Long.MAX_VALUE
        }
        val required = nextThreshold - currentThreshold
        val inLevel = lifetimeXp - currentThreshold
        return LevelProgress(level, inLevel, required, required - inLevel)
    }

    fun xpRequiredForNextLevel(lifetimeXp: Long): Long =
        progressForLifetimeXp(lifetimeXp).xpForLevel

    fun xpRemainingToNextLevel(lifetimeXp: Long): Long =
        progressForLifetimeXp(lifetimeXp).xpRemaining
}

data class AnswerRewardResult(
    val xpAwarded: Long,
    val duplicate: Boolean,
    val dailyRepeatLimitReached: Boolean
)

data class AttemptProgress(
    val correctQuestionIds: Set<String> = emptySet(),
    val incorrectQuestionIds: Set<String> = emptySet(),
    val isCompleted: Boolean = false,
    val xpAwarded: Long = 0L
)
