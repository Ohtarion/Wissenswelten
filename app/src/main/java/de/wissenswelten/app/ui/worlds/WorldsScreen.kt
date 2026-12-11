package de.wissenswelten.app.ui.worlds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import de.wissenswelten.app.ui.components.WorldCard
import de.wissenswelten.app.ui.theme.WissensweltenColors
import de.wissenswelten.app.ui.theme.composeColor

@Composable
fun WorldsScreen(
    progress: LearningProgress,
    worlds: List<LearningWorld>,
    selectedWorld: LearningWorld?,
    onSelectWorld: (LearningWorld?) -> Unit,
    onSelectLesson: (Lesson) -> Unit,
    onElements: () -> Unit
) {
    if (selectedWorld == null) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Wähle deine nächste Entdeckung.", color = Color.Gray) }
            items(worlds) { world -> WorldCard(world, progress) { onSelectWorld(world) } }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            TextButton(onClick = { onSelectWorld(null) }, modifier = Modifier.padding(start = 10.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("Alle Lernwelten")
            }
            Text(selectedWorld.description, Modifier.padding(horizontal = 20.dp), color = Color.Gray)
            if (selectedWorld.id == "chem") {
                Surface(
                    onClick = onElements,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = WissensweltenColors.ElementsCardContainer
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("⚗", fontSize = 24.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Interaktives Periodensystem", color = WissensweltenColors.Ink, fontWeight = FontWeight.Bold)
                            Text("Elemente suchen, filtern und vergleichen", color = Color.Gray, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null)
                    }
                }
            }
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                selectedWorld.modules.forEach { module ->
                    item {
                        val moduleDone = module.lessons.count { it.id in progress.completedLessonIds }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = WissensweltenColors.ModuleHeaderContainer
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp)) {
                                Text(module.title, color = WissensweltenColors.Ink, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "${module.description} · ${moduleDone}/${module.lessons.size} Lektionen · ${module.difficulty.name.lowercase().replaceFirstChar(Char::uppercase)}",
                                    color = Color(0xFF6B6178),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    items(module.lessons) { lesson ->
                        val done = lesson.id in progress.completedLessonIds
                        val missingPrerequisites = lesson.prerequisiteLessonIds.filterNot {
                            it in progress.completedLessonIds
                        }
                        val available = done || missingPrerequisites.isEmpty()
                        val missingTitles = missingPrerequisites.map { prerequisiteId ->
                            selectedWorld.lessons.firstOrNull { it.id == prerequisiteId }?.title ?: prerequisiteId
                        }
                        Surface(
                            onClick = { if (available) onSelectLesson(lesson) },
                            enabled = available,
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            shadowElevation = if (available) 1.dp else 0.dp
                        ) {
                            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = selectedWorld.composeColor.copy(alpha = if (available) 1f else 0.45f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            lesson.symbol,
                                            color = WissensweltenColors.Ink,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(Modifier.width(13.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        lesson.title,
                                        color = if (available) WissensweltenColors.Ink else WissensweltenColors.Ink.copy(alpha = 0.55f),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(lesson.subtitle, color = Color.Gray, fontSize = 12.sp)
                                    Text(
                                        "${lesson.estimatedMinutes} Min. · ${lesson.difficulty.name.lowercase().replaceFirstChar(Char::uppercase)} · +${lesson.xpPerCorrect} XP je Antwort",
                                        color = WissensweltenColors.Purple,
                                        fontSize = 10.sp
                                    )
                                    if (!available) {
                                        Text(
                                            "Voraussetzung: ${missingTitles.joinToString()}",
                                            color = Color(0xFF766E80),
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            "Warum: ${lesson.prerequisiteReason}",
                                            color = Color(0xFF766E80),
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Text(
                                    when {
                                        done -> "✓"
                                        available -> "→"
                                        else -> "🔒"
                                    },
                                    color = if (done) WissensweltenColors.Mint else if (available) WissensweltenColors.Purple else Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
