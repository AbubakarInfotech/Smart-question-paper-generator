package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.example.R
import com.example.data.model.BloomsTaxonomyBalance
import com.example.data.model.DifficultyLevel
import com.example.data.model.ExamLanguage
import com.example.data.model.PaperFormatTemplate
import com.example.data.model.QuestionType
import com.example.data.model.TopicWeight
import com.example.ui.InputMode
import com.example.ui.QuestionPaperViewModel
import com.example.ui.theme.AcademicBlue
import com.example.ui.theme.AcademicBlueVariant
import com.example.ui.theme.AmberAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputConfigScreen(
    viewModel: QuestionPaperViewModel,
    onGenerateClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val inputMode by viewModel.inputMode.collectAsState()
    val inputText by viewModel.inputText.collectAsState()

    val selectedFileName by viewModel.selectedFileName.collectAsState()
    val filePreviewSnippet by viewModel.filePreviewSnippet.collectAsState()
    val fileCharCount by viewModel.fileCharCount.collectAsState()
    val fileNoticeMessage by viewModel.fileNoticeMessage.collectAsState()
    val isImageOrScannedDoc by viewModel.isImageOrScannedDoc.collectAsState()

    val typeConfigs by viewModel.typeConfigs.collectAsState()
    val difficulty by viewModel.difficulty.collectAsState()
    val language by viewModel.language.collectAsState()
    val includeWordBank by viewModel.includeWordBank.collectAsState()

    val institutionName by viewModel.institutionName.collectAsState()
    val subjectTitle by viewModel.subjectTitle.collectAsState()
    val timeAllowed by viewModel.timeAllowed.collectAsState()
    val headerCustomization by viewModel.headerCustomization.collectAsState()
    val customApiKey by viewModel.customApiKey.collectAsState()

    val formatTemplate by viewModel.formatTemplate.collectAsState()
    val topics by viewModel.topics.collectAsState()
    val bloomsBalance by viewModel.bloomsBalance.collectAsState()

    var isExamInfoExpanded by remember { mutableStateOf(false) }
    var isApiKeyExpanded by remember { mutableStateOf(false) }
    var isTopicsExpanded by remember { mutableStateOf(false) }
    var isBloomsExpanded by remember { mutableStateOf(false) }
    var newTopicNameInput by remember { mutableStateOf("") }

    // A1: Use OpenDocument with explicit MIME list
    val allowedMimeTypes = remember {
        arrayOf(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "text/plain",
            "text/markdown",
            "image/jpeg",
            "image/png",
            "image/webp"
        )
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.setFileUri(context, it) }
    }

    val totalCalculatedMarks = typeConfigs.entries.sumOf { (_, config) ->
        if (config.selected) config.count * config.marksPerQuestion else 0
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- HERO BANNER ---
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = AcademicBlue),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(AcademicBlue, AcademicBlueVariant)
                        )
                    )
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier
                            .size(48.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.app_logo_1784811471324),
                            contentDescription = "App Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    Column {
                        Text(
                            text = "Smart Exam Generator",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Generate syllabus-aligned exam papers with answer keys",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // --- SECTION 1: SOURCE MATERIAL INPUT ---
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "1. Source Study Material",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { viewModel.loadSampleChapterText() },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("load_sample_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Sample",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Try Sample Text", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Input Mode Toggle Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(4.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (inputMode == InputMode.PASTE_TEXT) AcademicBlue else Color.Transparent
                            )
                            .clickable { viewModel.inputMode.value = InputMode.PASTE_TEXT }
                            .padding(vertical = 10.dp)
                    ) {
                        Text(
                            text = "Paste Text",
                            fontWeight = FontWeight.SemiBold,
                            color = if (inputMode == InputMode.PASTE_TEXT) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (inputMode == InputMode.FILE_UPLOAD) AcademicBlue else Color.Transparent
                            )
                            .clickable { viewModel.inputMode.value = InputMode.FILE_UPLOAD }
                            .padding(vertical = 10.dp)
                    ) {
                        Text(
                            text = "Upload Document",
                            fontWeight = FontWeight.SemiBold,
                            color = if (inputMode == InputMode.FILE_UPLOAD) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (inputMode == InputMode.PASTE_TEXT) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { viewModel.inputText.value = it },
                        placeholder = { Text("Paste chapter text, summary, syllabus notes, or lesson content here...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .testTag("material_text_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Character count: ${inputText.length}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    // FILE UPLOAD VIEW
                    if (selectedFileName == null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { filePickerLauncher.launch(allowedMimeTypes) }
                                .padding(24.dp)
                                .testTag("file_picker_area")
                        ) {
                            Icon(
                                imageVector = Icons.Default.UploadFile,
                                contentDescription = "Upload Document",
                                tint = AcademicBlue,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Choose PDF, DOCX, TXT, or Image",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Max file size: 10 MB. Scanned docs and images supported via OCR.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        // Extracted Preview Card (A1)
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.UploadFile,
                                            contentDescription = null,
                                            tint = AcademicBlue
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = selectedFileName ?: "",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = if (isImageOrScannedDoc) "Scanned/Image Document (OCR Mode)" else "$fileCharCount characters extracted",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.clearFileUpload() }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Remove file")
                                    }
                                }

                                if (fileNoticeMessage != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = fileNoticeMessage ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AmberAccent
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider()
                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = "Extracted Preview (First ~500 chars):",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = filePreviewSnippet.ifBlank { "[Document content loaded]" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 6
                                )

                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { filePickerLauncher.launch(allowedMimeTypes) },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Change Document", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- SECTION 2: EXAM DETAILS (EXPANDABLE) ---
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExamInfoExpanded = !isExamInfoExpanded }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = "Exam Header",
                            tint = AcademicBlue
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Exam Header Info",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$institutionName | $subjectTitle",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (isExamInfoExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle Expand"
                    )
                }

                AnimatedVisibility(visible = isExamInfoExpanded) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        OutlinedTextField(
                            value = institutionName,
                            onValueChange = { viewModel.institutionName.value = it },
                            label = { Text("Institution / Board Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = subjectTitle,
                            onValueChange = { viewModel.subjectTitle.value = it },
                            label = { Text("Subject / Chapter Title") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = timeAllowed,
                            onValueChange = { viewModel.timeAllowed.value = it },
                            label = { Text("Time Allowed") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            text = "Paper Layout & Candidate Info (B3):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AcademicBlue
                        )

                        OutlinedTextField(
                            value = headerCustomization.candidateInfoLine,
                            onValueChange = {
                                viewModel.updateHeaderCustomization(headerCustomization.copy(candidateInfoLine = it))
                            },
                            label = { Text("Candidate Info Line (Name/Roll No)") },
                            placeholder = { Text("Name: ______  Roll No: ______  Class: ______  Date: ______") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = headerCustomization.footerText,
                            onValueChange = {
                                viewModel.updateHeaderCustomization(headerCustomization.copy(footerText = it))
                            },
                            label = { Text("Page Footer Text") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Include Page Numbers (Page X of Y)", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = headerCustomization.showPageNumbers,
                                onCheckedChange = {
                                    viewModel.updateHeaderCustomization(headerCustomization.copy(showPageNumbers = it))
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = AcademicBlue)
                            )
                        }
                    }
                }
            }
        }

        // --- SECTION 3: QUESTION TYPES & COUNTS ---
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "2. Question Types & Quantity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberAccent.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "Total Marks: $totalCalculatedMarks",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = AmberAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                QuestionType.values().forEach { type ->
                    val config = typeConfigs[type] ?: com.example.data.model.TypeConfig()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (config.selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                                else Color.Transparent
                            )
                            .padding(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = config.selected,
                                onCheckedChange = { viewModel.toggleTypeSelection(type) },
                                colors = CheckboxDefaults.colors(checkedColor = AcademicBlue)
                            )
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (config.selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.toggleTypeSelection(type) }
                            )
                        }

                        if (config.selected) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 48.dp, end = 8.dp, bottom = 4.dp)
                            ) {
                                OutlinedTextField(
                                    value = config.count.toString(),
                                    onValueChange = { input ->
                                        val num = input.filter { char -> char.isDigit() }.toIntOrNull() ?: 1
                                        viewModel.updateTypeCount(type, num)
                                    },
                                    label = { Text("Questions") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )

                                OutlinedTextField(
                                    value = config.marksPerQuestion.toString(),
                                    onValueChange = { input ->
                                        val num = input.filter { char -> char.isDigit() }.toIntOrNull() ?: 1
                                        viewModel.updateTypeMarks(type, num)
                                    },
                                    label = { Text("Marks Each") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                }
            }
        }

        // --- SECTION 4: DIFFICULTY & LANGUAGE ---
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "3. Exam Configuration",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Language Choice (English / Urdu)
                Text(text = "Language:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExamLanguage.values().forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { viewModel.language.value = lang },
                            label = { Text(lang.displayName) },
                            leadingIcon = if (language == lang) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AcademicBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Difficulty Level
                Text(text = "Difficulty Level:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DifficultyLevel.values().forEach { level ->
                        FilterChip(
                            selected = difficulty == level,
                            onClick = { viewModel.difficulty.value = level },
                            label = { Text(level.displayName, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AcademicBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Word Bank Toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Include Word Bank for Blanks",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Provides candidate words list at section end",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = includeWordBank,
                        onCheckedChange = { viewModel.includeWordBank.value = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = AcademicBlue)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(14.dp))

                // B6: Paper Format Templates
                Text(
                    text = "Exam Template / Format (B6):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaperFormatTemplate.values().forEach { template ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (formatTemplate == template) AcademicBlue.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (formatTemplate == template) AcademicBlue else Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.applyFormatTemplate(template) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                if (formatTemplate == template) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = AcademicBlue, modifier = Modifier.size(16.dp))
                                } else {
                                    Spacer(modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(template.displayName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(template.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(14.dp))

                // B4: Topic / Chapter Control (Expandable)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isTopicsExpanded = !isTopicsExpanded }
                ) {
                    Column {
                        Text(
                            text = "Topic / Chapter Control (B4)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (topics.isEmpty()) "No custom topics (Questions from full source)" else "${topics.count { it.selected }} active topics",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (isTopicsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle"
                    )
                }

                AnimatedVisibility(visible = isTopicsExpanded) {
                    Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = newTopicNameInput,
                                onValueChange = { newTopicNameInput = it },
                                placeholder = { Text("e.g. Newton's Laws, Photosynthesis") },
                                label = { Text("Add Focus Topic") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newTopicNameInput.isNotBlank()) {
                                        viewModel.addTopic(newTopicNameInput)
                                        newTopicNameInput = ""
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                            ) {
                                Text("Add")
                            }
                        }

                        topics.forEachIndexed { idx, topic ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Checkbox(
                                        checked = topic.selected,
                                        onCheckedChange = { viewModel.toggleTopic(idx) },
                                        colors = CheckboxDefaults.colors(checkedColor = AcademicBlue)
                                    )
                                    Text(topic.topicName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                                IconButton(onClick = { viewModel.removeTopic(idx) }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(14.dp))

                // B5: Bloom's Taxonomy Balance (Expandable)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isBloomsExpanded = !isBloomsExpanded }
                ) {
                    Column {
                        Text(
                            text = "Bloom's Taxonomy Balance (B5)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Remember ${bloomsBalance.rememberPercent}% • Understand ${bloomsBalance.understandPercent}% • Apply ${bloomsBalance.applyPercent}% • Analyze ${bloomsBalance.analyzePercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (isBloomsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle"
                    )
                }

                AnimatedVisibility(visible = isBloomsExpanded) {
                    Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Remember Slider
                        Text("Remember (Recall facts & definitions): ${bloomsBalance.rememberPercent}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = bloomsBalance.rememberPercent.toFloat(),
                            onValueChange = {
                                viewModel.updateBloomsBalance(it.toInt(), bloomsBalance.understandPercent, bloomsBalance.applyPercent, bloomsBalance.analyzePercent)
                            },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(thumbColor = AcademicBlue, activeTrackColor = AcademicBlue)
                        )

                        // Understand Slider
                        Text("Understand (Concepts & explanations): ${bloomsBalance.understandPercent}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = bloomsBalance.understandPercent.toFloat(),
                            onValueChange = {
                                viewModel.updateBloomsBalance(bloomsBalance.rememberPercent, it.toInt(), bloomsBalance.applyPercent, bloomsBalance.analyzePercent)
                            },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(thumbColor = AcademicBlue, activeTrackColor = AcademicBlue)
                        )

                        // Apply Slider
                        Text("Apply (Problem solving & calculation): ${bloomsBalance.applyPercent}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = bloomsBalance.applyPercent.toFloat(),
                            onValueChange = {
                                viewModel.updateBloomsBalance(bloomsBalance.rememberPercent, bloomsBalance.understandPercent, it.toInt(), bloomsBalance.analyzePercent)
                            },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(thumbColor = AcademicBlue, activeTrackColor = AcademicBlue)
                        )

                        // Analyze Slider
                        Text("Analyze (Critical thinking & inference): ${bloomsBalance.analyzePercent}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = bloomsBalance.analyzePercent.toFloat(),
                            onValueChange = {
                                viewModel.updateBloomsBalance(bloomsBalance.rememberPercent, bloomsBalance.understandPercent, bloomsBalance.applyPercent, it.toInt())
                            },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(thumbColor = AcademicBlue, activeTrackColor = AcademicBlue)
                        )
                    }
                }
            }
        }

        // --- SECTION 5: SECURE API KEY (A6) ---
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isApiKeyExpanded = !isApiKeyExpanded }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "API Key",
                            tint = AcademicBlue
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Gemini API Key Settings",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (customApiKey.isNotBlank()) "Encrypted Custom Key configured" else "Using default project key",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (isApiKeyExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle Expand"
                    )
                }

                AnimatedVisibility(visible = isApiKeyExpanded) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        OutlinedTextField(
                            value = customApiKey,
                            onValueChange = { viewModel.customApiKey.value = it },
                            label = { Text("Custom Gemini API Key") },
                            placeholder = { Text("Leave empty to use Secrets key") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = AcademicBlue, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Your key is stored securely using EncryptedSharedPreferences on your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // --- GENERATE ACTION BUTTON ---
        Button(
            onClick = {
                viewModel.generateQuestionPaper()
                onGenerateClicked()
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("generate_paper_button")
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = Color.White
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "GENERATE QUESTION PAPER",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color.White
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
