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
import de.wissenswelten.app.ui.components.SectionTitle
import de.wissenswelten.app.ui.theme.WissensweltenColors

@Composable
fun ProgressScreen(progress: LearningProgress, worlds: List<LearningWorld>) {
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
