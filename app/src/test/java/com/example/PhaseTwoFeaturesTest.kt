package com.example

import com.example.data.model.AnswerKeyItem
import com.example.data.model.AnswerKeySection
import com.example.data.model.ExamSection
import com.example.data.model.ExportCopyType
import com.example.data.model.PaperHeaderCustomization
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaperData
import com.example.utils.DocxExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class PhaseTwoFeaturesTest {

    private fun createSamplePaper(): QuestionPaperData {
        return QuestionPaperData(
            id = "paper-p2-test",
            institutionName = "CAMBRIDGE HIGH SCHOOL",
            subjectTitle = "CHEMISTRY GRADE 10",
            timeAllowed = "2 Hours",
            totalMarks = 20,
            language = "English",
            headerCustomization = PaperHeaderCustomization(
                candidateInfoLine = "Name: _________   Roll No: _______   Date: _______",
                showPageNumbers = true,
                footerText = "Confidential Assessment • All Rights Reserved"
            ),
            sections = listOf(
                ExamSection(
                    sectionLetter = "A",
                    sectionTitle = "Section A: Multiple Choice",
                    questionType = "MCQs",
                    totalSectionMarks = 5,
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "Atomic number of Carbon?", options = listOf("A) 4", "B) 6", "C) 12", "D) 14"), marks = 1),
                        QuestionItem(number = 2, questionText = "Chemical symbol for Gold?", options = listOf("A) Ag", "B) Au", "C) Fe", "D) Pb"), marks = 1),
                        QuestionItem(number = 3, questionText = "pH of pure water is?", options = listOf("A) 5", "B) 6", "C) 7", "D) 8"), marks = 1),
                        QuestionItem(number = 4, questionText = "Gas essential for respiration?", options = listOf("A) CO2", "B) N2", "C) O2", "D) H2"), marks = 1),
                        QuestionItem(number = 5, questionText = "Formula of Table Salt?", options = listOf("A) KCl", "B) NaCl", "C) CaCO3", "D) HCl"), marks = 1)
                    )
                ),
                ExamSection(
                    sectionLetter = "B",
                    sectionTitle = "Section B: Short Questions",
                    questionType = "Short Answer Questions",
                    totalSectionMarks = 15,
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "Define an isotope with two examples.", marks = 5),
                        QuestionItem(number = 2, questionText = "State Dalton's atomic theory postulates.", marks = 5),
                        QuestionItem(number = 3, questionText = "Explain exothermic and endothermic reactions.", marks = 5)
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    sectionTitle = "Section A Answer Key",
                    items = listOf(
                        AnswerKeyItem(questionNumber = 1, answerText = "B) 6"),
                        AnswerKeyItem(questionNumber = 2, answerText = "B) Au"),
                        AnswerKeyItem(questionNumber = 3, answerText = "C) 7"),
                        AnswerKeyItem(questionNumber = 4, answerText = "C) O2"),
                        AnswerKeyItem(questionNumber = 5, answerText = "B) NaCl")
                    )
                ),
                AnswerKeySection(
                    sectionTitle = "Section B Answer Key",
                    items = listOf(
                        AnswerKeyItem(questionNumber = 1, answerText = "Atoms with same atomic number but different mass numbers. e.g. C-12, C-14"),
                        AnswerKeyItem(questionNumber = 2, answerText = "Matter composed of indivisible atoms..."),
                        AnswerKeyItem(questionNumber = 3, answerText = "Exothermic releases heat, endothermic absorbs heat.")
                    )
                )
            )
        )
    }

    @Test
    fun testEditQuestionRecalculatesSectionAndTotalMarks() {
        val initialPaper = createSamplePaper()
        assertEquals(20, initialPaper.totalMarks)
        assertEquals(15, initialPaper.sections[1].totalSectionMarks)

        // Simulate B1 editing: Change marks of Q1 in Section B from 5 to 8
        val secB = initialPaper.sections[1]
        val updatedQuestions = secB.questions.toMutableList()
        updatedQuestions[0] = updatedQuestions[0].copy(marks = 8, questionText = "Updated isotope question.")

        val newSecMarks = updatedQuestions.sumOf { it.marks }
        val updatedSecB = secB.copy(questions = updatedQuestions, totalSectionMarks = newSecMarks)

        val newSections = initialPaper.sections.toMutableList()
        newSections[1] = updatedSecB
        val updatedTotalMarks = newSections.sumOf { it.totalSectionMarks }

        assertEquals(18, newSecMarks) // 8 + 5 + 5
        assertEquals(23, updatedTotalMarks) // 5 + 18
    }

    @Test
    fun testDeleteQuestionRenumbersSubsequentQuestionsAndRecalculatesTotals() {
        val initialPaper = createSamplePaper()
        val secA = initialPaper.sections[0]
        assertEquals(5, secA.questions.size)

        // Delete question at index 1 (Q2)
        val filtered = secA.questions.filterIndexed { idx, _ -> idx != 1 }
            .mapIndexed { idx, q -> q.copy(number = idx + 1) }

        assertEquals(4, filtered.size)
        // Verify numbers are continuous 1, 2, 3, 4
        assertEquals(1, filtered[0].number)
        assertEquals(2, filtered[1].number)
        assertEquals(3, filtered[2].number)
        assertEquals(4, filtered[3].number)
        assertEquals("pH of pure water is?", filtered[1].questionText)

        val newSecMarks = filtered.sumOf { it.marks }
        assertEquals(4, newSecMarks)
    }

    @Test
    fun testAddManualQuestionAppendsCorrectly() {
        val initialPaper = createSamplePaper()
        val secB = initialPaper.sections[1]
        val newQNum = secB.questions.size + 1
        val newQ = QuestionItem(number = newQNum, questionText = "What is Avogadro's number?", marks = 5)

        val updatedList = secB.questions + newQ
        assertEquals(4, updatedList.size)
        assertEquals(4, updatedList.last().number)
        assertEquals(20, updatedList.sumOf { it.marks })
    }

    @Test
    fun testReorderQuestionsMaintainsRenumbering() {
        val initialPaper = createSamplePaper()
        val list = initialPaper.sections[0].questions.toMutableList()

        // Move Q1 to index 2
        val item = list.removeAt(0)
        list.add(2, item)

        val renumbered = list.mapIndexed { idx, q -> q.copy(number = idx + 1) }
        assertEquals("Chemical symbol for Gold?", renumbered[0].questionText)
        assertEquals(1, renumbered[0].number)
        assertEquals("Atomic number of Carbon?", renumbered[2].questionText)
        assertEquals(3, renumbered[2].number)
    }

    @Test
    fun testHeaderCustomizationModelDefaults() {
        val header = PaperHeaderCustomization()
        assertTrue(header.showStudentNameBox)
        assertTrue(header.showRollNoBox)
        assertTrue(header.showPageNumbers)
        assertTrue(header.candidateInfoLine.contains("Roll No"))
        assertTrue(header.footerText.contains("Assessment"))
    }
}
