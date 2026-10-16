package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class QuestionType(val displayName: String, val defaultCount: Int, val defaultMarks: Int) {
    MCQS("Multiple Choice (MCQs)", 5, 1),
    FILL_BLANKS("Fill in the Blanks", 5, 1),
    TRUE_FALSE("True / False", 5, 1),
    SHORT_QUESTIONS("Short Answer Questions", 4, 3),
    LONG_QUESTIONS("Long / Essay Questions", 2, 5),
    MATCH_COLUMNS("Match the Columns", 5, 2)
}

enum class DifficultyLevel(val displayName: String, val promptInstruction: String) {
    EASY("Easy", "Focus on direct facts, recall, basic definitions, and straightforward concepts."),
    MEDIUM("Medium", "Include a balanced mix of recall, conceptual understanding, and light analytical questions."),
    HARD("Hard", "Incorporate deep conceptual questions, critical thinking, problem-solving, and analytical reasoning."),
    MIXED("Mixed", "Divide questions across difficulties: ~30% Easy, ~50% Medium, ~20% Hard.")
}

enum class ExamLanguage(val displayName: String, val code: String, val isRtl: Boolean = false) {
    ENGLISH("English", "en", false),
    URDU("Urdu (اردو)", "ur", true),
    SINDHI("Sindhi (سنڌي)", "sd", true),
    PASHTO("Pashto (پښتو)", "ps", true),
    HINDI("Hindi (हिन्दी)", "hi", false)
}

data class TypeConfig(
    val selected: Boolean = true,
    val count: Int = 5,
    val marksPerQuestion: Int = 1
)

@JsonClass(generateAdapter = true)
data class QuestionPaperData(
    @param:Json(name = "id") val id: String = java.util.UUID.randomUUID().toString(),
    @param:Json(name = "institutionName") val institutionName: String = "ACADEMIC ASSESSMENT BOARD",
    @param:Json(name = "subjectTitle") val subjectTitle: String = "GENERAL EVALUATION TEST",
    @param:Json(name = "timeAllowed") val timeAllowed: String = "1 Hour 30 Minutes",
    @param:Json(name = "totalMarks") val totalMarks: Int = 50,
    @param:Json(name = "language") val language: String = "English",
    @param:Json(name = "instructions") val instructions: List<String> = listOf(
        "Read all questions carefully before answering.",
        "Attempt all sections as instructed.",
        "Write neat and legible answers."
    ),
    @param:Json(name = "sections") val sections: List<ExamSection> = emptyList(),
    @param:Json(name = "answerKey") val answerKey: List<AnswerKeySection> = emptyList(),
    @param:Json(name = "headerCustomization") val headerCustomization: PaperHeaderCustomization = PaperHeaderCustomization(),
    @param:Json(name = "timestamp") val timestamp: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class ExamSection(
    @param:Json(name = "sectionLetter") val sectionLetter: String = "A",
    @param:Json(name = "sectionTitle") val sectionTitle: String = "Section A: MCQs",
    @param:Json(name = "questionType") val questionType: String = "MCQs",
    @param:Json(name = "totalSectionMarks") val totalSectionMarks: Int = 10,
    @param:Json(name = "instructions") val instructions: String = "Choose the correct option for each question.",
    @param:Json(name = "choiceInstruction") val choiceInstruction: String? = null,
    @param:Json(name = "wordBank") val wordBank: List<String>? = null,
    @param:Json(name = "questions") val questions: List<QuestionItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class QuestionItem(
    @param:Json(name = "number") val number: Int = 1,
    @param:Json(name = "questionText") val questionText: String = "",
    @param:Json(name = "options") val options: List<String>? = null,
    @param:Json(name = "columnA") val columnA: List<String>? = null,
    @param:Json(name = "columnB") val columnB: List<String>? = null,
    @param:Json(name = "bloomsLevel") val bloomsLevel: String? = null,
    @param:Json(name = "marks") val marks: Int = 1
)

@JsonClass(generateAdapter = true)
data class AnswerKeySection(
    @param:Json(name = "sectionTitle") val sectionTitle: String = "",
    @param:Json(name = "items") val items: List<AnswerKeyItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AnswerKeyItem(
    @param:Json(name = "questionNumber") val questionNumber: Int = 1,
    @param:Json(name = "answerText") val answerText: String = "",
    @param:Json(name = "explanation") val explanation: String? = null
)
