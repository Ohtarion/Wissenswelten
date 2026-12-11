package de.wissenswelten.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import de.wissenswelten.app.domain.content.LearningWorld

object WissensweltenColors {
    val Ink = Color(0xFF251D38)
    val Purple = Color(0xFF7856D8)
    val Cream = Color(0xFFFFF8EE)
    val Gold = Color(0xFFFFC857)
    val Mint = Color(0xFF62C9A5)
    val PurpleContainer = Color(0xFFE9DFFF)
    val ModuleHeaderContainer = Color(0xFFEDE7FA)
    val ElementsCardContainer = Color(0xFFD9F4E9)
    val ElementsAccent = Color(0xFF24765C)
    val ElementsSubtext = Color(0xFF5F6F68)
    val DarkCardSurface = Color(0xFF29213D)
    val XpBadgeSurface = Color(0xFF403452)
}

private val LightColorScheme = lightColorScheme(
    primary = WissensweltenColors.Purple,
    secondary = WissensweltenColors.Mint,
    background = WissensweltenColors.Cream,
    surface = Color.White
)

@Composable
fun WissensweltenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        content = content
    )
}

val LearningWorld.composeColor: Color
    get() = runCatching { Color(android.graphics.Color.parseColor(colorHex)) }
        .getOrDefault(WissensweltenColors.Purple)
