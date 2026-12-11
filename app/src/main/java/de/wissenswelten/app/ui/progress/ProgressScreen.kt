package de.wissenswelten.app.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.LearningWorld
import de.wissenswelten.app.domain.progress.DailyGoalProgress
import de.wissenswelten.app.domain.progress.LevelProgress
import de.wissenswelten.app.domain.progress.XpEvent
import de.wissenswelten.app.domain.progress.XpEventKind
import de.wissenswelten.app.ui.components.DailyGoalCard
import de.wissenswelten.app.ui.components.SectionTitle
import de.wissenswelten.app.ui.theme.WissensweltenColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProgressScreen(
    progress: LearningProgress,
    worlds: List<LearningWorld>,
    levelProgress: LevelProgress,
    dailyGoalProgress: DailyGoalProgress,
    xpHistory: List<XpEvent>
) {
    val total = worlds.sumOf { it.lessons.size }
    val done = worlds.sumOf { world -> world.lessons.count { it.id in progress.completedLessonIds } }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = WissensweltenColors.Purple) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(
                        "${progress.xp} XP",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Level ${levelProgress.level}",
                        color = WissensweltenColors.Gold,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LinearProgressIndicator(
                        progress = { levelProgress.progressFraction },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(8.dp),
                        color = WissensweltenColors.Gold,
                        trackColor = Color.White.copy(alpha = .25f)
                    )
                    Text(
                        "${levelProgress.xpRemaining} XP bis Level ${levelProgress.level + 1}",
                        color = Color.White.copy(alpha = .9f),
                        modifier = Modifier.padding(top = 8.dp),
                        fontSize = 12.sp
                    )
                }
            }
        }
        item { DailyGoalCard(dailyGoalProgress) }
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = WissensweltenColors.Purple) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Deine Reise in Zahlen", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Jede richtige Antwort bringt dich weiter.", color = Color.White.copy(alpha = .82f))
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$done", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            " / $total Lektionen abgeschlossen",
                            color = Color.White,
                            modifier = Modifier.padding(start = 8.dp, bottom = 7.dp)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else done.toFloat() / total },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp),
                        color = WissensweltenColors.Gold,
                        trackColor = Color.White.copy(alpha = .25f)
                    )
                }
            }
        }
        item { SectionTitle("DEINE XP-BELOHNUNGEN") }
        if (xpHistory.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(17.dp), color = Color.White) {
                    Text(
                        "Deine verdienten XP erscheinen hier.",
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        color = Color.Gray
                    )
                }
            }
        } else {
            items(xpHistory, key = { it.eventId }) { event ->
                val relatedName = event.relatedContentName(worlds)
                Surface(shape = RoundedCornerShape(17.dp), color = Color.White) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                event.kind.displayTitle(),
                                color = WissensweltenColors.Ink,
                                fontWeight = FontWeight.Bold
                            )
                            if (relatedName != null) {
                                Text(relatedName, color = Color.Gray, fontSize = 12.sp)
                            }
                            event.displayTimestamp()?.let { timestamp ->
                                Text(timestamp, color = Color.Gray, fontSize = 11.sp)
                            }
                        }
                        Text(
                            "+${event.amount} XP",
                            color = WissensweltenColors.Purple,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
        worlds.forEach { world ->
            item { SectionTitle("${world.emoji}  ${world.name.uppercase()}") }
            items(world.lessons) { lesson ->
                val isDone = lesson.id in progress.completedLessonIds
                val best = progress.bestQuizScores[lesson.id]
                Surface(shape = RoundedCornerShape(17.dp), color = Color.White) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(lesson.title, color = WissensweltenColors.Ink, fontWeight = FontWeight.Bold)
                            Text(
                                if (best != null) "Bestes Ergebnis: $best/${lesson.questions.size} richtig"
                                else if (isDone) "Abgeschlossen" else "Noch offen",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            if (isDone) "✓" else "·",
                            color = if (isDone) WissensweltenColors.Mint else Color.LightGray,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private val xpHistoryDateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm", Locale.GERMAN)

internal fun XpEventKind.displayTitle(): String = when (this) {
    XpEventKind.CORRECT_ANSWER -> "Richtige Antwort"
    XpEventKind.REPEAT_CORRECT_ANSWER -> "Richtige Antwort (Wiederholung)"
    XpEventKind.LESSON_COMPLETION -> "Lektion abgeschlossen"
    XpEventKind.PERFECT_LESSON -> "Perfekte Lektion"
    XpEventKind.DAILY_GOAL -> "Tagesziel erreicht"
    XpEventKind.MODULE_COMPLETION -> "Modul abgeschlossen"
    XpEventKind.LEGACY_MIGRATION -> "XP-Stand aus Version 1.2 übernommen"
}

private fun XpEvent.relatedContentName(worlds: List<LearningWorld>): String? {
    val moduleName = moduleId?.let { id ->
        worlds.asSequence().flatMap { it.modules.asSequence() }.firstOrNull { it.id == id }?.title
    }
    return moduleName ?: lessonId?.let { id ->
        worlds.asSequence().flatMap { it.lessons.asSequence() }.firstOrNull { it.id == id }?.title
    }
}

internal fun XpEvent.displayTimestamp(): String? {
    if (kind == XpEventKind.LEGACY_MIGRATION) return null
    return occurredAtEpochMillis?.let { timestamp ->
        xpHistoryDateFormat.format(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()))
    }
}
