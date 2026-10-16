package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ExportCopyType
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionPaperData
import com.example.ui.GenerationState
import com.example.ui.QuestionPaperViewModel
import com.example.ui.theme.AcademicBlue
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.LightBorder

@Composable
fun PaperPreviewScreen(
    viewModel: QuestionPaperViewModel,
    onEditConfigClicked: () -> Unit,
    onPracticeQuiz: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val generationState by viewModel.generationState.collectAsState()
    val paper by viewModel.currentPaper.collectAsState()
    var isAnswerKeyVisible by remember { mutableStateOf(false) }

    // Dialogs
    var showRegenerateDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    // State for Question Editing (B1)
    var editingSectionIndex by remember { mutableStateOf<Int?>(null) }
    var editingQuestionIndex by remember { mutableStateOf<Int?>(null) }
    var editingQuestionItem by remember { mutableStateOf<QuestionItem?>(null) }
    var editingAnswerText by remember { mutableStateOf("") }
    var editingExplanation by remember { mutableStateOf("") }

    // State for Adding Manual Question (B1)
    var addQuestionSectionIndex by remember { mutableStateOf<Int?>(null) }

    // Dialog for A5: Replace vs Save As New
    if (showRegenerateDialog) {
        AlertDialog(
            onDismissRequest = { showRegenerateDialog = false },
            title = { Text("Regenerate Question Paper") },
            text = { Text("Would you like to replace this paper or save the regenerated paper as a new copy in your library?") },
            confirmButton = {
                Button(
                    onClick = {
                        showRegenerateDialog = false
                        viewModel.regenerate(replaceExisting = true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                ) {
                    Text("Replace Current")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showRegenerateDialog = false
                        viewModel.regenerate(replaceExisting = false)
                    }
                ) {
                    Text("Save as New")
                }
            }
        )
    }

    // Dialog for B2: Export Options (PDF, DOCX, Share, Print, Copies)
    if (showExportDialog) {
        ExportOptionsDialog(
            onDismiss = { showExportDialog = false },
            onExportPdf = { copyType, isShare ->
                showExportDialog = false
                viewModel.exportPdf(context, copyType, isShare)
            },
            onExportDocx = { copyType, isShare ->
                showExportDialog = false
                viewModel.exportDocx(context, copyType, isShare)
            },
            onPrint = { copyType ->
                showExportDialog = false
                viewModel.printCurrentPaper(context, copyType)
            }
        )
    }

    // Dialog for B1: Edit Question
    if (editingQuestionItem != null && editingSectionIndex != null && editingQuestionIndex != null) {
        EditQuestionDialog(
            question = editingQuestionItem!!,
            initialAnswerText = editingAnswerText,
            initialExplanation = editingExplanation,
            onDismiss = {
                editingQuestionItem = null
                editingSectionIndex = null
                editingQuestionIndex = null
            },
            onSave = { updatedQ, ansText, expText ->
                viewModel.updateQuestion(
                    sectionIndex = editingSectionIndex!!,
                    questionIndex = editingQuestionIndex!!,
                    updatedQuestion = updatedQ,
                    updatedAnswerText = ansText,
                    updatedExplanation = expText
                )
                editingQuestionItem = null
                editingSectionIndex = null
                editingQuestionIndex = null
            }
        )
    }

    // Dialog for B1: Add Manual Question
    if (addQuestionSectionIndex != null) {
        AddManualQuestionDialog(
            sectionTitle = paper?.sections?.getOrNull(addQuestionSectionIndex!!)?.sectionTitle ?: "Section",
            onDismiss = { addQuestionSectionIndex = null },
            onAdd = { qText, marks, options, ansText, exp ->
                viewModel.addManualQuestion(
                    sectionIndex = addQuestionSectionIndex!!,
                    questionText = qText,
                    marks = marks,
                    options = options,
                    answerText = ansText,
                    explanation = exp
                )
                addQuestionSectionIndex = null
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (val state = generationState) {
            is GenerationState.Error -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Generation Error",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onEditConfigClicked,
                                colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                            ) {
                                Text("Back to Configuration")
                            }
                        }
                    }
                }
            }

            GenerationState.Idle -> {
                if (paper != null) {
                    ExamPaperContentView(
                        paper = paper!!,
                        viewModel = viewModel,
                        isAnswerKeyVisible = isAnswerKeyVisible,
                        onToggleAnswerKey = { isAnswerKeyVisible = !isAnswerKeyVisible },
                        onOpenExportDialog = { showExportDialog = true },
                        onCopyClipboard = { viewModel.copyPaperToClipboard(context) },
                        onRegenerate = { showRegenerateDialog = true },
                        onEditQuestion = { secIdx, qIdx, q ->
                            editingSectionIndex = secIdx
                            editingQuestionIndex = qIdx
                            editingQuestionItem = q
                            // Retrieve existing answer key item
                            val akItem = paper?.answerKey?.getOrNull(secIdx)?.items?.firstOrNull { it.questionNumber == q.number }
                            editingAnswerText = akItem?.answerText ?: ""
                            editingExplanation = akItem?.explanation ?: ""
                        },
                        onDeleteQuestion = { secIdx, qIdx ->
                            viewModel.deleteQuestion(secIdx, qIdx)
                        },
                        onAddManualQuestion = { secIdx ->
                            addQuestionSectionIndex = secIdx
                        },
                        onPracticeQuiz = onPracticeQuiz,
                        scrollState = scrollState
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No question paper generated yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onEditConfigClicked,
                                colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                            ) {
                                Text("Create Question Paper")
                            }
                        }
                    }
                }
            }

            is GenerationState.Success -> {
                ExamPaperContentView(
                    paper = state.paper,
                    viewModel = viewModel,
                    isAnswerKeyVisible = isAnswerKeyVisible,
                    onToggleAnswerKey = { isAnswerKeyVisible = !isAnswerKeyVisible },
                    onOpenExportDialog = { showExportDialog = true },
                    onCopyClipboard = { viewModel.copyPaperToClipboard(context) },
                    onRegenerate = { showRegenerateDialog = true },
                    onEditQuestion = { secIdx, qIdx, q ->
                        editingSectionIndex = secIdx
                        editingQuestionIndex = qIdx
                        editingQuestionItem = q
                        val akItem = state.paper.answerKey.getOrNull(secIdx)?.items?.firstOrNull { it.questionNumber == q.number }
                        editingAnswerText = akItem?.answerText ?: ""
                        editingExplanation = akItem?.explanation ?: ""
                    },
                    onDeleteQuestion = { secIdx, qIdx ->
                        viewModel.deleteQuestion(secIdx, qIdx)
                    },
                    onAddManualQuestion = { secIdx ->
                        addQuestionSectionIndex = secIdx
                    },
                    onPracticeQuiz = onPracticeQuiz,
                    scrollState = scrollState
                )
            }

            is GenerationState.Loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = "Generating paper...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ExamPaperContentView(
    paper: QuestionPaperData,
    viewModel: QuestionPaperViewModel,
    isAnswerKeyVisible: Boolean,
    onToggleAnswerKey: () -> Unit,
    onOpenExportDialog: () -> Unit,
    onCopyClipboard: () -> Unit,
    onRegenerate: () -> Unit,
    onEditQuestion: (Int, Int, QuestionItem) -> Unit,
    onDeleteQuestion: (Int, Int) -> Unit,
    onAddManualQuestion: (Int) -> Unit,
    onPracticeQuiz: () -> Unit,
    scrollState: androidx.compose.foundation.ScrollState
) {
    val context = LocalContext.current
    val isUrdu = paper.language.equals("Urdu", ignoreCase = true) ||
            paper.language.contains("اردو", ignoreCase = true)

    val urduFontFamily = remember {
        try {
            FontFamily(Font(R.font.noto_nastaliq_urdu))
        } catch (e: Exception) {
            FontFamily.Default
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        // --- TOP TOOLBAR ACTIONS (B2: Export Dialog Trigger) ---
        Surface(
            tonalElevation = 3.dp,
            shadowElevation = 2.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenExportDialog,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 2.dp)
                        .testTag("export_options_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = "Export", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Export", fontSize = 11.sp, maxLines = 1)
                }

                Button(
                    onClick = onPracticeQuiz,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberAccent),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .testTag("practice_quiz_button")
                ) {
                    Icon(Icons.Default.Quiz, contentDescription = "Practice", modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Practice", fontSize = 11.sp, color = Color.White, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onCopyClipboard,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .padding(horizontal = 2.dp)
                        .testTag("copy_paper_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Copy", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = { viewModel.createMultipleSets(context) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.85f)
                        .padding(horizontal = 2.dp)
                        .testTag("multiple_sets_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "Sets", modifier = Modifier.size(14.dp), tint = AcademicBlue)
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Sets", fontSize = 11.sp, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onRegenerate,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .padding(start = 2.dp)
                        .testTag("regenerate_paper_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Regenerate", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Retry", fontSize = 11.sp)
                }
            }
        }

        // --- EXAM PAPER DISPLAY CANVAS (A2: RTL wrapped for Urdu) ---
        CompositionLocalProvider(
            LocalLayoutDirection provides (if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Paper Outer Frame
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 1.dp, color = LightBorder, shape = RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {

                        // --- EXAM HEADER (B3 customisation applied) ---
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .border(width = 1.dp, color = LightBorder, shape = RoundedCornerShape(8.dp))
                                .padding(16.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = paper.institutionName.uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = if (isUrdu) urduFontFamily else null,
                                    fontWeight = FontWeight.Bold,
                                    color = AcademicBlue,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = paper.subjectTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = if (isUrdu) urduFontFamily else null,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = LightBorder)
                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isUrdu) "وقت: ${paper.timeAllowed}" else "Time: ${paper.timeAllowed}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = if (isUrdu) urduFontFamily else null,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = if (isUrdu) "کل نمبر: ${paper.totalMarks}" else "Total Marks: ${paper.totalMarks}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = if (isUrdu) urduFontFamily else null,
                                        fontWeight = FontWeight.Bold,
                                        color = AcademicBlue
                                    )
                                }

                                // B3: Candidate Info Line
                                if (paper.headerCustomization.candidateInfoLine.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.White,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, LightBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = paper.headerCustomization.candidateInfoLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // --- GENERAL INSTRUCTIONS ---
                        if (paper.instructions.isNotEmpty()) {
                            Text(
                                text = if (isUrdu) "عمومی ہدایات:" else "General Instructions:",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = if (isUrdu) urduFontFamily else null,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            paper.instructions.forEach { inst ->
                                Text(
                                    text = if (isUrdu) "$inst •" else "• $inst",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = if (isUrdu) urduFontFamily else null,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        // --- EXAM SECTIONS (B1: Edit, Delete, Add, Reorder) ---
                        paper.sections.forEachIndexed { sectionIndex, section ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AcademicBlue.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = section.sectionTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = if (isUrdu) urduFontFamily else null,
                                            fontWeight = FontWeight.Bold,
                                            color = AcademicBlue
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (isUrdu) "[${section.totalSectionMarks} نمبر]" else "[${section.totalSectionMarks} Marks]",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = if (isUrdu) urduFontFamily else null,
                                            fontWeight = FontWeight.Bold,
                                            color = AcademicBlue
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        // Section reorder arrows
                                        if (sectionIndex > 0) {
                                            IconButton(
                                                onClick = { viewModel.reorderSections(sectionIndex, sectionIndex - 1) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Up", tint = AcademicBlue)
                                            }
                                        }
                                        if (sectionIndex < paper.sections.size - 1) {
                                            IconButton(
                                                onClick = { viewModel.reorderSections(sectionIndex, sectionIndex + 1) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Down", tint = AcademicBlue)
                                            }
                                        }
                                    }
                                }
                            }

                            if (section.instructions.isNotBlank()) {
                                Text(
                                    text = if (isUrdu) "نوٹ: ${section.instructions}" else "Note: ${section.instructions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = if (isUrdu) urduFontFamily else null,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                )
                            }

                            // Word Bank Box
                            if (!section.wordBank.isNullOrEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AmberAccent.copy(alpha = 0.12f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberAccent.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (isUrdu) "الفاظ کی فہرست:" else "WORD BANK:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = if (isUrdu) urduFontFamily else null,
                                            fontWeight = FontWeight.Bold,
                                            color = AmberAccent
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = section.wordBank.joinToString(if (isUrdu) "   ،   " else "   •   "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = if (isUrdu) urduFontFamily else null,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            // Questions List with Edit/Delete/Regenerate/Reorder (B1)
                            section.questions.forEachIndexed { questionIndex, question ->
                                Card(
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            val qPrefix = if (isUrdu) "سوال ${question.number}۔ " else "Q${question.number}. "
                                            Text(
                                                text = "$qPrefix${question.questionText}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontFamily = if (isUrdu) urduFontFamily else null,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                             Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = AcademicBlue.copy(alpha = 0.1f)
                                            ) {
                                                Text(
                                                    text = if (isUrdu) "[${question.marks} نمبر]" else "[${question.marks} Marks]",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = if (isUrdu) urduFontFamily else null,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AcademicBlue,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        // B5: Cognitive Level (Bloom's Taxonomy) Tag
                                        if (!question.bloomsLevel.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                            ) {
                                                Text(
                                                    text = "Cognitive Level: ${question.bloomsLevel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        // MCQ Options
                                        if (!question.options.isNullOrEmpty()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(start = 12.dp)
                                            ) {
                                                question.options.forEach { opt ->
                                                    Text(
                                                        text = opt,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontFamily = if (isUrdu) urduFontFamily else null,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }

                                        // Match Columns
                                        if (!question.columnA.isNullOrEmpty() && !question.columnB.isNullOrEmpty()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color.White, RoundedCornerShape(6.dp))
                                                    .border(1.dp, LightBorder, RoundedCornerShape(6.dp))
                                                    .padding(8.dp)
                                            ) {
                                                val maxRows = maxOf(question.columnA.size, question.columnB.size)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (isUrdu) "کالم الف" else "Column A",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        fontFamily = if (isUrdu) urduFontFamily else null
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    for (r in 0 until maxRows) {
                                                        Text(
                                                            text = question.columnA.getOrNull(r) ?: "",
                                                            fontSize = 11.sp,
                                                            fontFamily = if (isUrdu) urduFontFamily else null
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (isUrdu) "کالم ب" else "Column B",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        fontFamily = if (isUrdu) urduFontFamily else null
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    for (r in 0 until maxRows) {
                                                        Text(
                                                            text = question.columnB.getOrNull(r) ?: "",
                                                            fontSize = 11.sp,
                                                            fontFamily = if (isUrdu) urduFontFamily else null
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // B1: Per-question action toolbar (Edit, Regenerate only this, Delete, Reorder)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        HorizontalDivider(color = LightBorder.copy(alpha = 0.5f))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.End,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            // Reorder Up
                                            if (questionIndex > 0) {
                                                IconButton(
                                                    onClick = { viewModel.reorderQuestions(sectionIndex, questionIndex, questionIndex - 1) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Up", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            // Reorder Down
                                            if (questionIndex < section.questions.size - 1) {
                                                IconButton(
                                                    onClick = { viewModel.reorderQuestions(sectionIndex, questionIndex, questionIndex + 1) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Down", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            // Regenerate only this question
                                            IconButton(
                                                onClick = { viewModel.regenerateSingleQuestion(context, sectionIndex, questionIndex) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.AutoAwesome, contentDescription = "Regenerate only this question", tint = AcademicBlue, modifier = Modifier.size(16.dp))
                                            }
                                            // Edit question
                                            IconButton(
                                                onClick = { onEditQuestion(sectionIndex, questionIndex, question) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit question", tint = AcademicBlue, modifier = Modifier.size(16.dp))
                                            }
                                            // Delete question
                                            IconButton(
                                                onClick = { onDeleteQuestion(sectionIndex, questionIndex) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete question", tint = Color.Red.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            // Button to Add Manual Question to this section (B1)
                            OutlinedButton(
                                onClick = { onAddManualQuestion(sectionIndex) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Question to ${section.sectionLetter}", fontSize = 12.sp)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }

                // --- ANSWER KEY SECTION ---
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 1.dp, color = LightBorder, shape = RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleAnswerKey() }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = AmberAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isUrdu) "جوابات اور حل" else "Answer Key & Solutions",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = if (isUrdu) urduFontFamily else null,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Icon(
                                imageVector = if (isAnswerKeyVisible) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Key"
                            )
                        }

                        AnimatedVisibility(
                            visible = isAnswerKeyVisible,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                paper.answerKey.forEach { akSec ->
                                    Text(
                                        text = akSec.sectionTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = if (isUrdu) urduFontFamily else null,
                                        fontWeight = FontWeight.Bold,
                                        color = AcademicBlue
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))

                                    akSec.items.forEach { item ->
                                        Column(modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)) {
                                            val qPrefix = if (isUrdu) "سوال ${item.questionNumber}: " else "Q${item.questionNumber}: "
                                            Text(
                                                text = "$qPrefix${item.answerText}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontFamily = if (isUrdu) urduFontFamily else null,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (!item.explanation.isNullOrBlank()) {
                                                val expPrefix = if (isUrdu) "وضاحت: " else "Explanation: "
                                                Text(
                                                    text = "$expPrefix${item.explanation}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontFamily = if (isUrdu) urduFontFamily else null,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

/**
 * B2: Export Options Dialog with Student Copy, Teacher Copy, Answer Key Only, DOCX, Share & Print
 */
@Composable
fun ExportOptionsDialog(
    onDismiss: () -> Unit,
    onExportPdf: (ExportCopyType, Boolean) -> Unit,
    onExportDocx: (ExportCopyType, Boolean) -> Unit,
    onPrint: (ExportCopyType) -> Unit
) {
    var selectedCopyType by remember { mutableStateOf(ExportCopyType.TEACHER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export & Share Exam Paper", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Select Document Copy Type:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                // Select Copy Type
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExportCopyType.values().forEach { copyType ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selectedCopyType == copyType) AcademicBlue.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selectedCopyType == copyType) AcademicBlue else LightBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCopyType = copyType }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                if (selectedCopyType == copyType) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = AcademicBlue, modifier = Modifier.size(18.dp))
                                } else {
                                    Spacer(modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = copyType.displayName,
                                    fontWeight = if (selectedCopyType == copyType) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Export Options:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                // Action buttons grid
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onExportPdf(selectedCopyType, false) },
                            colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open PDF", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onExportDocx(selectedCopyType, false) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open DOCX", fontSize = 12.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onExportPdf(selectedCopyType, true) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share PDF", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onExportDocx(selectedCopyType, true) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share DOCX", fontSize = 12.sp)
                        }
                    }

                    Button(
                        onClick = { onPrint(selectedCopyType) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print Document", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

/**
 * B1: Edit Question Dialog
 */
@Composable
fun EditQuestionDialog(
    question: QuestionItem,
    initialAnswerText: String,
    initialExplanation: String,
    onDismiss: () -> Unit,
    onSave: (QuestionItem, String, String) -> Unit
) {
    var text by remember { mutableStateOf(question.questionText) }
    var marks by remember { mutableStateOf(question.marks.toString()) }
    var answerText by remember { mutableStateOf(initialAnswerText) }
    var explanation by remember { mutableStateOf(initialExplanation) }

    // Options for MCQs
    var optA by remember { mutableStateOf(question.options?.getOrNull(0) ?: "A) ") }
    var optB by remember { mutableStateOf(question.options?.getOrNull(1) ?: "B) ") }
    var optC by remember { mutableStateOf(question.options?.getOrNull(2) ?: "C) ") }
    var optD by remember { mutableStateOf(question.options?.getOrNull(3) ?: "D) ") }

    val hasOptions = question.options != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Question ${question.number}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Question Text") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = marks,
                    onValueChange = { marks = it.filter { c -> c.isDigit() } },
                    label = { Text("Marks") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                if (hasOptions) {
                    Text("Options (MCQs):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") }, modifier = Modifier.fillMaxWidth())
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = answerText,
                    onValueChange = { answerText = it },
                    label = { Text("Answer Key Entry") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text("Explanation (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updatedOpts = if (hasOptions) listOf(optA, optB, optC, optD) else null
                    val updatedQ = question.copy(
                        questionText = text.trim(),
                        marks = marks.toIntOrNull()?.coerceAtLeast(1) ?: question.marks,
                        options = updatedOpts
                    )
                    onSave(updatedQ, answerText.trim(), explanation.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * B1: Add Manual Question Dialog
 */
@Composable
fun AddManualQuestionDialog(
    sectionTitle: String,
    onDismiss: () -> Unit,
    onAdd: (String, Int, List<String>?, String, String?) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var marks by remember { mutableStateOf("1") }
    var answerText by remember { mutableStateOf("") }
    var explanation by remember { mutableStateOf("") }
    var isMcq by remember { mutableStateOf(false) }

    var optA by remember { mutableStateOf("A) ") }
    var optB by remember { mutableStateOf("B) ") }
    var optC by remember { mutableStateOf("C) ") }
    var optD by remember { mutableStateOf("D) ") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Question to $sectionTitle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Question Text") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = marks,
                    onValueChange = { marks = it.filter { c -> c.isDigit() } },
                    label = { Text("Marks") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(
                        checked = isMcq,
                        onCheckedChange = { isMcq = it }
                    )
                    Text("This is a Multiple Choice question with 4 options", fontSize = 12.sp)
                }

                if (isMcq) {
                    OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") }, modifier = Modifier.fillMaxWidth())
                }

                OutlinedTextField(
                    value = answerText,
                    onValueChange = { answerText = it },
                    label = { Text("Correct Answer") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text("Explanation (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        val opts = if (isMcq) listOf(optA, optB, optC, optD) else null
                        onAdd(
                            text.trim(),
                            marks.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            opts,
                            answerText.trim(),
                            explanation.trim().ifBlank { null }
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
            ) {
                Text("Add Question")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
