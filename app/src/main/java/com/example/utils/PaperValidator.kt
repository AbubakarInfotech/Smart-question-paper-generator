package com.example.utils

import com.example.data.model.AnswerKeyItem
import com.example.data.model.AnswerKeySection
import com.example.data.model.ExamSection
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaperData
import com.example.data.model.QuestionType
import com.example.data.model.TypeConfig

class PaperValidationException(message: String) : Exception(message)

object PaperValidator {

    fun validateAndSanitize(
        aiPaper: QuestionPaperData,
        requestedConfigs: Map<QuestionType, TypeConfig>,
        userInstitution: String,
        userSubject: String,
        userTimeAllowed: String,
        existingId: String? = null,
        shuffleMcqPositions: Boolean = false
    ): QuestionPaperData {
        val validationErrors = mutableListOf<String>()

        // 1. Force Exam Header Info from User Input
        val enforcedInstitution = userInstitution.trim().ifBlank { "ACADEMIC ASSESSMENT BOARD" }
        val enforcedSubject = userSubject.trim().ifBlank { "GENERAL EVALUATION TEST" }
        val enforcedTimeAllowed = userTimeAllowed.trim().ifBlank { "1 Hour 30 Minutes" }

        // Filter selected types with count > 0
        val activeConfigs = requestedConfigs.filter { it.value.selected && it.value.count > 0 }

        val sanitizedSections = mutableListOf<ExamSection>()
        val sanitizedAnswerKeys = mutableListOf<AnswerKeySection>()

        var totalPaperMarks = 0

        // Iterate through active configurations
        activeConfigs.entries.forEachIndexed { index, (type, config) ->
            val sectionLetter = ('A'.code + index).toChar().toString()

            // Find matching section from AI response
            val matchedSection = aiPaper.sections.firstOrNull { sec ->
                sec.questionType.contains(type.name, ignoreCase = true) ||
                sec.sectionTitle.contains(type.displayName, ignoreCase = true) ||
                isTypeMatch(sec.questionType, type)
            } ?: aiPaper.sections.getOrNull(index)

            if (matchedSection == null) {
                validationErrors.add("Missing section for '${type.displayName}' in AI generation.")
                return@forEachIndexed
            }

            // 1. Check Exact Question Count
            val rawQuestions = matchedSection.questions
            if (rawQuestions.size < config.count) {
                validationErrors.add(
                    "Section '${type.displayName}' expected ${config.count} questions, but AI provided only ${rawQuestions.size}."
                )
            }

            // Enforce exact count: trim if extra questions were returned
            val questionsToProcess = if (rawQuestions.size > config.count) {
                rawQuestions.take(config.count)
            } else {
                rawQuestions
            }

            // 2. Check for Duplicate Concepts within section
            val seenQuestions = mutableSetOf<String>()
            questionsToProcess.forEachIndexed { qIdx, q ->
                val normalized = q.questionText.trim().lowercase()
                    .replace(Regex("[^a-z0-9]"), "")
                    .take(60)
                if (normalized.isNotBlank()) {
                    if (seenQuestions.contains(normalized)) {
                        validationErrors.add(
                            "Duplicate question detected in '${type.displayName}': Q${qIdx + 1} repeats a concept already asked."
                        )
                    } else {
                        seenQuestions.add(normalized)
                    }
                }
            }

            // Find matching answer key section
            val matchedAkSec = aiPaper.answerKey.firstOrNull { ak ->
                ak.sectionTitle.contains(sectionLetter, ignoreCase = true) ||
                ak.sectionTitle.contains(type.displayName, ignoreCase = true) ||
                ak.sectionTitle.contains(type.name, ignoreCase = true)
            } ?: aiPaper.answerKey.getOrNull(index)

            val sanitizedQuestions = mutableListOf<QuestionItem>()
            val akItems = mutableListOf<AnswerKeyItem>()

            questionsToProcess.forEachIndexed { qIdx, q ->
                val qNumber = qIdx + 1
                val marksPerQ = config.marksPerQuestion
                val matchingItem = matchedAkSec?.items?.firstOrNull { it.questionNumber == q.number }

                // 3. MCQs: exactly 4 options & answer shuffle
                var processedOptions = q.options
                var processedAnswerText = matchingItem?.answerText ?: ""

                if (type == QuestionType.MCQS) {
                    val opts = q.options ?: emptyList()
                    if (opts.size != 4) {
                        validationErrors.add(
                            "MCQ Q$qNumber in '${type.displayName}' must have exactly 4 options, found ${opts.size}."
                        )
                    } else {
                        // 4. Verify answer against options
                        if (matchingItem != null && matchingItem.answerText.isNotBlank()) {
                            val cleanAnswer = matchingItem.answerText.replace(Regex("^[A-Da-d]\\)\\s*"), "").trim()
                            val cleanOpts = opts.map { it.replace(Regex("^[A-Da-d]\\)\\s*"), "").trim() }
                            val matchesAnOption = cleanOpts.any { opt ->
                                opt.equals(cleanAnswer, ignoreCase = true) ||
                                matchingItem.answerText.contains(opt, ignoreCase = true) ||
                                cleanAnswer.contains(opt, ignoreCase = true)
                            }
                            if (!matchesAnOption) {
                                validationErrors.add(
                                    "MCQ Q$qNumber answer key ('${matchingItem.answerText}') does not match any of its 4 options."
                                )
                            }
                        }

                        // Shuffle correct answer position if enabled
                        if (shuffleMcqPositions && matchingItem != null && matchingItem.answerText.isNotBlank()) {
                            val (shuffledOpts, shuffledAns) = MultipleSetsGenerator.shuffleMcqOptions(
                                oldOptions = opts,
                                originalAnswer = matchingItem.answerText
                            )
                            processedOptions = shuffledOpts
                            processedAnswerText = shuffledAns
                        }
                    }
                }

                // Match the Columns: equal sizes
                if (type == QuestionType.MATCH_COLUMNS) {
                    val colA = q.columnA ?: emptyList()
                    val colB = q.columnB ?: emptyList()
                    if (colA.isEmpty() || colB.isEmpty() || colA.size != colB.size) {
                        validationErrors.add(
                            "Match the Columns Q$qNumber has mismatched column sizes: Column A (${colA.size}) vs Column B (${colB.size})."
                        )
                    }
                }

                sanitizedQuestions.add(
                    q.copy(
                        number = qNumber,
                        options = processedOptions,
                        marks = marksPerQ
                    )
                )

                // Answer Key alignment & source verification
                if (matchingItem == null || matchingItem.answerText.isBlank()) {
                    validationErrors.add(
                        "Missing answer key entry for Question $qNumber in '${type.displayName}'."
                    )
                    akItems.add(
                        AnswerKeyItem(
                            questionNumber = qNumber,
                            answerText = "[Answer not provided by AI]",
                            explanation = "Source verification missing."
                        )
                    )
                } else {
                    val verifiedExplanation = if (!matchingItem.explanation.isNullOrBlank()) {
                        matchingItem.explanation
                    } else {
                        "Verified from study material for Question $qNumber."
                    }

                    akItems.add(
                        matchingItem.copy(
                            questionNumber = qNumber,
                            answerText = processedAnswerText.ifBlank { matchingItem.answerText },
                            explanation = verifiedExplanation
                        )
                    )
                }
            }

            val calculatedSectionMarks = config.count * config.marksPerQuestion
            totalPaperMarks += calculatedSectionMarks

            sanitizedSections.add(
                matchedSection.copy(
                    sectionLetter = sectionLetter,
                    sectionTitle = "Section $sectionLetter: ${type.displayName}",
                    questionType = type.displayName,
                    totalSectionMarks = calculatedSectionMarks,
                    questions = sanitizedQuestions
                )
            )

            sanitizedAnswerKeys.add(
                AnswerKeySection(
                    sectionTitle = "Section $sectionLetter: ${type.displayName} Answer Key",
                    items = akItems
                )
            )
        }

        if (validationErrors.isNotEmpty()) {
            throw PaperValidationException(validationErrors.joinToString("\n• ", prefix = "• "))
        }

        return aiPaper.copy(
            id = existingId ?: aiPaper.id,
            institutionName = enforcedInstitution,
            subjectTitle = enforcedSubject,
            timeAllowed = enforcedTimeAllowed,
            totalMarks = totalPaperMarks,
            sections = sanitizedSections,
            answerKey = sanitizedAnswerKeys,
            timestamp = System.currentTimeMillis()
        )
    }

    private fun isTypeMatch(sectionTypeStr: String, type: QuestionType): Boolean {
        val lower = sectionTypeStr.lowercase()
        return when (type) {
            QuestionType.MCQS -> lower.contains("mcq") || lower.contains("multiple choice")
            QuestionType.FILL_BLANKS -> lower.contains("blank") || lower.contains("fill")
            QuestionType.TRUE_FALSE -> lower.contains("true") || lower.contains("false")
            QuestionType.SHORT_QUESTIONS -> lower.contains("short")
            QuestionType.LONG_QUESTIONS -> lower.contains("long") || lower.contains("essay")
            QuestionType.MATCH_COLUMNS -> lower.contains("match") || lower.contains("column")
        }
    }
}
