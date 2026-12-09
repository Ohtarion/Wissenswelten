package de.wissenswelten.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

private val Ink = Color(0xFF251D38)
private val Purple = Color(0xFF7856D8)
private val Cream = Color(0xFFFFF8EE)
private val Gold = Color(0xFFFFC857)
private val Mint = Color(0xFF62C9A5)

private data class ProgressSnapshot(
    val xp: Int = 0,
    val completed: Set<String> = emptySet(),
    val bestScores: Map<String, Int> = emptyMap()
)

private class ProgressRepository(context: Context) {
    private val preferences = context.getSharedPreferences("learning", Context.MODE_PRIVATE)

    fun load(): ProgressSnapshot {
        val scores = runCatching {
            val json = JSONObject(preferences.getString("best_scores", "{}") ?: "{}")
            json.keys().asSequence().associateWith { key -> json.optInt(key, 0) }
        }.getOrDefault(emptyMap())
        return ProgressSnapshot(
            xp = preferences.getInt("xp", 0),
            completed = preferences.getStringSet("completed", emptySet())?.toSet() ?: emptySet(),
            bestScores = scores
        )
    }

    fun addAnswerXp(amount: Int, update: (ProgressSnapshot) -> Unit) {
        val current = load()
        val next = current.copy(xp = current.xp + amount)
        preferences.edit().putInt("xp", next.xp).apply()
        update(next)
    }

    fun finishLesson(lesson: Lesson, correct: Int, update: (ProgressSnapshot) -> Unit) {
        val current = load()
        val completed = current.completed + lesson.id
        val scores = current.bestScores + (lesson.id to maxOf(current.bestScores[lesson.id] ?: 0, correct))
        val firstCompletion = lesson.id !in current.completed
        val next = current.copy(
            xp = current.xp + if (firstCompletion) lesson.completionBonus else 0,
            completed = completed,
            bestScores = scores
        )
        val scoreJson = JSONObject().apply { next.bestScores.forEach { (id, value) -> put(id, value) } }
        preferences.edit().putInt("xp", next.xp).putStringSet("completed", next.completed)
            .putString("best_scores", scoreJson.toString()).apply()
        update(next)
    }
}

private enum class AppTab(val label: String) {
    HOME("Start"), WORLDS("Lernwelten"), ELEMENTS("Elemente"), PROGRESS("Fortschritt")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = ProgressRepository(this)
        setContent {
            var progress by remember { mutableStateOf(repository.load()) }
            MaterialTheme(colorScheme = lightColorScheme(primary = Purple, secondary = Mint, background = Cream, surface = Color.White)) {
                WissensweltenApp(
                    progress = progress,
                    onCorrectAnswer = { lesson -> repository.addAnswerXp(lesson.xpPerCorrect) { progress = it } },
                    onFinishLesson = { lesson, correct -> repository.finishLesson(lesson, correct) { progress = it } }
                )
            }
        }
    }
}

@Composable
private fun WissensweltenApp(
    progress: ProgressSnapshot,
    onCorrectAnswer: (Lesson) -> Unit,
    onFinishLesson: (Lesson, Int) -> Unit
) {
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var selectedWorld by remember { mutableStateOf<LearningWorld?>(null) }
    var selectedLesson by remember { mutableStateOf<Lesson?>(null) }
    var showElements by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedLesson != null || showElements || selectedWorld != null) {
        when {
            selectedLesson != null -> selectedLesson = null
            showElements -> { showElements = false; selectedTab = AppTab.HOME }
            selectedWorld != null -> selectedWorld = null
        }
    }

    if (selectedLesson != null) {
        LessonScreen(
            lesson = selectedLesson!!,
            alreadyDone = selectedLesson!!.id in progress.completed,
            bestScore = progress.bestScores[selectedLesson!!.id] ?: 0,
            onCorrectAnswer = { onCorrectAnswer(selectedLesson!!) },
            onFinish = { correct -> onFinishLesson(selectedLesson!!, correct) },
            onBack = { selectedLesson = null }
        )
        return
    }
    if (showElements) {
        PeriodicTableScreen(onBack = { showElements = false; selectedTab = AppTab.HOME })
        return
    }

    Scaffold(
        containerColor = Cream,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = {
                            selectedTab = tab
                            selectedWorld = null
                            if (tab == AppTab.ELEMENTS) showElements = true
                        },
                        icon = {
                            Icon(
                                when (tab) {
                                    AppTab.HOME -> Icons.Default.Home
                                    AppTab.WORLDS -> Icons.Default.MenuBook
                                    AppTab.ELEMENTS -> Icons.Default.Science
                                    AppTab.PROGRESS -> Icons.Default.QueryStats
                                },
                                contentDescription = null
                            )
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Purple, indicatorColor = Color(0xFFE9DFFF))
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopHeader(progress.xp, if (selectedWorld != null) selectedWorld!!.name else "Wissenswelten")
            when (selectedTab) {
                AppTab.HOME -> HomeScreen(
                    progress,
                    onContinue = { selectedLesson = it },
                    onWorld = { selectedTab = AppTab.WORLDS; selectedWorld = it },
                    onElements = { selectedTab = AppTab.ELEMENTS; showElements = true }
                )
                AppTab.WORLDS -> WorldsScreen(
                    progress, selectedWorld, { selectedWorld = it },
                    { selectedLesson = it },
                    { selectedTab = AppTab.ELEMENTS; showElements = true }
                )
                AppTab.ELEMENTS -> HomeScreen(progress, {}, {}, { showElements = true })
                AppTab.PROGRESS -> ProgressScreen(progress)
            }
        }
    }
}

@Composable
private fun TopHeader(xp: Int, title: String) {
    Row(Modifier.fillMaxWidth().background(Ink).padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("DEIN WISSENSPFAD", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        Surface(color = Color(0xFF403452), shape = RoundedCornerShape(18.dp)) {
            Text("★ $xp XP", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Gold, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HomeScreen(
    progress: ProgressSnapshot,
    onContinue: (Lesson) -> Unit,
    onWorld: (LearningWorld) -> Unit,
    onElements: () -> Unit
) {
    val total = learningWorlds.sumOf { it.lessons.size }
    val completeCount = learningWorlds.sumOf { world -> world.lessons.count { it.id in progress.completed } }
    val nextLesson = learningWorlds.flatMap { it.lessons }.firstOrNull { it.id !in progress.completed }
        ?: learningWorlds.first().lessons.first()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Surface(shape = RoundedCornerShape(26.dp), color = Purple) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Hallo, Entdecker! ✨", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Heute ist ein guter Tag für eine neue Erkenntnis.", color = Color.White.copy(alpha = .88f))
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DEIN GESAMTFORTSCHRITT", color = Color.White.copy(alpha = .75f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text("$completeCount von $total Lektionen", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Text("✦", color = Gold, fontSize = 34.sp)
                    }
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else completeCount.toFloat() / total },
                        modifier = Modifier.fillMaxWidth().padding(top = 9.dp).height(8.dp),
                        color = Gold, trackColor = Color.White.copy(alpha = .22f)
                    )
                }
            }
        }
        item {
            Surface(onClick = { onContinue(nextLesson) }, shape = RoundedCornerShape(22.dp), color = Color(0xFF29213D)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (completeCount == 0) "DEIN ERSTER SCHRITT" else "WEITERLERNEN", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(nextLesson.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("${worldFor(nextLesson).name} · ${nextLesson.subtitle}", color = Color.White.copy(alpha = .72f), fontSize = 12.sp)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = "Lektion fortsetzen", tint = Gold)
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
        items(learningWorlds) { world -> WorldCard(world, progress) { onWorld(world) } }
        item {
            Surface(onClick = onElements, shape = RoundedCornerShape(20.dp), color = Color(0xFFD9F4E9)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("⚗", color = Color(0xFF24765C), fontSize = 30.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Periodensystem entdecken", color = Ink, fontWeight = FontWeight.ExtraBold)
                        Text("Alle 118 Elemente suchen und erkunden", color = Color(0xFF5F6F68), fontSize = 12.sp)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = "Öffnen", tint = Ink)
                }
            }
        }
    }
}

@Composable
private fun WorldsScreen(
    progress: ProgressSnapshot,
    selectedWorld: LearningWorld?,
    onSelectWorld: (LearningWorld?) -> Unit,
    onSelectLesson: (Lesson) -> Unit,
    onElements: () -> Unit
) {
    if (selectedWorld == null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("Wähle deine nächste Entdeckung.", color = Color.Gray) }
            items(learningWorlds) { world -> WorldCard(world, progress) { onSelectWorld(world) } }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            TextButton(onClick = { onSelectWorld(null) }, modifier = Modifier.padding(start = 10.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("Alle Lernwelten")
            }
            Text(selectedWorld.description, Modifier.padding(horizontal = 20.dp), color = Color.Gray)
            if (selectedWorld.id == "chem") {
                Surface(
                    onClick = onElements,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFD9F4E9)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("⚗", fontSize = 24.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Interaktives Periodensystem", color = Ink, fontWeight = FontWeight.Bold)
                            Text("Elemente suchen, filtern und vergleichen", color = Color.Gray, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null)
                    }
                }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(selectedWorld.lessons) { lesson ->
                    val done = lesson.id in progress.completed
                    Surface(onClick = { onSelectLesson(lesson) }, shape = RoundedCornerShape(18.dp), color = Color.White, shadowElevation = 1.dp) {
                        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = selectedWorld.color, shape = CircleShape, modifier = Modifier.size(52.dp)) {
                                Box(contentAlignment = Alignment.Center) { Text(lesson.symbol, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(lesson.title, color = Ink, fontWeight = FontWeight.Bold)
                                Text(lesson.subtitle, color = Color.Gray, fontSize = 12.sp)
                                Text("+${lesson.xpPerCorrect} XP je richtige Antwort · +${lesson.completionBonus} XP Abschluss", color = Purple, fontSize = 10.sp)
                            }
                            Text(if (done) "✓" else "→", color = if (done) Mint else Purple, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldCard(world: LearningWorld, progress: ProgressSnapshot, onClick: () -> Unit) {
    val done = world.lessons.count { it.id in progress.completed }
    Surface(onClick = onClick, shape = RoundedCornerShape(22.dp), color = Color.White, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(16.dp), color = world.color, modifier = Modifier.size(56.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text(world.emoji, fontSize = 28.sp) }
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(world.name, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(world.description, color = Color.Gray, fontSize = 12.sp)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = "Öffnen", tint = Color.Gray)
            }
            Spacer(Modifier.height(13.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { if (world.lessons.isEmpty()) 0f else done.toFloat() / world.lessons.size },
                    modifier = Modifier.weight(1f).height(7.dp),
                    color = Mint, trackColor = Color(0xFFF0EDF4)
                )
                Spacer(Modifier.width(10.dp))
                Text("$done/${world.lessons.size}", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatCard(emoji: String, value: String, label: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, color = Purple, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(value, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(label, color = Color.Gray, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
}

@Composable
private fun ProgressScreen(progress: ProgressSnapshot) {
    val total = learningWorlds.sumOf { it.lessons.size }
    val done = learningWorlds.sumOf { world -> world.lessons.count { it.id in progress.completed } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = Purple) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Deine Reise in Zahlen", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Jede richtige Antwort bringt dich weiter.", color = Color.White.copy(alpha = .82f))
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$done", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                        Text(" / $total Lektionen abgeschlossen", color = Color.White, modifier = Modifier.padding(start = 8.dp, bottom = 7.dp))
                    }
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else done.toFloat() / total },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp),
                        color = Gold, trackColor = Color.White.copy(alpha = .25f)
                    )
                }
            }
        }
        learningWorlds.forEach { world ->
            item { SectionTitle("${world.emoji}  ${world.name.uppercase()}") }
            items(world.lessons) { lesson ->
                val isDone = lesson.id in progress.completed
                val best = progress.bestScores[lesson.id]
                Surface(shape = RoundedCornerShape(17.dp), color = Color.White) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(lesson.title, color = Ink, fontWeight = FontWeight.Bold)
                            Text(
                                if (best != null) "Bestes Ergebnis: $best/${lesson.questions.size} richtig"
                                else if (isDone) "Abgeschlossen" else "Noch offen",
                                color = Color.Gray, fontSize = 12.sp
                            )
                        }
                        Text(if (isDone) "✓" else "·", color = if (isDone) Mint else Color.LightGray, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonScreen(
    lesson: Lesson,
    alreadyDone: Boolean,
    bestScore: Int,
    onCorrectAnswer: () -> Unit,
    onFinish: (Int) -> Unit,
    onBack: () -> Unit
) {
    var questionIndex by remember(lesson.id) { mutableIntStateOf(0) }
    var selectedAnswer by remember(lesson.id) { mutableIntStateOf(-1) }
    var checked by remember(lesson.id) { mutableStateOf(false) }
    var correctCount by remember(lesson.id) { mutableIntStateOf(0) }
    var finished by remember(lesson.id) { mutableStateOf(false) }
    val question = lesson.questions[questionIndex]
    val isCorrect = selectedAnswer == question.correctIndex

    Surface(Modifier.fillMaxSize(), color = Cream) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(Ink).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Zurück", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text("LERNLEKTION", color = Gold, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.4.sp)
                    Text(lesson.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            if (!finished) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Text("DEIN LERNZIEL", color = Purple, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, letterSpacing = 1.4.sp)
                    Text(lesson.objective, color = Ink, fontSize = 15.sp, lineHeight = 22.sp)
                    Spacer(Modifier.height(14.dp))
                    Surface(shape = RoundedCornerShape(22.dp), color = Color.White) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text(lesson.symbol, color = Purple, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                            Text(lesson.introduction, color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(12.dp))
                            Text("WISSEN KOMPAKT", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Spacer(Modifier.height(5.dp))
                            Text(lesson.explanation, color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(12.dp))
                            Text("BEISPIEL", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Spacer(Modifier.height(5.dp))
                            Text(lesson.example, color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("FRAGE ${questionIndex + 1} VON ${lesson.questions.size}", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                        Text("$correctCount richtig", color = Color.Gray, fontSize = 11.sp)
                    }
                    LinearProgressIndicator(
                        progress = { (questionIndex + if (checked) 1 else 0).toFloat() / lesson.questions.size },
                        modifier = Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 13.dp).height(6.dp),
                        color = Purple, trackColor = Color(0xFFE9E3EF)
                    )
                    Text(question.prompt, color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 23.sp)
                    Spacer(Modifier.height(8.dp))
                    question.choices.forEachIndexed { index, answer ->
                        val background = when {
                            checked && index == question.correctIndex -> Color(0xFFDDF5E9)
                            checked && index == selectedAnswer -> Color(0xFFFFE2DF)
                            selectedAnswer == index -> Color(0xFFE9DFFF)
                            else -> Color.White
                        }
                        Surface(
                            onClick = { if (!checked) selectedAnswer = index },
                            shape = RoundedCornerShape(14.dp), color = background,
                            border = BorderStroke(1.dp, if (selectedAnswer == index) Purple else Color(0xFFECE7F0)),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${'A' + index}", color = Purple, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(10.dp))
                                Text(answer, color = Ink, modifier = Modifier.weight(1f), lineHeight = 20.sp)
                                if (checked && index == question.correctIndex) Text("✓", color = Color(0xFF198754), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (checked) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (isCorrect) "Richtig! +${lesson.xpPerCorrect} XP" else "Noch nicht ganz – schau dir die Lösung an.",
                            color = if (isCorrect) Color(0xFF198754) else Color(0xFFB54735), fontWeight = FontWeight.Bold
                        )
                        Text(question.explanation, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
                Surface(color = Color.White, shadowElevation = 8.dp) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Button(
                            onClick = {
                                if (!checked && selectedAnswer >= 0) {
                                    checked = true
                                    if (isCorrect) {
                                        correctCount += 1
                                        onCorrectAnswer()
                                    }
                                } else if (checked) {
                                    if (questionIndex == lesson.questions.lastIndex) {
                                        onFinish(correctCount)
                                        finished = true
                                    } else {
                                        questionIndex += 1
                                        selectedAnswer = -1
                                        checked = false
                                    }
                                }
                            },
                            enabled = checked || selectedAnswer >= 0,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Purple)
                        ) {
                            Text(
                                when {
                                    !checked -> "Antwort prüfen"
                                    questionIndex == lesson.questions.lastIndex -> "Ergebnis ansehen"
                                    else -> "Nächste Frage"
                                },
                                fontWeight = FontWeight.Bold, fontSize = 15.sp
                            )
                        }
                        if (alreadyDone) {
                            Text(
                                "Schon abgeschlossen · bisher bestes Ergebnis: $bestScore/${lesson.questions.size}",
                                Modifier.fillMaxWidth().padding(top = 6.dp),
                                textAlign = TextAlign.Center, color = Color.Gray, fontSize = 10.sp
                            )
                        }
                    }
                }
            } else {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Text(if (correctCount == lesson.questions.size) "✦" else "◎", color = Purple, fontSize = 58.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text(if (correctCount == lesson.questions.size) "Stark gemacht!" else "Runde geschafft!", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    Text("$correctCount von ${lesson.questions.size} Fragen richtig", color = Color.Gray, fontSize = 16.sp)
                    Spacer(Modifier.height(18.dp))
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
                        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("+${correctCount * lesson.xpPerCorrect} XP", color = Purple, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                            Text(if (!alreadyDone) "+${lesson.completionBonus} XP Abschlussbonus" else "Abschlussbonus bereits erhalten", color = Color.Gray, fontSize = 12.sp)
                            if (bestScore > 0) Text("Bisheriger Bestwert: ${maxOf(bestScore, correctCount)}/${lesson.questions.size}", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = {
                            questionIndex = 0; selectedAnswer = -1; checked = false; correctCount = 0; finished = false
                        },
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)
                    ) { Text("Lektion erneut durchführen") }
                    TextButton(onClick = onBack) { Text("Zur Lernwelt zurück") }
                }
            }
        }
    }
}

private fun worldFor(lesson: Lesson): LearningWorld = learningWorlds.first { world -> world.lessons.any { it.id == lesson.id } }
