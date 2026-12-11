package de.wissenswelten.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.wissenswelten.app.domain.content.ContentIssue
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.LearningWorld
import de.wissenswelten.app.domain.progress.DailyGoalProgress
import de.wissenswelten.app.ui.theme.WissensweltenColors
import de.wissenswelten.app.ui.theme.composeColor

@Composable
fun TopHeader(xp: Long, level: Int, title: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(WissensweltenColors.Ink)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "DEIN WISSENSPFAD",
                color = WissensweltenColors.Gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.8.sp
            )
            Text(
                title,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Surface(
            modifier = Modifier.widthIn(min = 104.dp, max = 156.dp),
            color = WissensweltenColors.XpBadgeSurface,
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "Level $level",
                    color = WissensweltenColors.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    "★ $xp XP",
                    color = WissensweltenColors.Gold,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun WorldCard(world: LearningWorld, progress: LearningProgress, onClick: () -> Unit) {
    val done = world.lessons.count { it.id in progress.completedLessonIds }
    Surface(onClick = onClick, shape = RoundedCornerShape(22.dp), color = Color.White, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = world.composeColor,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) { Text(world.emoji, fontSize = 28.sp) }
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(world.name, color = WissensweltenColors.Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(world.description, color = Color.Gray, fontSize = 12.sp)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = "Öffnen", tint = Color.Gray)
            }
            Spacer(Modifier.height(13.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { if (world.lessons.isEmpty()) 0f else done.toFloat() / world.lessons.size },
                    modifier = Modifier.weight(1f).height(7.dp),
                    color = WissensweltenColors.Mint,
                    trackColor = Color(0xFFF0EDF4)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "$done/${world.lessons.size}",
                    color = Color.Gray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun StatCard(emoji: String, value: String, label: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, color = WissensweltenColors.Purple, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(value, color = WissensweltenColors.Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(label, color = Color.Gray, fontSize = 10.sp)
        }
    }
}

@Composable
fun DailyGoalCard(progress: DailyGoalProgress, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Dein Tagesziel",
                    modifier = Modifier.weight(1f),
                    color = WissensweltenColors.Ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "${progress.displayedXp} / ${progress.targetXp} XP",
                    color = WissensweltenColors.Purple,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { progress.progressFraction },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = WissensweltenColors.Mint,
                trackColor = Color(0xFFE9E3EF)
            )
            Text(
                when {
                    progress.isComplete && progress.bonusAwarded -> "Tagesziel erreicht! +25 Bonus-XP"
                    progress.isComplete -> "Tagesziel erreicht!"
                    else -> "Noch ${progress.remainingXp} XP bis zu deinem Tagesziel!"
                },
                color = if (progress.isComplete) WissensweltenColors.ElementsAccent else Color.Gray,
                fontSize = 12.sp,
                fontWeight = if (progress.isComplete) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        title,
        color = WissensweltenColors.Ink,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.4.sp
    )
}

@Composable
fun ContentLoadingScreen() {
    Box(Modifier.fillMaxSize().background(WissensweltenColors.Cream), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = WissensweltenColors.Purple)
            Spacer(Modifier.height(12.dp))
            Text("Wissenswelten werden geladen …", color = WissensweltenColors.Ink)
        }
    }
}

@Composable
fun ContentUnavailableScreen(issues: List<ContentIssue>) {
    Column(
        Modifier.fillMaxSize().background(WissensweltenColors.Cream).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Lerninhalte konnten nicht geladen werden",
            color = WissensweltenColors.Ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            issues.firstOrNull()?.message ?: "Das Inhaltsmanifest enthält keine Lernwelten.",
            color = Color.DarkGray
        )
    }
}
