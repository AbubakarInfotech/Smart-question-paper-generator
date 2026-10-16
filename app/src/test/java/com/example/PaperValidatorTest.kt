package com.example

import com.example.data.model.AnswerKeyItem
import com.example.data.model.AnswerKeySection
import com.example.data.model.ExamSection
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaperData
import com.example.data.model.QuestionType
import com.example.data.model.TypeConfig
import com.example.utils.PaperValidationException
import com.example.utils.PaperValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperValidatorTest {

    @Test
    fun testMarksRecalculationAndHeaderOverride() {
        val aiPaper = QuestionPaperData(
            id = "test-uuid-1",
            institutionName = "AI INVENTED BOARD",
            subjectTitle = "AI INVENTED SUBJECT",
            timeAllowed = "99 Hours",
            totalMarks = 999, // Intentional bogus AI marks
            sections = listOf(
                ExamSection(
                    sectionLetter = "A",
                    sectionTitle = "Multiple Choice",
                    questionType = "MCQs",
                    totalSectionMarks = 50, // Bogus
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "What is 2+2?", options = listOf("A) 1", "B) 2", "C) 3", "D) 4"), marks = 10),
                        QuestionItem(number = 2, questionText = "What is capital of France?", options = listOf("A) Paris", "B) Rome", "C) Madrid", "D) Berlin"), marks = 10)
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    sectionTitle = "Section A Key",
                    items = listOf(
                        AnswerKeyItem(questionNumber = 1, answerText = "D) 4"),
                        AnswerKeyItem(questionNumber = 2, answerText = "A) Paris")
                    )
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.MCQS to TypeConfig(selected = true, count = 2, marksPerQuestion = 2)
        )

        val sanitized = PaperValidator.validateAndSanitize(
            aiPaper = aiPaper,
            requestedConfigs = userConfigs,
            userInstitution = "OXFORD GRAMMAR SCHOOL",
            userSubject = "MATHEMATICS & GEOGRAPHY",
            userTimeAllowed = "45 Mins",
            existingId = "test-uuid-1"
        )

        // Verify headers overridden from user input
        assertEquals("OXFORD GRAMMAR SCHOOL", sanitized.institutionName)
        assertEquals("MATHEMATICS & GEOGRAPHY", sanitized.subjectTitle)
        assertEquals("45 Mins", sanitized.timeAllowed)

        // Verify total section marks and total paper marks recalculated: 2 questions * 2 marks = 4 marks
        assertEquals(4, sanitized.totalMarks)
        assertEquals(4, sanitized.sections.first().totalSectionMarks)
        assertEquals(2, sanitized.sections.first().questions[0].marks)
        assertEquals(2, sanitized.sections.first().questions[1].marks)
    }

    @Test
    fun testMcqOptionsValidationFailsWhenNotFourOptions() {
        val aiPaper = QuestionPaperData(
            sections = listOf(
                ExamSection(
                    sectionTitle = "Section A: MCQs",
                    questionType = "MCQs",
                    questions = listOf(
                        // Only 3 options instead of 4
                        QuestionItem(number = 1, questionText = "Choose one", options = listOf("A) 1", "B) 2", "C) 3"), marks = 1)
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    items = listOf(AnswerKeyItem(questionNumber = 1, answerText = "A) 1"))
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.MCQS to TypeConfig(selected = true, count = 1, marksPerQuestion = 1)
        )

        val exception = assertThrows(PaperValidationException::class.java) {
            PaperValidator.validateAndSanitize(
                aiPaper = aiPaper,
                requestedConfigs = userConfigs,
                userInstitution = "Test School",
                userSubject = "Physics",
                userTimeAllowed = "1 Hour"
            )
        }

        assertTrue(exception.message?.contains("must have exactly 4 options") == true)
    }

    @Test
    fun testMatchColumnsValidationFailsWhenColumnsMismatch() {
        val aiPaper = QuestionPaperData(
            sections = listOf(
                ExamSection(
                    sectionTitle = "Section A: Match Columns",
                    questionType = "Match the Columns",
                    questions = listOf(
                        QuestionItem(
                            number = 1,
                            questionText = "Match pairs",
                            columnA = listOf("Term 1", "Term 2", "Term 3"),
                            columnB = listOf("Def A", "Def B"), // Size 2 vs 3!
                            marks = 2
                        )
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    items = listOf(AnswerKeyItem(questionNumber = 1, answerText = "1-B, 2-A"))
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.MATCH_COLUMNS to TypeConfig(selected = true, count = 1, marksPerQuestion = 2)
        )

        val exception = assertThrows(PaperValidationException::class.java) {
            PaperValidator.validateAndSanitize(
                aiPaper = aiPaper,
                requestedConfigs = userConfigs,
                userInstitution = "Test School",
                userSubject = "Bio",
                userTimeAllowed = "1 Hour"
            )
        }

        assertTrue(exception.message?.contains("mismatched column sizes") == true)
    }

    @Test
    fun testAnswerKeyMappingPreserved() {
        val aiPaper = QuestionPaperData(
            sections = listOf(
                ExamSection(
                    sectionTitle = "Section A: True / False",
                    questionType = "True / False",
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "The sun rises in the east.", marks = 1)
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    items = listOf(
                        AnswerKeyItem(questionNumber = 1, answerText = "True", explanation = "Earth rotates eastward.")
                    )
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.TRUE_FALSE to TypeConfig(selected = true, count = 1, marksPerQuestion = 1)
        )

        val sanitized = PaperValidator.validateAndSanitize(
            aiPaper = aiPaper,
            requestedConfigs = userConfigs,
            userInstitution = "Board",
            userSubject = "Astronomy",
            userTimeAllowed = "30 Mins"
        )

        val akItem = sanitized.answerKey.first().items.first()
        assertEquals(1, akItem.questionNumber)
        assertEquals("True", akItem.answerText)
        assertEquals("Earth rotates eastward.", akItem.explanation)
    }

    @Test
    fun testExactQuestionCountsTrimsExtraQuestions() {
        val aiPaper = QuestionPaperData(
            sections = listOf(
                ExamSection(
                    sectionTitle = "Section A: Short Questions",
                    questionType = "Short Answer Questions",
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "Define velocity.", marks = 2),
                        QuestionItem(number = 2, questionText = "Define acceleration.", marks = 2),
                        QuestionItem(number = 3, questionText = "Define momentum.", marks = 2) // Extra question
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    items = listOf(
                        AnswerKeyItem(questionNumber = 1, answerText = "Rate of displacement."),
                        AnswerKeyItem(questionNumber = 2, answerText = "Rate of change of velocity."),
                        AnswerKeyItem(questionNumber = 3, answerText = "Product of mass and velocity.")
                    )
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.SHORT_QUESTIONS to TypeConfig(selected = true, count = 2, marksPerQuestion = 2)
        )

        val sanitized = PaperValidator.validateAndSanitize(
            aiPaper = aiPaper,
            requestedConfigs = userConfigs,
            userInstitution = "College",
            userSubject = "Physics",
            userTimeAllowed = "1 Hour"
        )

        // Exact count of 2 must be enforced
        assertEquals(2, sanitized.sections[0].questions.size)
        assertEquals(4, sanitized.totalMarks)
        assertEquals(2, sanitized.answerKey[0].items.size)
    }

    @Test
    fun testFewerQuestionsThanRequestedFailsValidation() {
        val aiPaper = QuestionPaperData(
            sections = listOf(
                ExamSection(
                    sectionTitle = "Section A: MCQs",
                    questionType = "MCQs",
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "What is force?", options = listOf("A) N", "B) J", "C) W", "D) Pa"), marks = 1)
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    items = listOf(AnswerKeyItem(questionNumber = 1, answerText = "A) N"))
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.MCQS to TypeConfig(selected = true, count = 3, marksPerQuestion = 1) // Requested 3, got 1
        )

        val ex = assertThrows(PaperValidationException::class.java) {
            PaperValidator.validateAndSanitize(
                aiPaper = aiPaper,
                requestedConfigs = userConfigs,
                userInstitution = "School",
                userSubject = "Physics",
                userTimeAllowed = "1 Hour"
            )
        }
        assertTrue(ex.message?.contains("expected 3 questions, but AI provided only 1") == true)
    }

    @Test
    fun testDuplicateQuestionConceptFailsValidation() {
        val aiPaper = QuestionPaperData(
            sections = listOf(
                ExamSection(
                    sectionTitle = "Section A: MCQs",
                    questionType = "MCQs",
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "What is the unit of power?", options = listOf("A) Watt", "B) Joule", "C) Volt", "D) Ohm"), marks = 1),
                        QuestionItem(number = 2, questionText = "What is the unit of power?", options = listOf("A) Watt", "B) Joule", "C) Volt", "D) Ohm"), marks = 1)
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    items = listOf(
                        AnswerKeyItem(questionNumber = 1, answerText = "A) Watt"),
                        AnswerKeyItem(questionNumber = 2, answerText = "A) Watt")
                    )
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.MCQS to TypeConfig(selected = true, count = 2, marksPerQuestion = 1)
        )

        val ex = assertThrows(PaperValidationException::class.java) {
            PaperValidator.validateAndSanitize(
                aiPaper = aiPaper,
                requestedConfigs = userConfigs,
                userInstitution = "School",
                userSubject = "Physics",
                userTimeAllowed = "1 Hour"
            )
        }
        assertTrue(ex.message?.contains("Duplicate question detected") == true)
    }

    @Test
    fun testShuffleMcqPositionsKeepsAnswerKeyInSync() {
        val aiPaper = QuestionPaperData(
            sections = listOf(
                ExamSection(
                    sectionTitle = "Section A: MCQs",
                    questionType = "MCQs",
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "Capital of Italy is?", options = listOf("A) Rome", "B) Milan", "C) Venice", "D) Naples"), marks = 1)
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    items = listOf(
                        AnswerKeyItem(questionNumber = 1, answerText = "A) Rome", explanation = "Rome is the capital.")
                    )
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.MCQS to TypeConfig(selected = true, count = 1, marksPerQuestion = 1)
        )

        val sanitized = PaperValidator.validateAndSanitize(
            aiPaper = aiPaper,
            requestedConfigs = userConfigs,
            userInstitution = "School",
            userSubject = "Geography",
            userTimeAllowed = "15 Mins",
            shuffleMcqPositions = true
        )

        val q = sanitized.sections[0].questions[0]
        val ak = sanitized.answerKey[0].items[0]

        // 4 options exist
        assertEquals(4, q.options!!.size)
        // The correct answer option prefix (A, B, C, or D) must point to the option with "Rome"
        val correctPrefix = ak.answerText.take(2)
        val matchingOpt = q.options!!.first { it.startsWith(correctPrefix) }
        assertTrue(matchingOpt.contains("Rome"))
        assertTrue(ak.answerText.contains("Rome"))
    }

    @Test
    fun testMcqAnswerMustMatchOneOfOptions() {
        val aiPaper = QuestionPaperData(
            sections = listOf(
                ExamSection(
                    sectionTitle = "Section A: MCQs",
                    questionType = "MCQs",
                    questions = listOf(
                        QuestionItem(number = 1, questionText = "Speed of light is?", options = listOf("A) 3x10^8 m/s", "B) 3x10^6 m/s", "C) 3x10^4 m/s", "D) 3x10^2 m/s"), marks = 1)
                    )
                )
            ),
            answerKey = listOf(
                AnswerKeySection(
                    // Bogus ungrounded answer not present in options
                    items = listOf(AnswerKeyItem(questionNumber = 1, answerText = "Infinite speed"))
                )
            )
        )

        val userConfigs = mapOf(
            QuestionType.MCQS to TypeConfig(selected = true, count = 1, marksPerQuestion = 1)
        )

        val ex = assertThrows(PaperValidationException::class.java) {
            PaperValidator.validateAndSanitize(
                aiPaper = aiPaper,
                requestedConfigs = userConfigs,
                userInstitution = "School",
                userSubject = "Physics",
                userTimeAllowed = "1 Hour"
            )
        }
        assertTrue(ex.message?.contains("does not match any of its 4 options") == true)
    }
}
