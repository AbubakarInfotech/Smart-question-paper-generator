package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TopicWeight(
    @param:Json(name = "topicName") val topicName: String,
    @param:Json(name = "weightPercent") val weightPercent: Int = 100,
    @param:Json(name = "selected") val selected: Boolean = true
)

@JsonClass(generateAdapter = true)
data class BloomsTaxonomyBalance(
    @param:Json(name = "rememberPercent") val rememberPercent: Int = 30,
    @param:Json(name = "understandPercent") val understandPercent: Int = 30,
    @param:Json(name = "applyPercent") val applyPercent: Int = 25,
    @param:Json(name = "analyzePercent") val analyzePercent: Int = 15
)

enum class PaperFormatTemplate(val displayName: String, val description: String) {
    STANDARD("Standard Exam", "Uniform comprehensive assessment suitable for general tests."),
    QUIZ("Quick Quiz", "Short, rapid evaluation focused primarily on MCQs and Blanks."),
    MIDTERM("Mid-Term Exam", "Balanced split between objective recall and conceptual questions."),
    FINAL_EXAM("Final Comprehensive Exam", "Rigorous, balanced assessment covering all cognitive domains."),
    PAKISTANI_BOARD("Pakistani Board Format", "Objective Part (MCQs) + Subjective Part with 'Attempt any N out of M' choices.")
}

@JsonClass(generateAdapter = true)
data class CustomPaperTemplate(
    @param:Json(name = "templateId") val templateId: String = java.util.UUID.randomUUID().toString(),
    @param:Json(name = "templateName") val templateName: String,
    @param:Json(name = "formatType") val formatType: PaperFormatTemplate = PaperFormatTemplate.STANDARD,
    @param:Json(name = "institutionName") val institutionName: String = "",
    @param:Json(name = "timeAllowed") val timeAllowed: String = "1 Hour 30 Mins",
    @param:Json(name = "bloomsBalance") val bloomsBalance: BloomsTaxonomyBalance = BloomsTaxonomyBalance(),
    @param:Json(name = "notes") val notes: String = ""
)
