package com.example.utils

import com.example.data.model.AnswerKeyItem
import com.example.data.model.AnswerKeySection
import com.example.data.model.ExamSection
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaperData
import java.util.Random

object MultipleSetsGenerator {

    /**
     * B7: Generates a shuffled variant (Set A, Set B, or Set C) of the given paper.
     * Shuffles questions within sections and options within MCQs.
     * The Answer Key is precisely remapped so answers follow the shuffles.
     */
    fun generateSetVariant(
        basePaper: QuestionPaperData,
        setLabel: String, // e.g. "Set A", "Set B", "Set C"
        seed: Long = setLabel.hashCode().toLong()
    ): QuestionPaperData {
        val random = Random(seed)

        val shuffledSections = mutableListOf<ExamSection>()
        val remappedAnswerKey = mutableListOf<AnswerKeySection>()

        basePaper.sections.forEachIndexed { secIdx, section ->
            val originalQuestions = section.questions
            val originalAkSection = basePaper.answerKey.getOrNull(secIdx)
            val originalAkMap = originalAkSection?.items?.associateBy { it.questionNumber } ?: emptyMap()

            // 1. Shuffle question order (keeping same number of questions)
            val questionIndices = originalQuestions.indices.toList().shuffled(random)

            val newQuestions = mutableListOf<QuestionItem>()
            val newAkItems = mutableListOf<AnswerKeyItem>()

            questionIndices.forEachIndexed { newNumberIndex, oldIdx ->
                val oldQuestion = originalQuestions[oldIdx]
                val oldQNumber = oldQuestion.number
                val newQNumber = newNumberIndex + 1

                val oldAkItem = originalAkMap[oldQNumber]

                // If MCQ, shuffle options and update answer key text
                if (!oldQuestion.options.isNullOrEmpty() && oldQuestion.options.size == 4) {
                    val (shuffledOptions, newAnswerText) = shuffleMcqOptions(
                        oldOptions = oldQuestion.options,
                        originalAnswer = oldAkItem?.answerText ?: "",
                        random = random
                    )

                    val newQuestion = oldQuestion.copy(
                        number = newQNumber,
                        options = shuffledOptions
                    )
                    newQuestions.add(newQuestion)

                    newAkItems.add(
                        AnswerKeyItem(
                            questionNumber = newQNumber,
                            answerText = newAnswerText,
                            explanation = oldAkItem?.explanation
                        )
                    )
                } else {
                    // Non-MCQ question: keep text & columns, update number
                    val newQuestion = oldQuestion.copy(number = newQNumber)
                    newQuestions.add(newQuestion)

                    if (oldAkItem != null) {
                        newAkItems.add(
                            oldAkItem.copy(questionNumber = newQNumber)
                        )
                    }
                }
            }

            shuffledSections.add(
                section.copy(questions = newQuestions)
            )

            remappedAnswerKey.add(
                AnswerKeySection(
                    sectionTitle = "${section.sectionTitle} ($setLabel Key)",
                    items = newAkItems
                )
            )
        }

        val updatedSubjectTitle = if (basePaper.subjectTitle.contains("Set ")) {
            basePaper.subjectTitle.replace(Regex("Set [A-Z]"), setLabel)
        } else {
            "${basePaper.subjectTitle} ($setLabel)"
        }

        return basePaper.copy(
            id = java.util.UUID.randomUUID().toString(),
            subjectTitle = updatedSubjectTitle,
            sections = shuffledSections,
            answerKey = remappedAnswerKey
        )
    }

    /**
     * Shuffles 4 MCQ options and correctly updates the answer key option prefix.
     */
    fun shuffleMcqOptions(
        oldOptions: List<String>,
        originalAnswer: String,
        random: Random = Random()
    ): Pair<List<String>, String> {
        val prefixes = listOf("A) ", "B) ", "C) ", "D) ")

        // Extract option text content stripping "A) ", "B) ", etc.
        val cleanedOptions = oldOptions.map { opt ->
            opt.replace(Regex("^[A-Da-d]\\)\\s*"), "").trim()
        }

        // Identify which option was the correct one
        val cleanedOriginalAnswer = originalAnswer.replace(Regex("^[A-Da-d]\\)\\s*"), "").trim()
        val correctOptionIndex = cleanedOptions.indexOfFirst {
            it.equals(cleanedOriginalAnswer, ignoreCase = true) || originalAnswer.contains(it, ignoreCase = true)
        }.let { if (it == -1) 0 else it }

        val correctContent = cleanedOptions[correctOptionIndex]

        // Shuffle
        val shuffledIndices = (0..3).toList().shuffled(random)
        val shuffledContent = shuffledIndices.map { cleanedOptions[it] }
        val newCorrectIdx = shuffledContent.indexOf(correctContent).let { if (it == -1) 0 else it }

        val formattedOptions = shuffledContent.mapIndexed { idx, content ->
            "${prefixes[idx]}$content"
        }

        val newAnswerText = "${prefixes[newCorrectIdx]}$correctContent"
        return Pair(formattedOptions, newAnswerText)
    }
}
