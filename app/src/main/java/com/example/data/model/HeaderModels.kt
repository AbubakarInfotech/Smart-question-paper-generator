package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class ExportCopyType(val displayName: String) {
    STUDENT("Student Copy (No Answers)"),
    TEACHER("Teacher Copy (With Key)"),
    ANSWER_KEY_ONLY("Answer Key Only")
}

@JsonClass(generateAdapter = true)
data class PaperHeaderCustomization(
    @param:Json(name = "schoolLogoUri") val schoolLogoUri: String? = null,
    @param:Json(name = "showStudentNameBox") val showStudentNameBox: Boolean = true,
    @param:Json(name = "showRollNoBox") val showRollNoBox: Boolean = true,
    @param:Json(name = "showClassBox") val showClassBox: Boolean = true,
    @param:Json(name = "showDateBox") val showDateBox: Boolean = true,
    @param:Json(name = "candidateInfoLine") val candidateInfoLine: String = "Name: _______________   Roll No: _______   Class/Sec: _______   Date: _______",
    @param:Json(name = "showPageNumbers") val showPageNumbers: Boolean = true,
    @param:Json(name = "footerText") val footerText: String = "Examination Assessment • All Rights Reserved"
)
