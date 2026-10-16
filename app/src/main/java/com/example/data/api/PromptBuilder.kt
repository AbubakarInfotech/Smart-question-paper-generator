package com.example.data.api

import com.example.data.model.BloomsTaxonomyBalance
import com.example.data.model.DifficultyLevel
import com.example.data.model.ExamLanguage
import com.example.data.model.PaperFormatTemplate
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionType
import com.example.data.model.TopicWeight
import com.example.data.model.TypeConfig

object PromptBuilder {

    fun getSystemInstruction(language: ExamLanguage): String {
        val langName = if (language == ExamLanguage.URDU) "Urdu" else "English"
        val rtlNote = if (language == ExamLanguage.URDU) {
            "CRITICAL URDU REQUIREMENT: All section titles, instructions, question texts, options, column items, word banks, and answer keys MUST be written in genuine, fluent Urdu (اردو) language script. Do not output English words when generating an Urdu paper."
        } else ""

        return """
            You are a senior educational examination author, curriculum director, and assessment specialist.
            Your task is to craft a complete, highly rigorous academic examination paper and answer key based strictly on the provided study material.

            Language Requirement: $langName. $rtlNote

            STRICT JSON OUTPUT FORMAT RULES:
            You MUST return a valid JSON object matching this schema:
            {
              "institutionName": "String",
              "subjectTitle": "String",
              "timeAllowed": "String",
              "totalMarks": Int,
              "language": "$langName",
              "instructions": ["General instruction 1", "General instruction 2"],
              "sections": [
                {
                  "sectionLetter": "A",
                  "sectionTitle": "Section A: Multiple Choice Questions",
                  "questionType": "Multiple Choice (MCQs)",
                  "totalSectionMarks": Int,
                  "instructions": "Choose the best option for each question.",
                  "choiceInstruction": "Attempt any N out of M questions" (optional string for board/subjective choices, or null),
                  "wordBank": ["word1", "word2"] (optional, string array for fill-in-blanks only, otherwise null),
                  "questions": [
                    {
                      "number": 1,
                      "questionText": "Question text here",
                      "options": ["A) Option 1", "B) Option 2", "C) Option 3", "D) Option 4"],
                      "columnA": null,
                      "columnB": null,
                      "bloomsLevel": "Remember | Understand | Apply | Analyze" (mandatory Bloom tag),
                      "marks": 1
                    }
                  ]
                }
              ],
              "answerKey": [
                {
                  "sectionTitle": "Section A: Multiple Choice Questions Answer Key",
                  "items": [
                    {
                      "questionNumber": 1,
                      "answerText": "A) Option 1",
                      "explanation": "Clear explanation citing supporting fact from source material."
                    }
                  ]
                }
              ]
            }

            CORE ASSESSMENT INTEGRITY RULES (MANDATORY):
            1. EXACT QUESTION COUNTS:
               You MUST generate PRECISELY the number of questions requested for each section. If 5 questions are requested, deliver exactly 5. Never truncate, omit, or produce fewer questions.
            2. SHUFFLE CORRECT ANSWER POSITIONS (A, B, C, D):
               For Multiple Choice (MCQ) questions, the position of the correct answer MUST be uniformly balanced across options A), B), C), and D) (~25% each). NEVER place the correct answer as option A) repeatedly. Vary the correct letter position unpredictably from question to question.
            3. NO DUPLICATE CONCEPTS OR REDUNDANT QUESTIONS:
               Every single question across all sections must evaluate a distinct, unique concept, principle, definition, or calculation from the text. Never test the same concept or definition multiple times with slight wording variations.
            4. STRICT SOURCE VERIFICATION:
               Every question and answer MUST be strictly derived from and verifiable against the provided study material. Never hallucinate facts outside the provided text. In the answerKey, the explanation field MUST explicitly reference the supporting fact or sentence from the source material.
            5. QUESTION FORMAT SPECIFICS:
               - MCQs: Exactly 4 options labeled A), B), C), D). Exactly one correct.
               - True/False: Declarative statement with answerText "True" or "False".
               - Fill in the Blanks: Use "________" for blanks.
               - Match the Columns: Equal length columnA and columnB lists (at least 3 items each).
               - Bloom's Taxonomy: Assign "Remember", "Understand", "Apply", or "Analyze" in bloomsLevel.
        """.trimIndent()
    }

    fun buildUserPrompt(
        sourceMaterial: String,
        selectedTypes: Map<QuestionType, TypeConfig>,
        difficulty: DifficultyLevel,
        language: ExamLanguage,
        includeWordBank: Boolean,
        institutionName: String,
        subjectTitle: String,
        timeAllowed: String,
        topics: List<TopicWeight> = emptyList(),
        bloomsBalance: BloomsTaxonomyBalance = BloomsTaxonomyBalance(),
        formatTemplate: PaperFormatTemplate = PaperFormatTemplate.STANDARD,
        correctionReminder: String? = null
    ): String {
        var totalMarksCalculated = 0
        val typeInstructions = selectedTypes.entries
            .filter { it.value.selected && it.value.count > 0 }
            .joinToString("\n") { (type, config) ->
                val sectionMarks = config.count * config.marksPerQuestion
                totalMarksCalculated += sectionMarks
                val extra = when (type) {
                    QuestionType.MCQS -> " (EXACTLY 4 options: A, B, C, D. Uniformly shuffle correct answer positions across A, B, C, D!)"
                    QuestionType.FILL_BLANKS -> if (includeWordBank) " (Include a shared wordBank with all candidate words at section level)" else ""
                    QuestionType.MATCH_COLUMNS -> " (Provide equal length columnA and columnB lists)"
                    else -> ""
                }
                "- ${type.displayName}: Exactly ${config.count} questions, ${config.marksPerQuestion} mark(s) each, section total: $sectionMarks marks$extra."
            }

        // B4: Topic weighting instructions
        val activeTopics = topics.filter { it.selected }
        val topicInstructions = if (activeTopics.isNotEmpty()) {
            val listStr = activeTopics.joinToString("\n") {
                "- Focus Topic: \"${it.topicName}\" (Weight: ${it.weightPercent}%)"
            }
            """
            TOPIC / CHAPTER FOCUS & WEIGHT DISTRIBUTION (B4):
            CRITICAL: Questions must be generated EXCLUSIVELY from the following selected topics according to their weight:
            $listStr
            Do NOT ask questions on topics outside this list.
            """.trimIndent()
        } else ""

        // B5: Bloom's taxonomy balance instructions
        val bloomsInstruction = """
            BLOOM'S TAXONOMY COGNITIVE DISTRIBUTION (B5):
            Balance question cognitive levels approximately according to:
            - Remember (Recall/Facts): ~${bloomsBalance.rememberPercent}%
            - Understand (Concepts/Explanations): ~${bloomsBalance.understandPercent}%
            - Apply (Calculations/Problem-solving): ~${bloomsBalance.applyPercent}%
            - Analyze (Critical thinking/Comparisons): ~${bloomsBalance.analyzePercent}%
            Each question MUST include the appropriate tag in "bloomsLevel".
        """.trimIndent()

        // B6: Paper Format Template instructions
        val templateInstruction = when (formatTemplate) {
            PaperFormatTemplate.PAKISTANI_BOARD -> """
                EXAM FORMAT STYLE: PAKISTANI BOARD FORMAT (BISE / FBISE Style)
                - Section A must be dedicated Objective Part (MCQs).
                - Section B must be Subjective Short Questions with choice (e.g. "Attempt any 5 out of 8 questions"). Include this in `choiceInstruction`.
                - Section C must be Subjective Long Questions with choice (e.g. "Attempt any 2 out of 3 questions"). Include this in `choiceInstruction`.
            """.trimIndent()
            PaperFormatTemplate.QUIZ -> """
                EXAM FORMAT STYLE: QUICK QUIZ FORMAT
                - Fast, rapid evaluation focused strictly on fundamental concepts.
            """.trimIndent()
            PaperFormatTemplate.MIDTERM -> """
                EXAM FORMAT STYLE: MID-TERM EXAMINATION FORMAT
                - Rigorous mid-term assessment balancing direct recall and applied problems.
            """.trimIndent()
            PaperFormatTemplate.FINAL_EXAM -> """
                EXAM FORMAT STYLE: FINAL COMPREHENSIVE EXAMINATION FORMAT
                - Full terminal examination covering all cognitive levels with high analytical rigor.
            """.trimIndent()
            PaperFormatTemplate.STANDARD -> ""
        }

        val correctionBlock = if (!correctionReminder.isNullOrBlank()) {
            """
            ATTENTION: A PREVIOUS VALIDATION ATTEMPT FAILED WITH:
            $correctionReminder
            You MUST fix these exact errors. Ensure the counts match identically, all MCQs have 4 options, and answer keys are fully populated.
            """.trimIndent()
        } else ""

        return """
            CREATE A COMPLETE QUESTION PAPER WITH THE FOLLOWING SPECIFICATIONS:

            EXAM HEADER DETAILS:
            - Institution Name: ${institutionName.ifBlank { "ACADEMIC ASSESSMENT BOARD" }}
            - Subject / Chapter Title: ${subjectTitle.ifBlank { "COMPREHENSIVE UNIT TEST" }}
            - Time Allowed: ${timeAllowed.ifBlank { "1 Hour 30 Mins" }}
            - Target Total Marks: $totalMarksCalculated
            - Language: ${language.displayName}
            - Difficulty Level: ${difficulty.displayName} (${difficulty.promptInstruction})

            $templateInstruction

            REQUIRED SECTIONS & EXACT QUESTION COUNTS:
            $typeInstructions

            $topicInstructions

            $bloomsInstruction

            CRITICAL ASSESSMENT INTEGRITY MANDATES:
            1. EXACT QUESTION COUNTS: Generate PRECISELY the number of questions listed above for each section. Never provide fewer questions.
            2. SHUFFLE CORRECT ANSWER POSITIONS: For MCQs, evenly distribute the correct answers among options A), B), C), and D). Do NOT default to 'A)' for multiple questions!
            3. NO DUPLICATE CONCEPTS: Every question across all sections must test a distinct, separate concept or fact. Avoid redundant or overlapping questions.
            4. STRICT VERIFICATION AGAINST SOURCE TEXT: Every single question and answer MUST be factually supported by the source material. In the answerKey, the "explanation" for every item MUST explicitly cite the supporting sentence or fact from the text.

            $correctionBlock

            SOURCE STUDY MATERIAL:
            ---
            $sourceMaterial
            ---

            Generate the full JSON question paper now adhering strictly to the schema and mandates.
        """.trimIndent()
    }

    fun buildSingleQuestionPrompt(
        sourceMaterial: String,
        sectionTitle: String,
        questionType: String,
        originalQuestion: QuestionItem,
        language: ExamLanguage
    ): String {
        val langName = if (language == ExamLanguage.URDU) "Urdu" else "English"
        return """
            You are an examination question author.
            Regenerate ONLY this single question for section "$sectionTitle" (Type: $questionType).
            The question must have ${originalQuestion.marks} marks.
            Language: $langName.

            ORIGINAL QUESTION BEING REPLACED:
            Q${originalQuestion.number}. ${originalQuestion.questionText}

            SOURCE MATERIAL TO BASE QUESTION ON:
            ---
            $sourceMaterial
            ---

            REQUIREMENTS:
            1. The question and answer MUST be strictly derived from and verifiable against the source material.
            2. It MUST test a fresh, distinct concept not covered by other obvious questions.
            3. If MCQ, exactly 4 options with the correct answer randomized across A, B, C, D.
            4. The explanation in answerKeyItem must cite the fact from the source text verifying the answer.

            Return a single JSON object with this EXACT structure:
            {
              "question": {
                "number": ${originalQuestion.number},
                "questionText": "New question text derived from source",
                "options": ${if (originalQuestion.options != null) "[\"A) opt1\", \"B) opt2\", \"C) opt3\", \"D) opt4\"]" else "null"},
                "columnA": ${if (originalQuestion.columnA != null) "[\"item1\", \"item2\", \"item3\"]" else "null"},
                "columnB": ${if (originalQuestion.columnB != null) "[\"match1\", \"match2\", \"match3\"]" else "null"},
                "bloomsLevel": "Understand",
                "marks": ${originalQuestion.marks}
              },
              "answerKeyItem": {
                "questionNumber": ${originalQuestion.number},
                "answerText": "Correct answer text",
                "explanation": "Verified from source: [citation or explanation]"
              }
            }
        """.trimIndent()
    }
}
