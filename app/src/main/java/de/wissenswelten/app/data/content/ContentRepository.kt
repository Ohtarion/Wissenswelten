package de.wissenswelten.app.data.content

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONObject
import de.wissenswelten.app.domain.content.*

interface ContentRepository {
    fun loadCatalog(): ContentCatalog
    fun loadWorlds(): List<LearningWorld> = loadCatalog().worlds.sortedBy(LearningWorld::order)
    fun loadModules(worldId: String): List<LearningModule> =
        loadCatalog().worlds.firstOrNull { it.id == worldId }?.modules.orEmpty().sortedBy(LearningModule::order)
    fun loadModule(worldId: String, moduleId: String): LearningModule? =
        loadModules(worldId).firstOrNull { it.id == moduleId }
    fun loadLesson(lessonId: String): Lesson? =
        loadCatalog().worlds.asSequence().flatMap { it.lessons.asSequence() }.firstOrNull { it.id == lessonId }
    fun loadLessons(difficulty: Difficulty? = null): List<Lesson> =
        loadCatalog().worlds.flatMap(LearningWorld::lessons)
            .filter { difficulty == null || it.difficulty == difficulty }
            .sortedWith(compareBy<Lesson>({ it.worldId }, { it.moduleId }, { it.order }))
}

class AssetContentRepository(
    private val assets: AssetManager,
    private val rootPath: String = "content"
) : ContentRepository {
    @Volatile private var cachedCatalog: ContentCatalog? = null

    override fun loadCatalog(): ContentCatalog = cachedCatalog ?: synchronized(this) {
        cachedCatalog ?: ContentLoader(assets, rootPath).load().also { cachedCatalog = it }
    }

    override fun loadWorlds(): List<LearningWorld> = loadCatalog().worlds.sortedBy(LearningWorld::order)
}

internal class ContentLoader(
    private val assets: AssetManager,
    private val rootPath: String
) {
    private val issues = mutableListOf<ContentIssue>()

    fun load(): ContentCatalog {
        val root = try {
            readJson("$rootPath/manifest.json")
        } catch (error: Exception) {
            return ContentCatalog(
                schemaVersion = 1,
                contentVersion = "unavailable",
                worlds = emptyList(),
                issues = listOf(ContentIssue("$rootPath/manifest.json", "Inhaltsmanifest konnte nicht gelesen werden: ${error.message.orEmpty()}"))
            )
        }
        val schemaVersion = root.optInt("schemaVersion", 1)
        val version = root.optString("contentVersion", "unversioned")
        val worlds = mutableListOf<LearningWorld>()
        root.optJSONArray("worlds").forEachIndexed { index, worldEntry ->
            try {
                val entry = worldEntry as JSONObject
                val id = entry.requiredString("id")
                val manifestPath = safePath(entry.requiredString("manifest"))
                val worldManifest = readJson("$rootPath/$manifestPath")
                val modules = mutableListOf<LearningModule>()
                worldManifest.optJSONArray("modules").forEachIndexed { moduleIndex, moduleEntry ->
                    val moduleMeta = moduleEntry as? JSONObject ?: run {
                        issues += ContentIssue(manifestPath, "Modul an Position $moduleIndex ist kein JSON-Objekt.")
                        return@forEachIndexed
                    }
                    val relativeFile = runCatching { safePath(moduleMeta.requiredString("file")) }.getOrElse { error ->
                        issues += ContentIssue(manifestPath, "Moduldatei fehlt oder ist ungültig: ${error.message.orEmpty()}")
                        return@forEachIndexed
                    }
                    try {
                        modules += loadModule(id, moduleMeta, "$rootPath/$relativeFile")
                    } catch (error: Exception) {
                        issues += ContentIssue(relativeFile, "Modul wurde übersprungen: ${error.message.orEmpty()}")
                    }
                }
                worlds += LearningWorld(
                    id = id,
                    name = entry.requiredString("name"),
                    emoji = entry.optString("emoji", "✦"),
                    colorHex = entry.optString("color", "#7856D8"),
                    description = entry.requiredString("description"),
                    order = entry.optInt("order", index),
                    modules = modules.sortedBy(LearningModule::order)
                )
            } catch (error: Exception) {
                issues += ContentIssue("$rootPath/manifest.json", "Lernwelt an Position $index wurde übersprungen: ${error.message.orEmpty()}")
            }
        }
        val catalog = ContentCatalog(schemaVersion, version, worlds.sortedBy(LearningWorld::order), issues.toList())
        return catalog.copy(issues = catalog.issues + ContentValidator.validate(catalog))
    }

    private fun loadModule(worldId: String, metadata: JSONObject, path: String): LearningModule {
        val json = readJson(path)
        val id = metadata.requiredString("id")
        require(json.requiredString("id") == id) { "Modul-ID stimmt nicht mit dem Manifest überein." }
        val moduleWorld = json.optString("worldId", worldId)
        require(moduleWorld == worldId) { "Lernwelt-ID stimmt nicht mit der Manifest-Zuordnung überein." }
        val lessons = mutableListOf<Lesson>()
        json.optJSONArray("lessons").forEachIndexed { lessonIndex, item ->
            val lessonJson = item as? JSONObject ?: run {
                issues += ContentIssue(path, "Lektion an Position $lessonIndex ist kein JSON-Objekt.")
                return@forEachIndexed
            }
            try {
                lessons += parseLesson(lessonJson, worldId, id, lessonIndex)
            } catch (error: Exception) {
                issues += ContentIssue(path, "Lektion an Position $lessonIndex wurde übersprungen: ${error.message.orEmpty()}")
            }
        }
        val expectedIds = metadata.optJSONArray("lessonIds").toStringList().toSet()
        if (expectedIds.isNotEmpty()) {
            val actualIds = lessons.map(Lesson::id).toSet()
            (expectedIds - actualIds).forEach { missing ->
                issues += ContentIssue(path, "Im Modulmanifest referenzierte Lektion '$missing' fehlt.")
            }
        }
        val orderedLessons = lessons.sortedBy(Lesson::order)
        require(orderedLessons.isNotEmpty()) { "Modul enthält keine gültigen Lektionen." }
        return LearningModule(
            id = id,
            worldId = worldId,
            title = metadata.requiredString("title"),
            description = metadata.requiredString("description"),
            order = metadata.optInt("order", 0),
            difficulty = metadata.optString("difficulty", "BEGINNER").toDifficulty(),
            lessons = orderedLessons
        )
    }

    private fun parseLesson(json: JSONObject, worldId: String, moduleId: String, fallbackOrder: Int): Lesson {
        val sections = json.optJSONArray("sections").mapIndexedNotNull { index, item ->
            val section = item as? JSONObject ?: return@mapIndexedNotNull null
            val type = runCatching { SectionType.valueOf(section.requiredString("type")) }.getOrElse {
                issues += ContentIssue(json.optString("id"), "Abschnitt $index hat einen unbekannten Typ.")
                return@mapIndexedNotNull null
            }
            LessonSection(type, section.optString("heading"), section.requiredString("content"))
        }
        val objectives = json.optJSONArray("learningObjectives").mapIndexedNotNull { index, item ->
            when (item) {
                is JSONObject -> {
                    val text = runCatching { item.requiredString("text") }.getOrNull()
                    if (text.isNullOrBlank()) {
                        issues += ContentIssue(json.optString("id"), "Lernziel an Position $index besitzt keinen Text.")
                        null
                    } else {
                        LearningObjective(item.optString("id", json.optString("id") + "_objective_" + (index + 1)), text)
                    }
                }
                is String -> item.takeIf(String::isNotBlank)?.let {
                    LearningObjective(json.optString("id") + "_objective_" + (index + 1), it)
                }
                else -> {
                    issues += ContentIssue(json.optString("id"), "Lernziel an Position $index ist ungültig.")
                    null
                }
            }
        }
        val questions = json.optJSONArray("questions").mapIndexedNotNull { index, item ->
            val question = item as? JSONObject ?: return@mapIndexedNotNull null
            val answers = question.optJSONArray("answers").mapIndexedNotNull { answerIndex, answerItem ->
                val answer = answerItem as? JSONObject ?: return@mapIndexedNotNull null
                QuizAnswer(
                    id = answer.optString("id", "a${answerIndex + 1}"),
                    text = answer.requiredString("text"),
                    isCorrect = answer.optBoolean("isCorrect", false),
                    feedback = answer.optString("feedback")
                )
            }
            QuizQuestion(
                id = question.optString("id", "${json.optString("id")}_q${index + 1}"),
                prompt = question.requiredString("prompt"),
                answers = answers.shuffled(),
                explanation = question.requiredString("explanation"),
                difficulty = question.optString("difficulty", json.optString("difficulty", "BEGINNER")).toDifficulty()
            )
        }
        require(objectives.isNotEmpty()) { "Lektion benötigt mindestens ein Lernziel." }
        require(sections.isNotEmpty()) { "Lektion benötigt mindestens einen Abschnitt." }
        require(questions.isNotEmpty()) { "Lektion benötigt mindestens eine Quizfrage." }
        questions.forEach { question ->
            require(question.answers.size >= 4) { "Quizfrage '${question.id}' benötigt mindestens vier Antworten." }
            require(question.answers.count(QuizAnswer::isCorrect) == 1) { "Quizfrage '${question.id}' muss genau eine richtige Antwort haben." }
        }
        val sources = json.optJSONArray("sources").mapNotNull { item ->
            val source = item as? JSONObject ?: return@mapNotNull null
            LessonSource(
                title = source.requiredString("title"),
                institution = source.requiredString("institution"),
                url = source.requiredString("url"),
                chapter = source.optString("chapter")
            )
        }
        val prerequisites = json.optJSONArray("prerequisites").toStringList()
        val visualization = json.optString("visualization")
            .takeIf(String::isNotBlank)
            ?.let { value ->
                runCatching { LessonVisualization.valueOf(value.uppercase()) }
                    .getOrElse {
                        issues += ContentIssue(
                            json.optString("id"),
                            "Unbekannter Visualisierungstyp '$value'; die Lektion wird ohne Visualisierung geladen."
                        )
                        null
                    }
            }
        return Lesson(
            id = json.requiredString("id"),
            worldId = json.optString("worldId", worldId),
            moduleId = json.optString("moduleId", moduleId),
            title = json.requiredString("title"),
            subtitle = json.optString("subtitle"),
            symbol = json.optString("symbol", "✦"),
            difficulty = json.optString("difficulty", "BEGINNER").toDifficulty(),
            estimatedMinutes = json.optInt("estimatedMinutes", 8),
            order = json.optInt("order", fallbackOrder),
            learningObjectives = objectives,
            introduction = json.requiredString("introduction"),
            sections = sections,
            summary = json.optJSONArray("summary").toStringList(),
            questions = questions,
            xpPerCorrect = json.optInt("xpPerCorrect", 5),
            completionBonus = json.optInt("completionBonus", 20),
            sources = sources,
            prerequisiteLessonIds = prerequisites,
            prerequisiteReason = json.optString("prerequisiteReason"),
            visualization = visualization
        )
    }

    private fun readJson(path: String): JSONObject =
        assets.open(path).bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }

    private fun safePath(path: String): String {
        require(!path.startsWith("/") && !path.contains("..") && !path.contains('\\')) {
            "Content-Pfad muss relativ innerhalb des Asset-Verzeichnisses bleiben."
        }
        return path
    }
}

private fun JSONObject.requiredString(key: String): String {
    val value = optString(key).trim()
    require(value.isNotEmpty() && value != "null") { "Pflichtfeld '$key' fehlt." }
    return value
}

private fun String.toDifficulty(): Difficulty =
    runCatching { Difficulty.valueOf(this.uppercase()) }.getOrDefault(Difficulty.BEGINNER)

private fun JSONArray?.forEachIndexed(action: (Int, Any?) -> Unit) {
    if (this == null) return
    for (index in 0 until length()) action(index, opt(index))
}

private fun <T : Any> JSONArray?.mapIndexedNotNull(transform: (Int, Any?) -> T?): List<T> {
    if (this == null) return emptyList()
    val result = mutableListOf<T>()
    for (index in 0 until length()) transform(index, opt(index))?.let(result::add)
    return result
}

private fun <T : Any> JSONArray?.mapNotNull(transform: (Any?) -> T?): List<T> {
    if (this == null) return emptyList()
    val result = mutableListOf<T>()
    for (index in 0 until length()) transform(opt(index))?.let(result::add)
    return result
}

private fun JSONArray?.toStringList(): List<String> = mapNotNull { it?.toString() }
