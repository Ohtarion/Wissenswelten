package de.wissenswelten.app.domain.content

enum class Difficulty {
    BEGINNER, INTERMEDIATE, ADVANCED
}

enum class SectionType {
    CONCEPT, DEFINITION, FORMULA, EXAMPLE, EXPLANATION, KEY_POINT, WARNING, APPLICATION
}

enum class LessonVisualization {
    VECTOR_ADDITION,
    LINEAR_TRANSFORMATION,
    DETERMINANT,
    EIGENVECTOR
}

data class LearningObjective(
    val id: String,
    val text: String
)

data class LessonSection(
    val type: SectionType,
    val heading: String,
    val content: String
)

data class QuizAnswer(
    val id: String,
    val text: String,
    val isCorrect: Boolean,
    val feedback: String = ""
)

data class QuizQuestion(
    val id: String,
    val prompt: String,
    val answers: List<QuizAnswer>,
    val explanation: String,
    val difficulty: Difficulty = Difficulty.BEGINNER
) {
    val choices: List<String> get() = answers.map(QuizAnswer::text)
    val correctIndex: Int get() = answers.indexOfFirst(QuizAnswer::isCorrect)
}

data class LessonSource(
    val title: String,
    val institution: String,
    val url: String,
    val chapter: String = ""
)

data class Lesson(
    val id: String,
    val worldId: String,
    val moduleId: String,
    val title: String,
    val subtitle: String,
    val symbol: String,
    val difficulty: Difficulty,
    val estimatedMinutes: Int,
    val order: Int,
    val learningObjectives: List<LearningObjective>,
    val introduction: String,
    val sections: List<LessonSection>,
    val summary: List<String>,
    val questions: List<QuizQuestion>,
    val xpPerCorrect: Int,
    val completionBonus: Int,
    val sources: List<LessonSource>,
    val prerequisiteLessonIds: List<String> = emptyList(),
    val prerequisiteReason: String = "",
    val visualization: LessonVisualization? = null
) {
    // Compatibility accessors keep the existing Compose lesson screen focused on rendering.
    val objective: String get() = learningObjectives.joinToString("\n") { "• ${it.text}" }
    val explanation: String get() = sections.firstOrNull {
        it.type == SectionType.CONCEPT || it.type == SectionType.DEFINITION || it.type == SectionType.EXPLANATION
    }?.content.orEmpty()
    val example: String get() = sections.firstOrNull { it.type == SectionType.EXAMPLE }?.let {
        "${it.heading}\n${it.content}"
    }.orEmpty()
}

data class LearningModule(
    val id: String,
    val worldId: String,
    val title: String,
    val description: String,
    val order: Int,
    val difficulty: Difficulty,
    val lessons: List<Lesson>
)

data class LearningWorld(
    val id: String,
    val name: String,
    val emoji: String,
    val colorHex: String,
    val description: String,
    val order: Int,
    val modules: List<LearningModule>
) {
    val lessons: List<Lesson> get() = modules.sortedBy(LearningModule::order).flatMap(LearningModule::lessons)
}

data class ContentIssue(
    val source: String,
    val message: String
)

data class ContentCatalog(
    val schemaVersion: Int,
    val contentVersion: String,
    val worlds: List<LearningWorld>,
    val issues: List<ContentIssue> = emptyList()
)

data class LearningProgress(
    val xp: Long = 0L,
    val completedLessonIds: Set<String> = emptySet(),
    val bestQuizScores: Map<String, Int> = emptyMap(),
    val bonusAwardedLessonIds: Set<String> = emptySet()
)
