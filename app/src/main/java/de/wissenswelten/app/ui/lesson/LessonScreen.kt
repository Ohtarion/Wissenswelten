package de.wissenswelten.app.ui.lesson

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.wissenswelten.app.domain.content.LessonSection
import de.wissenswelten.app.domain.content.SectionType
import de.wissenswelten.app.ui.math.LinearAlgebraVisualization
import de.wissenswelten.app.ui.theme.WissensweltenColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LessonScreen(
    uiState: LessonUiState,
    alreadyDone: Boolean,
    bestScore: Int,
    onSelectAnswer: (String) -> Unit,
    onSubmitOrAdvance: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit
) {
    val lesson = uiState.lesson
    val question = uiState.currentQuestion
    val isCorrect = uiState.isCurrentSelectionCorrect
    val scrollState = rememberScrollState()
    val feedbackRequester = remember { BringIntoViewRequester() }
    val questionRequester = remember { BringIntoViewRequester() }
    val lastQuestionIndex = remember { mutableIntStateOf(uiState.questionIndex) }
    val hasLoadedAttempt = remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isLoadingAttempt, uiState.questionIndex) {
        if (uiState.isLoadingAttempt) {
            lastQuestionIndex.intValue = uiState.questionIndex
        } else if (!hasLoadedAttempt.value) {
            lastQuestionIndex.intValue = uiState.questionIndex
            hasLoadedAttempt.value = true
        } else if (lastQuestionIndex.intValue != uiState.questionIndex) {
            questionRequester.bringIntoView()
            lastQuestionIndex.intValue = uiState.questionIndex
        }
    }
    LaunchedEffect(uiState.checked) {
        if (uiState.checked && !uiState.finished) {
            feedbackRequester.bringIntoView()
        }
    }

    Surface(Modifier.fillMaxSize(), color = WissensweltenColors.Cream) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(WissensweltenColors.Ink)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "LERNLEKTION",
                        color = WissensweltenColors.Gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp
                    )
                    Text(lesson.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            if (!uiState.finished) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                        .padding(bottom = 88.dp)
                ) {
                    Text(
                        "DEIN LERNZIEL",
                        color = WissensweltenColors.Purple,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp
                    )
                    lesson.learningObjectives.forEach { objective ->
                        Text("• ${objective.text}", color = WissensweltenColors.Ink, fontSize = 15.sp, lineHeight = 22.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Surface(shape = RoundedCornerShape(22.dp), color = Color.White) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(
                                lesson.symbol,
                                color = WissensweltenColors.Purple,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(lesson.introduction, color = WissensweltenColors.Ink, fontSize = 14.sp, lineHeight = 21.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearAlgebraVisualization(lesson.visualization)
                    if (lesson.visualization != null) Spacer(Modifier.height(10.dp))
                    lesson.sections.forEach { section -> LessonSectionCard(section) }
                    if (lesson.summary.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFE8F6EF)) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    "DAS NIMMST DU MIT",
                                    color = WissensweltenColors.ElementsAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp
                                )
                                lesson.summary.forEach {
                                    Text("• $it", color = WissensweltenColors.Ink, fontSize = 13.sp, lineHeight = 19.sp)
                                }
                            }
                        }
                    }
                    if (lesson.sources.isNotEmpty()) {
                        val uriHandler = LocalUriHandler.current
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                "WEITERLESEN",
                                color = WissensweltenColors.Purple,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                            lesson.sources.forEach { source ->
                                TextButton(onClick = { runCatching { uriHandler.openUri(source.url) } }) {
                                    Text("${source.title} · ${source.institution}", textAlign = TextAlign.Start)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "FRAGE ${uiState.questionIndex + 1} VON ${lesson.questions.size}",
                            color = WissensweltenColors.Purple,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${uiState.correctCount} richtig", color = Color.Gray, fontSize = 11.sp)
                    }
                    LinearProgressIndicator(
                        progress = { (uiState.questionIndex + if (uiState.checked) 1 else 0).toFloat() / lesson.questions.size },
                        modifier = Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 13.dp).height(6.dp),
                        color = WissensweltenColors.Purple,
                        trackColor = Color(0xFFE9E3EF)
                    )
                    Text(
                        question.prompt,
                        modifier = Modifier.bringIntoViewRequester(questionRequester),
                        color = WissensweltenColors.Ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 23.sp
                    )
                    uiState.errorMessage?.let { errorMessage ->
                        Text(
                            errorMessage,
                            color = Color(0xFFB54735),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    question.answers.forEachIndexed { index, answer ->
                        val isSelected = uiState.selectedAnswerId == answer.id
                        val background = when {
                            uiState.checked && answer.isCorrect -> Color(0xFFDDF5E9)
                            uiState.checked && isSelected -> Color(0xFFFFE2DF)
                            isSelected -> WissensweltenColors.PurpleContainer
                            else -> Color.White
                        }
                        Surface(
                            onClick = { if (!uiState.checked) onSelectAnswer(answer.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = background,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) WissensweltenColors.Purple else Color(0xFFECE7F0)
                            ),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${'A' + index}", color = WissensweltenColors.Purple, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(10.dp))
                                Text(answer.text, color = WissensweltenColors.Ink, modifier = Modifier.weight(1f), lineHeight = 20.sp)
                                if (uiState.checked && answer.isCorrect) {
                                    Text("✓", color = Color(0xFF198754), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    if (uiState.checked) {
                        Column(
                            modifier = Modifier.bringIntoViewRequester(feedbackRequester),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                if (isCorrect) {
                                    if (uiState.lastAnswerXpAwarded > 0L) {
                                        "Richtig! +${uiState.lastAnswerXpAwarded} XP"
                                    } else {
                                        "Richtig! Für diese Antwort gibt es keine weiteren XP."
                                    }
                                } else "Noch nicht ganz – schau dir die Lösung an.",
                                color = if (isCorrect) Color(0xFF198754) else Color(0xFFB54735),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                question.explanation,
                                color = WissensweltenColors.Ink,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
                Surface(color = Color.White, shadowElevation = 8.dp) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(14.dp)
                    ) {
                        Button(
                            onClick = onSubmitOrAdvance,
                            enabled = !uiState.isProcessing && !uiState.isLoadingAttempt &&
                                uiState.attemptId != null &&
                                (uiState.checked || uiState.selectedAnswerId != null),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WissensweltenColors.Purple)
                        ) {
                            Text(
                                when {
                                    !uiState.checked -> "Antwort prüfen"
                                    uiState.questionIndex == lesson.questions.lastIndex -> "Ergebnis ansehen"
                                    else -> "Nächste Frage"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        if (alreadyDone) {
                            Text(
                                "Schon abgeschlossen · bisher bestes Ergebnis: $bestScore/${lesson.questions.size}",
                                Modifier.fillMaxWidth().padding(top = 6.dp),
                                textAlign = TextAlign.Center,
                                color = Color.Gray,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            } else {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (uiState.correctCount == lesson.questions.size) "✦" else "◎",
                        color = WissensweltenColors.Purple,
                        fontSize = 58.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (uiState.correctCount == lesson.questions.size) "Stark gemacht!" else "Runde geschafft!",
                        color = WissensweltenColors.Ink,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "${uiState.correctCount} von ${lesson.questions.size} Fragen richtig",
                        color = Color.Gray,
                        fontSize = 16.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
                        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "+${uiState.xpAwardedThisAttempt} XP in diesem Versuch",
                                color = WissensweltenColors.Purple,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                if (uiState.hadIncorrectAnswer) {
                                    "Lektion abgeschlossen – dieser Versuch war nicht perfekt."
                                } else {
                                    "Lektionsabschluss und berechtigte Boni sind berücksichtigt."
                                },
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                            if (bestScore > 0) {
                                Text(
                                    "Bisheriger Bestwert: ${maxOf(bestScore, uiState.correctCount)}/${lesson.questions.size}",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = onRestart,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(15.dp)
                    ) { Text("Lektion erneut durchführen") }
                    TextButton(onClick = onBack) { Text("Zur Lernwelt zurück") }
                }
            }
        }
    }
}

@Composable
private fun LessonSectionCard(section: LessonSection) {
    val (background, accent) = when (section.type) {
        SectionType.FORMULA -> WissensweltenColors.ModuleHeaderContainer to WissensweltenColors.Purple
        SectionType.EXAMPLE -> Color(0xFFE8F6EF) to WissensweltenColors.ElementsAccent
        SectionType.WARNING -> Color(0xFFFFF0D8) to Color(0xFF9A5A00)
        SectionType.APPLICATION -> Color(0xFFE5F3FA) to Color(0xFF27647A)
        else -> Color.White to WissensweltenColors.Purple
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = background,
        border = BorderStroke(1.dp, accent.copy(alpha = .14f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                section.type.name.replace('_', ' '),
                color = accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            if (section.heading.isNotBlank()) {
                Text(section.heading, color = WissensweltenColors.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Text(
                section.content,
                color = WissensweltenColors.Ink,
                fontSize = if (section.type == SectionType.FORMULA) 16.sp else 14.sp,
                lineHeight = 21.sp
            )
        }
    }
}
