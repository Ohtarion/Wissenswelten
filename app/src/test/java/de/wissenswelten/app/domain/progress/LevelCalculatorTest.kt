package de.wissenswelten.app.domain.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LevelCalculatorTest {
    @Test
    fun sumsLifetimeEventsWithLongOverflowProtection() {
        fun event(id: String, amount: Long) = XpEvent(
            eventId = id,
            kind = XpEventKind.CORRECT_ANSWER,
            amount = amount,
            occurredAtEpochMillis = 1L,
            localDate = "2026-01-01",
            timezoneId = "UTC"
        )

        assertEquals(
            Long.MAX_VALUE,
            LevelCalculator.lifetimeXp(listOf(event("first", Long.MAX_VALUE)))
        )
        assertThrows(ArithmeticException::class.java) {
            LevelCalculator.lifetimeXp(
                listOf(event("first", Long.MAX_VALUE), event("second", 1L))
            )
        }
    }

    @Test
    fun calculatesSpecifiedLevelThresholdsAndRemainders() {
        assertEquals(0L, LevelCalculator.xpAtLevel(1))
        assertEquals(100L, LevelCalculator.xpAtLevel(2))
        assertEquals(250L, LevelCalculator.xpAtLevel(3))
        assertEquals(2_700L, LevelCalculator.xpAtLevel(10))
        assertEquals(10_450L, LevelCalculator.xpAtLevel(20))

        assertEquals(1, LevelCalculator.levelForLifetimeXp(99L))
        assertEquals(2, LevelCalculator.levelForLifetimeXp(100L))
        assertEquals(3, LevelCalculator.levelForLifetimeXp(250L))
        assertEquals(10, LevelCalculator.levelForLifetimeXp(2_700L))
        assertEquals(20, LevelCalculator.levelForLifetimeXp(10_450L))

        val progress = LevelCalculator.progressForLifetimeXp(120L)
        assertEquals(2, progress.level)
        assertEquals(20L, progress.xpInLevel)
        assertEquals(150L, progress.xpForLevel)
        assertEquals(130L, progress.xpRemaining)
        assertEquals(150L, LevelCalculator.xpRequiredForNextLevel(120L))
        assertEquals(130L, LevelCalculator.xpRemainingToNextLevel(120L))
    }

    @Test
    fun supportsLongLifetimeXpAndRejectsInvalidInputs() {
        assertEquals(
            LevelCalculator.levelForLifetimeXp(Long.MAX_VALUE),
            LevelCalculator.progressForLifetimeXp(Long.MAX_VALUE).level
        )
        assertThrows(IllegalArgumentException::class.java) {
            LevelCalculator.levelForLifetimeXp(-1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LevelCalculator.xpAtLevel(0)
        }
        assertThrows(ArithmeticException::class.java) {
            LevelCalculator.xpAtLevel(Int.MAX_VALUE)
        }
    }
}
