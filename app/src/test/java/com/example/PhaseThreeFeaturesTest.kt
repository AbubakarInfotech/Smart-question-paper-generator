package com.example

import com.example.data.model.AnswerKeyItem
import com.example.data.model.AnswerKeySection
import com.example.data.model.ExamSection
import com.example.data.model.PaperFormatTemplate
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaperData
import com.example.utils.MultipleSetsGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class PhaseThreeFeaturesTest {

    private fun createBasePaperForShuffling(): QuestionPaperData {
        return QuestionPaperData(
            id = "base-shuffle-test",
            institutionName = "PUNJAB EXAMINATION COMMISSION",
            subjectTitle = "PHYSICS GRADE 9",
            timeAllowed = "1 Hour",
            totalMarks = 3,
            sections = listOf(
                ExamSection(
                    sectionLetter = "A",
                    sectionTitle = "Section A: MCQs",
                    questionType = "MCQs",
                    totalSectionMarks = 3,
                    questions = listOf(
                        QuestionItem(
                            number = 1,
                            questionText = "Unit of Force is?",
                            options = listOf("A) Newton", "B) Joule", "C) Watt", "D) Pascal"),
                            marks = 1
                        ),
                        QuestionItem(
                            number = 2,
                            questionText = "Value of g on earth surface is approximately?",
                            options = listOf("A) 9.8 m/s²", "B) 8.9 m/s²", "C) 10.5 m/s²", "D) 7.2 m/s²"),
                            marks = 1
                        ),
                        QuestionItem(
                            number = 3,
                            questionText = "Rate of change of displacement is known as?",
                            options = listOf("A) Speed", "B) Velocity", "C) Acceleration", "D) Momentum"),
                            marks = 1
                        )
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    sectionTitle = "Section A Key",
                    items = listOf(
                        AnswerKeyItem(questionNumber = 1, answerText = "A) Newton", explanation = "Named after Isaac Newton"),
                        AnswerKeyItem(questionNumber = 2, answerText = "A) 9.8 m/s²", explanation = "Standard gravitational acceleration"),
                        AnswerKeyItem(questionNumber = 3, answerText = "B) Velocity", explanation = "Vector rate of displacement change")
                    )
                )
            )
        )
    }

    @Test
    fun testMultipleSetsGeneratorPreservesQuestionCountAndRemapsAnswers() {
        val basePaper = createBasePaperForShuffling()

        // Generate Set B
        val setB = MultipleSetsGenerator.generateSetVariant(basePaper, "Set B", seed = 42L)

        // Verify counts remain identical
        assertEquals(basePaper.sections.size, setB.sections.size)
        val secBase = basePaper.sections[0]
        val secB = setB.sections[0]
        assertEquals(secBase.questions.size, secB.questions.size)
        assertEquals(3, secB.questions.size)

        // Verify Set B title reflects the set
        assertTrue(setB.subjectTitle.contains("Set B"))

        // Verify every question in Set B has 4 options and answers match correctly
        val akB = setB.answerKey[0].items
        assertEquals(3, akB.size)

        secB.questions.forEach { q ->
            assertNotNull(q.options)
            assertEquals(4, q.options!!.size)

            val akItem = akB.firstOrNull { it.questionNumber == q.number }
            assertNotNull(akItem)

            // The correct answer option prefix (A, B, C, or D) must point to the correct text
            val correctOptPrefix = akItem!!.answerText.take(2) // e.g. "A)" or "C)"
            val matchedOption = q.options!!.firstOrNull { it.startsWith(correctOptPrefix) }
            assertNotNull(matchedOption)

            // Content check: Verify answer matches original physics fact
            when (q.questionText) {
                "Unit of Force is?" -> assertTrue(matchedOption!!.contains("Newton"))
                "Value of g on earth surface is approximately?" -> assertTrue(matchedOption!!.contains("9.8 m/s²"))
                "Rate of change of displacement is known as?" -> assertTrue(matchedOption!!.contains("Velocity"))
            }
        }
    }

    @Test
    fun testMcqOptionShuffleHelper() {
        val originalOptions = listOf("A) Paris", "B) Rome", "C) Berlin", "D) Madrid")
        val originalAnswer = "A) Paris"
        val random = Random(12345L)

        val (shuffledOptions, newAnswer) = MultipleSetsGenerator.shuffleMcqOptions(
            oldOptions = originalOptions,
            originalAnswer = originalAnswer,
            random = random
        )

        assertEquals(4, shuffledOptions.size)
        assertTrue(newAnswer.contains("Paris"))
        // Check that the new answer letter matches the option that contains "Paris"
        val optionWithParis = shuffledOptions.first { it.contains("Paris") }
        assertEquals(optionWithParis, newAnswer)
    }

    @Test
    fun testPakistaniBoardTemplateFormatEnum() {
        val template = PaperFormatTemplate.PAKISTANI_BOARD
        assertEquals("Pakistani Board Format", template.displayName)
        assertTrue(template.description.contains("Objective Part"))
    }
}
