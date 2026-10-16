package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.api.GeminiApiClient
import com.example.data.api.PromptBuilder
import com.example.data.db.AppDatabase
import com.example.data.db.PaperRepository
import com.example.data.model.AnswerKeyItem
import com.example.data.model.AnswerKeySection
import com.example.data.model.BloomsTaxonomyBalance
import com.example.data.model.DifficultyLevel
import com.example.data.model.ExamLanguage
import com.example.data.model.ExamSection
import com.example.data.model.ExportCopyType
import com.example.data.model.PaperFormatTemplate
import com.example.data.model.PaperHeaderCustomization
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaperData
import com.example.data.model.QuestionType
import com.example.data.model.TopicWeight
import com.example.data.model.TypeConfig
import com.example.data.security.SecurePreferences
import com.example.utils.DocxExporter
import com.example.utils.ExtractedSource
import com.example.utils.FileExtractor
import com.example.utils.PaperValidationException
import com.example.utils.PaperValidator
import com.example.utils.PdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class InputMode {
    PASTE_TEXT,
    FILE_UPLOAD
}

sealed interface GenerationState {
    object Idle : GenerationState
    data class Loading(val message: String) : GenerationState
    data class Success(val paper: QuestionPaperData) : GenerationState
    data class Error(val message: String) : GenerationState
}

class QuestionPaperViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PaperRepository(AppDatabase.getInstance(application).paperDao())

    val savedPapers: StateFlow<List<QuestionPaperData>> = repository.allPapers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Form Inputs
    val inputMode = MutableStateFlow(InputMode.PASTE_TEXT)
    val inputText = MutableStateFlow("")

    // File Upload State (A1)
    val selectedFileName = MutableStateFlow<String?>(null)
    val fileContentText = MutableStateFlow("")
    val filePreviewSnippet = MutableStateFlow("")
    val fileCharCount = MutableStateFlow(0)
    val fileInlineMimeType = MutableStateFlow<String?>(null)
    val fileInlineBase64 = MutableStateFlow<String?>(null)
    val isImageOrScannedDoc = MutableStateFlow(false)
    val fileNoticeMessage = MutableStateFlow<String?>(null)

    // Configuration
    val typeConfigs = MutableStateFlow(
        QuestionType.values().associateWith { type ->
            TypeConfig(
                selected = type == QuestionType.MCQS || type == QuestionType.FILL_BLANKS || type == QuestionType.SHORT_QUESTIONS,
                count = type.defaultCount,
                marksPerQuestion = type.defaultMarks
            )
        }
    )

    val difficulty = MutableStateFlow(DifficultyLevel.MEDIUM)
    val language = MutableStateFlow(ExamLanguage.ENGLISH)
    val includeWordBank = MutableStateFlow(true)

    // Exam Metadata
    val institutionName = MutableStateFlow("ACADEMIC ASSESSMENT BOARD")
    val subjectTitle = MutableStateFlow("CHAPTER EVALUATION TEST")
    val timeAllowed = MutableStateFlow("1 Hour 30 Mins")

    // B3: Header Customization State
    val headerCustomization = MutableStateFlow(PaperHeaderCustomization())

    // B4: Topic / Chapter Control State
    val topics = MutableStateFlow<List<TopicWeight>>(emptyList())

    // B5: Bloom's Taxonomy Balance State
    val bloomsBalance = MutableStateFlow(BloomsTaxonomyBalance())

    // B6: Paper Format Templates State
    val formatTemplate = MutableStateFlow(PaperFormatTemplate.STANDARD)

    // Secure API Key (A6)
    val customApiKey = MutableStateFlow(SecurePreferences.getApiKey(application))

    // Preferred Gemini Model (B11)
    val selectedGeminiModel = MutableStateFlow(GeminiApiClient.PRIMARY_MODEL)

    // UI & Output State
    val generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val currentPaper = MutableStateFlow<QuestionPaperData?>(null)
    val isAnswerKeyVisible = MutableStateFlow(false)

    // Dedicated generation job to survive rotation and backgrounding (A7)
    private var generationJob: Job? = null

    init {
        // Save whenever custom API key is modified
        viewModelScope.launch {
            customApiKey.collect { key ->
                SecurePreferences.setApiKey(getApplication(), key)
            }
        }
    }

    fun toggleTypeSelection(type: QuestionType) {
        val current = typeConfigs.value.toMutableMap()
        val old = current[type] ?: TypeConfig()
        current[type] = old.copy(selected = !old.selected)
        typeConfigs.value = current
    }

    fun updateTypeCount(type: QuestionType, count: Int) {
        val current = typeConfigs.value.toMutableMap()
        val old = current[type] ?: TypeConfig()
        current[type] = old.copy(count = count.coerceAtLeast(1))
        typeConfigs.value = current
    }

    fun updateTypeMarks(type: QuestionType, marks: Int) {
        val current = typeConfigs.value.toMutableMap()
        val old = current[type] ?: TypeConfig()
        current[type] = old.copy(marksPerQuestion = marks.coerceAtLeast(1))
        typeConfigs.value = current
    }

    fun updateHeaderCustomization(customization: PaperHeaderCustomization) {
        headerCustomization.value = customization
        currentPaper.value?.let { paper ->
            val updated = paper.copy(headerCustomization = customization)
            currentPaper.value = updated
            viewModelScope.launch(Dispatchers.IO) {
                repository.savePaper(updated)
            }
        }
    }

    fun setFileUri(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val extracted = FileExtractor.extractFromFile(context, uri)

                selectedFileName.value = extracted.fileName
                fileContentText.value = extracted.text
                filePreviewSnippet.value = extracted.previewText
                fileCharCount.value = extracted.originalCharCount
                fileInlineMimeType.value = extracted.inlineDataMimeType
                fileInlineBase64.value = extracted.inlineDataBase64
                isImageOrScannedDoc.value = extracted.isImageOrScanned
                fileNoticeMessage.value = if (extracted.isTrimmed) "Input material was long and trimmed to 40,000 characters." else null

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Loaded ${extracted.fileName}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Failed to read file: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun clearFileUpload() {
        selectedFileName.value = null
        fileContentText.value = ""
        filePreviewSnippet.value = ""
        fileCharCount.value = 0
        fileInlineMimeType.value = null
        fileInlineBase64.value = null
        isImageOrScannedDoc.value = false
        fileNoticeMessage.value = null
    }

    fun loadSampleChapterText() {
        inputMode.value = InputMode.PASTE_TEXT
        inputText.value = """
            Chapter 4: Photosynthesis and Cellular Respiration

            Photosynthesis is the biological process used by plants, algae, and cyanobacteria to convert light energy into chemical energy stored in glucose. The process takes place in the chloroplasts, using the green pigment chlorophyll.
            
            Chemical Equation for Photosynthesis:
            6 CO2 + 6 H2O + Light Energy -> C6H12O6 + 6 O2

            Two main stages of Photosynthesis:
            1. Light-Dependent Reactions: Occur in the thylakoid membranes; produce ATP and NADPH while releasing oxygen gas through the photolysis of water.
            2. Light-Independent Reactions (Calvin Cycle): Occur in the stroma; utilize ATP and NADPH to fix carbon dioxide into G3P and subsequently glucose.

            Cellular Respiration is the catabolic pathway that breaks down glucose in the presence of oxygen to release usable cellular energy in the form of ATP. It occurs in three main stages:
            1. Glycolysis: Takes place in the cytoplasm, breaking 1 glucose molecule into 2 pyruvate molecules with a net yield of 2 ATP and 2 NADH.
            2. Krebs Cycle (Citric Acid Cycle): Occurs in the mitochondrial matrix, producing CO2, NADH, FADH2, and 2 ATP.
            3. Electron Transport Chain & Oxidative Phosphorylation: Takes place on the inner mitochondrial cristae, generating approximately 32-34 ATP.

            Overall Respiration Equation:
            C6H12O6 + 6 O2 -> 6 CO2 + 6 H2O + ATP (Energy)

            Key differences between Photosynthesis and Cellular Respiration:
            - Photosynthesis is an anabolic, endergonic process occurring only in photosynthetic organisms during daylight hours.
            - Respiration is a catabolic, exergonic process taking place continuously 24/7 in all living cells.
        """.trimIndent()
        subjectTitle.value = "Chapter 4: Photosynthesis & Cellular Respiration"
    }

    fun generateQuestionPaper(saveAsNew: Boolean = true) {
        val material = if (inputMode.value == InputMode.PASTE_TEXT) {
            inputText.value.trim()
        } else {
            fileContentText.value.trim()
        }

        val hasInlineData = !fileInlineBase64.value.isNullOrBlank()

        if (!hasInlineData && material.length < 30) {
            generationState.value = GenerationState.Error("Please enter or upload sufficient study material (at least 30 characters).")
            return
        }

        val hasSelectedType = typeConfigs.value.any { it.value.selected && it.value.count > 0 }
        if (!hasSelectedType) {
            generationState.value = GenerationState.Error("Please select at least one question type with count > 0.")
            return
        }

        val existingId = if (!saveAsNew) currentPaper.value?.id else null

        // Cancel any previous running job
        generationJob?.cancel()

        generationJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) {
                    generationState.value = GenerationState.Loading("Analyzing study material and preparing blueprint...")
                }

                val systemPrompt = PromptBuilder.getSystemInstruction(language.value)
                var userPrompt = PromptBuilder.buildUserPrompt(
                    sourceMaterial = material,
                    selectedTypes = typeConfigs.value,
                    difficulty = difficulty.value,
                    language = language.value,
                    includeWordBank = includeWordBank.value,
                    institutionName = institutionName.value,
                    subjectTitle = subjectTitle.value,
                    timeAllowed = timeAllowed.value,
                    topics = topics.value,
                    bloomsBalance = bloomsBalance.value,
                    formatTemplate = formatTemplate.value
                )

                withContext(Dispatchers.Main) {
                    generationState.value = GenerationState.Loading("Generating questions and answer key with Gemini...")
                }

                var generatedPaper: QuestionPaperData
                var validatedPaper: QuestionPaperData? = null
                var attempt = 1

                while (attempt <= 2 && validatedPaper == null) {
                    try {
                        generatedPaper = GeminiApiClient.generateQuestionPaper(
                            apiKeyOverride = customApiKey.value,
                            prompt = userPrompt,
                            systemInstructionText = systemPrompt,
                            inlineDataMimeType = fileInlineMimeType.value,
                            inlineDataBase64 = fileInlineBase64.value,
                            selectedModelOverride = selectedGeminiModel.value
                        )

                        // A4: Validate marks, counts, 4 options, match column sizes, answer keys
                        validatedPaper = PaperValidator.validateAndSanitize(
                            aiPaper = generatedPaper,
                            requestedConfigs = typeConfigs.value,
                            userInstitution = institutionName.value,
                            userSubject = subjectTitle.value,
                            userTimeAllowed = timeAllowed.value,
                            existingId = existingId,
                            shuffleMcqPositions = true
                        ).copy(headerCustomization = headerCustomization.value)
                    } catch (validationEx: PaperValidationException) {
                        if (attempt == 1) {
                            // Auto-retry once with explicit correction reminder per requirement A4
                            attempt++
                            withContext(Dispatchers.Main) {
                                generationState.value = GenerationState.Loading("Auto-correcting question counts and options...")
                            }
                            userPrompt = PromptBuilder.buildUserPrompt(
                                sourceMaterial = material,
                                selectedTypes = typeConfigs.value,
                                difficulty = difficulty.value,
                                language = language.value,
                                includeWordBank = includeWordBank.value,
                                institutionName = institutionName.value,
                                subjectTitle = subjectTitle.value,
                                timeAllowed = timeAllowed.value,
                                topics = topics.value,
                                bloomsBalance = bloomsBalance.value,
                                formatTemplate = formatTemplate.value,
                                correctionReminder = validationEx.message
                            )
                        } else {
                            throw validationEx
                        }
                    }
                }

                val finalPaper = validatedPaper
                    ?: throw IllegalStateException("Paper validation failed after retry.")

                // Save or update in Room DB (A5)
                repository.savePaper(finalPaper)

                withContext(Dispatchers.Main) {
                    currentPaper.value = finalPaper
                    generationState.value = GenerationState.Success(finalPaper)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    generationState.value = GenerationState.Error(e.localizedMessage ?: "Unknown generation failure.")
                }
            }
        }
    }

    fun regenerate(replaceExisting: Boolean) {
        generateQuestionPaper(saveAsNew = !replaceExisting)
    }

    // ==========================================
    // PART B1: EDIT PAPER FUNCTIONALITIES
    // ==========================================

    /**
     * Updates an existing question in a section, recalculates section marks and total marks automatically,
     * updates answer key if answer text provided, and persists to Room.
     */
    fun updateQuestion(
        sectionIndex: Int,
        questionIndex: Int,
        updatedQuestion: QuestionItem,
        updatedAnswerText: String? = null,
        updatedExplanation: String? = null
    ) {
        val paper = currentPaper.value ?: return
        if (sectionIndex !in paper.sections.indices) return
        val targetSection = paper.sections[sectionIndex]
        if (questionIndex !in targetSection.questions.indices) return

        val newQuestions = targetSection.questions.toMutableList()
        newQuestions[questionIndex] = updatedQuestion

        val newSectionMarks = newQuestions.sumOf { it.marks }
        val updatedSection = targetSection.copy(
            questions = newQuestions,
            totalSectionMarks = newSectionMarks
        )

        val newSections = paper.sections.toMutableList()
        newSections[sectionIndex] = updatedSection

        // Update Answer Key item if requested
        val newAnswerKey = paper.answerKey.toMutableList()
        if (updatedAnswerText != null && sectionIndex in newAnswerKey.indices) {
            val akSec = newAnswerKey[sectionIndex]
            val newItems = akSec.items.map { item ->
                if (item.questionNumber == updatedQuestion.number) {
                    item.copy(
                        answerText = updatedAnswerText,
                        explanation = updatedExplanation ?: item.explanation
                    )
                } else item
            }
            newAnswerKey[sectionIndex] = akSec.copy(items = newItems)
        }

        val totalMarks = newSections.sumOf { it.totalSectionMarks }
        val updatedPaper = paper.copy(
            sections = newSections,
            totalMarks = totalMarks,
            answerKey = newAnswerKey
        )

        currentPaper.value = updatedPaper
        generationState.value = GenerationState.Success(updatedPaper)
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePaper(updatedPaper)
        }
    }

    /**
     * Deletes a question from a section, renumbers subsequent questions,
     * recalculates totals, updates answer key, and persists to Room.
     */
    fun deleteQuestion(sectionIndex: Int, questionIndex: Int) {
        val paper = currentPaper.value ?: return
        if (sectionIndex !in paper.sections.indices) return
        val targetSection = paper.sections[sectionIndex]
        if (questionIndex !in targetSection.questions.indices) return

        val targetQNum = targetSection.questions[questionIndex].number

        val newQuestions = targetSection.questions.filterIndexed { idx, _ -> idx != questionIndex }
            .mapIndexed { idx, q -> q.copy(number = idx + 1) }

        val newSectionMarks = newQuestions.sumOf { it.marks }
        val updatedSection = targetSection.copy(
            questions = newQuestions,
            totalSectionMarks = newSectionMarks
        )

        val newSections = paper.sections.toMutableList()
        newSections[sectionIndex] = updatedSection

        // Filter and renumber answer key items
        val newAnswerKey = paper.answerKey.toMutableList()
        if (sectionIndex in newAnswerKey.indices) {
            val akSec = newAnswerKey[sectionIndex]
            val newItems = akSec.items.filter { it.questionNumber != targetQNum }
                .mapIndexed { idx, item -> item.copy(questionNumber = idx + 1) }
            newAnswerKey[sectionIndex] = akSec.copy(items = newItems)
        }

        val totalMarks = newSections.sumOf { it.totalSectionMarks }
        val updatedPaper = paper.copy(
            sections = newSections,
            totalMarks = totalMarks,
            answerKey = newAnswerKey
        )

        currentPaper.value = updatedPaper
        generationState.value = GenerationState.Success(updatedPaper)
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePaper(updatedPaper)
        }
    }

    /**
     * Adds a manual question to a section, appends to answer key, and recalculates totals.
     */
    fun addManualQuestion(
        sectionIndex: Int,
        questionText: String,
        marks: Int,
        options: List<String>? = null,
        answerText: String = "",
        explanation: String? = null
    ) {
        val paper = currentPaper.value ?: return
        if (sectionIndex !in paper.sections.indices) return
        val targetSection = paper.sections[sectionIndex]

        val newNumber = targetSection.questions.size + 1
        val newQuestion = QuestionItem(
            number = newNumber,
            questionText = questionText,
            options = options,
            marks = marks
        )

        val newQuestions = targetSection.questions + newQuestion
        val newSectionMarks = newQuestions.sumOf { it.marks }
        val updatedSection = targetSection.copy(
            questions = newQuestions,
            totalSectionMarks = newSectionMarks
        )

        val newSections = paper.sections.toMutableList()
        newSections[sectionIndex] = updatedSection

        // Add to answer key
        val newAnswerKey = paper.answerKey.toMutableList()
        if (sectionIndex in newAnswerKey.indices) {
            val akSec = newAnswerKey[sectionIndex]
            val newItems = akSec.items + AnswerKeyItem(
                questionNumber = newNumber,
                answerText = answerText.ifBlank { "Solution to be evaluated by teacher" },
                explanation = explanation
            )
            newAnswerKey[sectionIndex] = akSec.copy(items = newItems)
        }

        val totalMarks = newSections.sumOf { it.totalSectionMarks }
        val updatedPaper = paper.copy(
            sections = newSections,
            totalMarks = totalMarks,
            answerKey = newAnswerKey
        )

        currentPaper.value = updatedPaper
        generationState.value = GenerationState.Success(updatedPaper)
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePaper(updatedPaper)
        }
    }

    /**
     * Reorders questions within a section.
     */
    fun reorderQuestions(sectionIndex: Int, fromIndex: Int, toIndex: Int) {
        val paper = currentPaper.value ?: return
        if (sectionIndex !in paper.sections.indices) return
        val targetSection = paper.sections[sectionIndex]
        if (fromIndex !in targetSection.questions.indices || toIndex !in targetSection.questions.indices) return

        val list = targetSection.questions.toMutableList()
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)

        val renumbered = list.mapIndexed { idx, q -> q.copy(number = idx + 1) }
        val updatedSection = targetSection.copy(questions = renumbered)
        val newSections = paper.sections.toMutableList()
        newSections[sectionIndex] = updatedSection

        val updatedPaper = paper.copy(sections = newSections)
        currentPaper.value = updatedPaper
        generationState.value = GenerationState.Success(updatedPaper)
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePaper(updatedPaper)
        }
    }

    /**
     * Reorders sections within the exam paper.
     */
    fun reorderSections(fromIndex: Int, toIndex: Int) {
        val paper = currentPaper.value ?: return
        if (fromIndex !in paper.sections.indices || toIndex !in paper.sections.indices) return

        val secList = paper.sections.toMutableList()
        val sec = secList.removeAt(fromIndex)
        secList.add(toIndex, sec)

        val letters = listOf("A", "B", "C", "D", "E", "F", "G")
        val renumberedSections = secList.mapIndexed { idx, s ->
            val letter = letters.getOrElse(idx) { (idx + 1).toString() }
            s.copy(sectionLetter = letter)
        }

        val akList = paper.answerKey.toMutableList()
        if (fromIndex in akList.indices && toIndex in akList.indices) {
            val ak = akList.removeAt(fromIndex)
            akList.add(toIndex, ak)
        }

        val updatedPaper = paper.copy(sections = renumberedSections, answerKey = akList)
        currentPaper.value = updatedPaper
        generationState.value = GenerationState.Success(updatedPaper)
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePaper(updatedPaper)
        }
    }

    /**
     * B1: "Regenerate this question only" button
     * Sends only that question's context + source material to Gemini and replaces the question and key item.
     */
    fun regenerateSingleQuestion(
        context: Context,
        sectionIndex: Int,
        questionIndex: Int
    ) {
        val paper = currentPaper.value ?: return
        if (sectionIndex !in paper.sections.indices) return
        val targetSection = paper.sections[sectionIndex]
        if (questionIndex !in targetSection.questions.indices) return
        val originalQ = targetSection.questions[questionIndex]

        val material = if (inputMode.value == InputMode.PASTE_TEXT) {
            inputText.value.trim()
        } else {
            fileContentText.value.trim()
        }.ifBlank { paper.subjectTitle }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Regenerating Q${originalQ.number} with Gemini...", Toast.LENGTH_SHORT).show()
                }

                val prompt = PromptBuilder.buildSingleQuestionPrompt(
                    sourceMaterial = material,
                    sectionTitle = targetSection.sectionTitle,
                    questionType = targetSection.questionType,
                    originalQuestion = originalQ,
                    language = language.value
                )
                val systemPrompt = PromptBuilder.getSystemInstruction(language.value)

                val result = GeminiApiClient.regenerateSingleQuestion(
                    apiKeyOverride = customApiKey.value,
                    prompt = prompt,
                    systemInstructionText = systemPrompt
                )

                withContext(Dispatchers.Main) {
                    updateQuestion(
                        sectionIndex = sectionIndex,
                        questionIndex = questionIndex,
                        updatedQuestion = result.question.copy(number = originalQ.number, marks = originalQ.marks),
                        updatedAnswerText = result.answerKeyItem?.answerText,
                        updatedExplanation = result.answerKeyItem?.explanation
                    )
                    Toast.makeText(context, "Q${originalQ.number} regenerated successfully!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Single question regeneration failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ==========================================
    // PART B2: EXPORT OPTIONS (PDF, DOCX, SHARE, PRINT)
    // ==========================================

    fun exportPdf(
        context: Context,
        copyType: ExportCopyType = ExportCopyType.TEACHER,
        isShare: Boolean = false
    ) {
        val paper = currentPaper.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = PdfGenerator.generatePdf(context, paper, copyType)
                withContext(Dispatchers.Main) {
                    PdfGenerator.openOrSharePdf(context, file, isShare)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "PDF generation failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun printCurrentPaper(context: Context, copyType: ExportCopyType = ExportCopyType.TEACHER) {
        val paper = currentPaper.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = PdfGenerator.generatePdf(context, paper, copyType)
                withContext(Dispatchers.Main) {
                    PdfGenerator.printPdf(context, file)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Printing failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun exportDocx(
        context: Context,
        copyType: ExportCopyType = ExportCopyType.TEACHER,
        isShare: Boolean = false
    ) {
        val paper = currentPaper.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = DocxExporter.generateDocx(context, paper, copyType)
                withContext(Dispatchers.Main) {
                    DocxExporter.openOrShareDocx(context, file, isShare)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "DOCX export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun copyPaperToClipboard(context: Context) {
        val paper = currentPaper.value ?: return
        val builder = StringBuilder()
        builder.append("=========================================\n")
        builder.append("${paper.institutionName.uppercase()}\n")
        builder.append("${paper.subjectTitle}\n")
        builder.append("Time Allowed: ${paper.timeAllowed}   |   Total Marks: ${paper.totalMarks}\n")
        if (paper.headerCustomization.candidateInfoLine.isNotBlank()) {
            builder.append("${paper.headerCustomization.candidateInfoLine}\n")
        }
        builder.append("=========================================\n\n")

        if (paper.instructions.isNotEmpty()) {
            builder.append("GENERAL INSTRUCTIONS:\n")
            paper.instructions.forEach { builder.append("• $it\n") }
            builder.append("\n")
        }

        paper.sections.forEach { section ->
            builder.append("${section.sectionTitle}  [${section.totalSectionMarks} Marks]\n")
            builder.append("-----------------------------------------\n")
            if (section.instructions.isNotBlank()) {
                builder.append("Note: ${section.instructions}\n")
            }
            if (!section.wordBank.isNullOrEmpty()) {
                builder.append("Word Bank: [ ${section.wordBank.joinToString(", ")} ]\n")
            }
            builder.append("\n")

            section.questions.forEach { q ->
                builder.append("Q${q.number}. ${q.questionText} [${q.marks} Marks]\n")
                if (!q.options.isNullOrEmpty()) {
                    q.options.forEach { opt -> builder.append("   $opt\n") }
                }
                if (!q.columnA.isNullOrEmpty() && !q.columnB.isNullOrEmpty()) {
                    builder.append("   Column A:\t\tColumn B:\n")
                    val maxRows = maxOf(q.columnA.size, q.columnB.size)
                    for (r in 0 until maxRows) {
                        val a = q.columnA.getOrNull(r) ?: ""
                        val b = q.columnB.getOrNull(r) ?: ""
                        builder.append("   $a\t\t$b\n")
                    }
                }
                builder.append("\n")
            }
        }

        builder.append("\n=========================================\n")
        builder.append("ANSWER KEY & SOLUTIONS\n")
        builder.append("=========================================\n")
        paper.answerKey.forEach { akSec ->
            builder.append("\n${akSec.sectionTitle}:\n")
            akSec.items.forEach { item ->
                builder.append("Q${item.questionNumber}: ${item.answerText}\n")
                if (!item.explanation.isNullOrBlank()) {
                    builder.append("   Explanation: ${item.explanation}\n")
                }
            }
        }

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Question Paper", builder.toString())
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Question paper copied to clipboard!", Toast.LENGTH_SHORT).show()
    }

    fun addTopic(name: String, weightPercent: Int = 100) {
        if (name.isBlank()) return
        val current = topics.value.toMutableList()
        current.add(TopicWeight(topicName = name.trim(), weightPercent = weightPercent, selected = true))
        topics.value = current
    }

    fun removeTopic(index: Int) {
        val current = topics.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            topics.value = current
        }
    }

    fun toggleTopic(index: Int) {
        val current = topics.value.toMutableList()
        if (index in current.indices) {
            val item = current[index]
            current[index] = item.copy(selected = !item.selected)
            topics.value = current
        }
    }

    fun updateBloomsBalance(remember: Int, understand: Int, apply: Int, analyze: Int) {
        bloomsBalance.value = BloomsTaxonomyBalance(
            rememberPercent = remember,
            understandPercent = understand,
            applyPercent = apply,
            analyzePercent = analyze
        )
    }

    fun applyFormatTemplate(template: PaperFormatTemplate) {
        formatTemplate.value = template
        when (template) {
            PaperFormatTemplate.QUIZ -> {
                timeAllowed.value = "30 Mins"
                typeConfigs.value = mapOf(
                    QuestionType.MCQS to TypeConfig(selected = true, count = 10, marksPerQuestion = 1),
                    QuestionType.FILL_BLANKS to TypeConfig(selected = true, count = 5, marksPerQuestion = 1),
                    QuestionType.TRUE_FALSE to TypeConfig(selected = true, count = 5, marksPerQuestion = 1),
                    QuestionType.SHORT_QUESTIONS to TypeConfig(selected = false, count = 0, marksPerQuestion = 2),
                    QuestionType.LONG_QUESTIONS to TypeConfig(selected = false, count = 0, marksPerQuestion = 5),
                    QuestionType.MATCH_COLUMNS to TypeConfig(selected = false, count = 0, marksPerQuestion = 2)
                )
            }
            PaperFormatTemplate.MIDTERM -> {
                timeAllowed.value = "1 Hour 30 Mins"
                typeConfigs.value = mapOf(
                    QuestionType.MCQS to TypeConfig(selected = true, count = 10, marksPerQuestion = 1),
                    QuestionType.SHORT_QUESTIONS to TypeConfig(selected = true, count = 5, marksPerQuestion = 4),
                    QuestionType.LONG_QUESTIONS to TypeConfig(selected = true, count = 2, marksPerQuestion = 10),
                    QuestionType.FILL_BLANKS to TypeConfig(selected = false, count = 0, marksPerQuestion = 1),
                    QuestionType.TRUE_FALSE to TypeConfig(selected = false, count = 0, marksPerQuestion = 1),
                    QuestionType.MATCH_COLUMNS to TypeConfig(selected = false, count = 0, marksPerQuestion = 2)
                )
            }
            PaperFormatTemplate.FINAL_EXAM -> {
                timeAllowed.value = "2 Hours 30 Mins"
                typeConfigs.value = mapOf(
                    QuestionType.MCQS to TypeConfig(selected = true, count = 15, marksPerQuestion = 1),
                    QuestionType.SHORT_QUESTIONS to TypeConfig(selected = true, count = 8, marksPerQuestion = 3),
                    QuestionType.LONG_QUESTIONS to TypeConfig(selected = true, count = 3, marksPerQuestion = 7),
                    QuestionType.MATCH_COLUMNS to TypeConfig(selected = true, count = 1, marksPerQuestion = 5),
                    QuestionType.FILL_BLANKS to TypeConfig(selected = false, count = 0, marksPerQuestion = 1),
                    QuestionType.TRUE_FALSE to TypeConfig(selected = false, count = 0, marksPerQuestion = 1)
                )
            }
            PaperFormatTemplate.PAKISTANI_BOARD -> {
                timeAllowed.value = "3 Hours"
                typeConfigs.value = mapOf(
                    QuestionType.MCQS to TypeConfig(selected = true, count = 12, marksPerQuestion = 1),
                    QuestionType.SHORT_QUESTIONS to TypeConfig(selected = true, count = 8, marksPerQuestion = 3),
                    QuestionType.LONG_QUESTIONS to TypeConfig(selected = true, count = 3, marksPerQuestion = 8),
                    QuestionType.FILL_BLANKS to TypeConfig(selected = false, count = 0, marksPerQuestion = 1),
                    QuestionType.TRUE_FALSE to TypeConfig(selected = false, count = 0, marksPerQuestion = 1),
                    QuestionType.MATCH_COLUMNS to TypeConfig(selected = false, count = 0, marksPerQuestion = 2)
                )
            }
            PaperFormatTemplate.STANDARD -> {
                // Keep default configuration
            }
        }
    }

    /**
     * B7: Creates Multiple Sets (e.g., Set A, Set B, Set C) by shuffling questions and MCQ options,
     * saving the generated sets to the library and loading the requested set into preview.
     */
    fun createMultipleSets(context: Context, setLabels: List<String> = listOf("Set A", "Set B", "Set C")) {
        val base = currentPaper.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val createdSets = mutableListOf<QuestionPaperData>()
            setLabels.forEachIndexed { idx, label ->
                val variant = com.example.utils.MultipleSetsGenerator.generateSetVariant(
                    basePaper = base,
                    setLabel = label,
                    seed = System.currentTimeMillis() + (idx * 1000)
                )
                repository.savePaper(variant)
                createdSets.add(variant)
            }

            withContext(Dispatchers.Main) {
                // Load Set A into active preview
                createdSets.firstOrNull()?.let { loadPaper(it) }
                Toast.makeText(context, "Generated and saved ${setLabels.joinToString(", ")} to Library!", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun deleteSavedPaper(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deletePaper(id)
            if (currentPaper.value?.id == id) {
                currentPaper.value = null
            }
        }
    }

    fun loadPaper(paper: QuestionPaperData) {
        currentPaper.value = paper
        headerCustomization.value = paper.headerCustomization
        generationState.value = GenerationState.Success(paper)
    }

    /**
     * Updates paper in memory and saves/persists it to Room DB.
     */
    fun saveOrUpdatePaper(paper: QuestionPaperData) {
        currentPaper.value = paper
        headerCustomization.value = paper.headerCustomization
        generationState.value = GenerationState.Success(paper)
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePaper(paper)
        }
    }

    /**
     * B9: Restores papers from a JSON string into the database.
     */
    fun restorePapersFromJson(json: String, context: Context): Boolean {
        return try {
            val listType = com.squareup.moshi.Types.newParameterizedType(List::class.java, QuestionPaperData::class.java)
            val adapter = com.example.data.api.AppMoshi.moshi.adapter<List<QuestionPaperData>>(listType)
            val parsedList = adapter.fromJson(json.trim())
            if (!parsedList.isNullOrEmpty()) {
                viewModelScope.launch(Dispatchers.IO) {
                    parsedList.forEach { repository.savePaper(it) }
                }
                Toast.makeText(context, "Successfully restored ${parsedList.size} paper(s) to library!", Toast.LENGTH_SHORT).show()
                true
            } else {
                Toast.makeText(context, "No valid papers found in JSON.", Toast.LENGTH_SHORT).show()
                false
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to restore: ${e.message}", Toast.LENGTH_LONG).show()
            false
        }
    }
}
