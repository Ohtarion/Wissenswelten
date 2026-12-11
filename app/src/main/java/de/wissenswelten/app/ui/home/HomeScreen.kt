package de.wissenswelten.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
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
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.progress.DailyGoalProgress
import de.wissenswelten.app.ui.components.DailyGoalCard
import de.wissenswelten.app.ui.components.SectionTitle
import de.wissenswelten.app.ui.components.StatCard
import de.wissenswelten.app.ui.components.WorldCard
import de.wissenswelten.app.ui.theme.WissensweltenColors

@Composable
fun HomeScreen(
    progress: LearningProgress,
    dailyGoalProgress: DailyGoalProgress,
    worlds: List<LearningWorld>,
    onContinue: (Lesson) -> Unit,
    onWorld: (LearningWorld) -> Unit,
    onElements: () -> Unit
) {
    val total = worlds.sumOf { it.lessons.size }
    val completeCount = worlds.sumOf { world -> world.lessons.count { it.id in progress.completedLessonIds } }
    val nextLesson = worlds.flatMap { it.lessons }.firstOrNull { lesson ->
        lesson.id !in progress.completedLessonIds &&
            lesson.prerequisiteLessonIds.all { it in progress.completedLessonIds }
    } ?: worlds.first().lessons.first()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(shape = RoundedCornerShape(26.dp), color = WissensweltenColors.Purple) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Hallo, Entdecker! ✨", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Heute ist ein guter Tag für eine neue Erkenntnis.", color = Color.White.copy(alpha = .88f))
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "DEIN GESAMTFORTSCHRITT",
                                color = Color.White.copy(alpha = .75f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Text("$completeCount von $total Lektionen", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Text("✦", color = WissensweltenColors.Gold, fontSize = 34.sp)
                    }
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else completeCount.toFloat() / total },
                        modifier = Modifier.fillMaxWidth().padding(top = 9.dp).height(8.dp),
                        color = WissensweltenColors.Gold,
                        trackColor = Color.White.copy(alpha = .22f)
                    )
                }
            }
        }
        item { DailyGoalCard(dailyGoalProgress) }
        item {
            Surface(
                onClick = { onContinue(nextLesson) },
                shape = RoundedCornerShape(22.dp),
                color = WissensweltenColors.DarkCardSurface
            ) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (completeCount == 0) "DEIN ERSTER SCHRITT" else "WEITERLERNEN",
                            color = WissensweltenColors.Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Text(nextLesson.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${worldFor(nextLesson, worlds).name} · ${nextLesson.subtitle}",
                            color = Color.White.copy(alpha = .72f),
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = "Lektion fortsetzen", tint = WissensweltenColors.Gold)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("★", "${progress.xp}", "XP", Modifier.weight(1f))
                StatCard("✓", "$completeCount", "Lektionen", Modifier.weight(1f))
                StatCard("◎", "$total", "im Pfad", Modifier.weight(1f))
            }
        }
        item { SectionTitle("DEINE LERNWELTEN") }
        items(worlds) { world -> WorldCard(world, progress) { onWorld(world) } }
        item {
            Surface(
                onClick = onElements,
                shape = RoundedCornerShape(20.dp),
                color = WissensweltenColors.ElementsCardContainer
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("⚗", color = WissensweltenColors.ElementsAccent, fontSize = 30.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Periodensystem entdecken", color = WissensweltenColors.Ink, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "Alle 118 Elemente suchen und erkunden",
                            color = WissensweltenColors.ElementsSubtext,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = "Öffnen", tint = WissensweltenColors.Ink)
                }
            }
        }
    }
}

private fun worldFor(lesson: Lesson, worlds: List<LearningWorld>): LearningWorld =
    worlds.firstOrNull { world -> world.lessons.any { it.id == lesson.id } } ?: worlds.first()
