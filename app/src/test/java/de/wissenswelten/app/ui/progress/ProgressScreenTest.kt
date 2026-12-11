package de.wissenswelten.app.ui.progress

import de.wissenswelten.app.domain.progress.XpEvent
import de.wissenswelten.app.domain.progress.XpEventKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressScreenTest {
    @Test
    fun xpEventsUseGermanUserFacingNames() {
        val titles = XpEventKind.entries.associateWith { it.displayTitle() }

        assertEquals("Richtige Antwort", titles[XpEventKind.CORRECT_ANSWER])
        assertEquals("Richtige Antwort (Wiederholung)", titles[XpEventKind.REPEAT_CORRECT_ANSWER])
        assertEquals("Lektion abgeschlossen", titles[XpEventKind.LESSON_COMPLETION])
        assertEquals("Perfekte Lektion", titles[XpEventKind.PERFECT_LESSON])
        assertEquals("Tagesziel erreicht", titles[XpEventKind.DAILY_GOAL])
        assertEquals("Modul abgeschlossen", titles[XpEventKind.MODULE_COMPLETION])
        assertEquals("XP-Stand aus Version 1.2 übernommen", titles[XpEventKind.LEGACY_MIGRATION])
        assertFalse(titles.values.any { it.contains('_') })
    }

    @Test
    fun legacyXpEventDoesNotShowAnInventedTimestamp() {
        val event = XpEvent(
            eventId = "legacy_migration_v1_2",
            kind = XpEventKind.LEGACY_MIGRATION,
            amount = 400L,
            occurredAtEpochMillis = null,
            localDate = null,
            timezoneId = null
        )

        assertNull(event.displayTimestamp())
    }
}
