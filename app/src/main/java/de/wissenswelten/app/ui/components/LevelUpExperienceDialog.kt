package de.wissenswelten.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.window.Dialog
import de.wissenswelten.app.domain.progress.LevelUpEvent
import de.wissenswelten.app.ui.theme.WissensweltenColors

@Composable
fun LevelUpExperienceDialog(
    event: LevelUpEvent,
    isAcknowledging: Boolean,
    errorMessage: String?,
    onContinue: () -> Unit
) {
    Dialog(onDismissRequest = {}) {
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("✦", color = WissensweltenColors.Gold, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Level aufgestiegen!",
                    color = WissensweltenColors.Ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(220)) + scaleIn(initialScale = .82f, animationSpec = tween(320))
                ) {
                    Surface(
                        modifier = Modifier.size(112.dp),
                        shape = CircleShape,
                        color = WissensweltenColors.PurpleContainer
                    ) {
                        AnimatedContent(
                            targetState = event.reachedLevel,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = .88f, animationSpec = tween(220))) togetherWith
                                    fadeOut(tween(120))
                            },
                            label = "level-up-number"
                        ) { level ->
                            Box(contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("LEVEL", color = WissensweltenColors.Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "$level",
                                        color = WissensweltenColors.Purple,
                                        fontSize = 38.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    "Du bist jetzt auf Level ${event.reachedLevel}.",
                    color = WissensweltenColors.Ink,
                    textAlign = TextAlign.Center
                )
                Text(
                    "${event.lifetimeXpAtLevelUp} XP insgesamt",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
                if (errorMessage != null) {
                    Text(
                        errorMessage,
                        color = Color(0xFFB54735),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Button(
                    onClick = onContinue,
                    enabled = !isAcknowledging,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WissensweltenColors.Purple)
                ) {
                    Text("Weiter", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
