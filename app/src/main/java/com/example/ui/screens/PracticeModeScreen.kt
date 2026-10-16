package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.QuestionItem
import com.example.ui.QuestionPaperViewModel
import com.example.ui.theme.AcademicBlue
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.LightBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeModeScreen(
    viewModel: QuestionPaperViewModel,
    onBackToPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onBackToPreview()
    }

    val paper by viewModel.currentPaper.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar with back navigation
        TopAppBar(
            title = {
                Text(
                    text = "Interactive Practice Quiz",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            navigationIcon = {
                IconButton(onClick = onBackToPreview) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Exam Paper",
                        tint = Color.White
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = AcademicBlue
            )
        )

        if (paper == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Quiz, contentDescription = null, tint = AcademicBlue, modifier = Modifier.size(48.dp))
                        Text("No Question Paper Loaded", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Please generate a question paper or select one from Saved Papers to take a practice quiz.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onBackToPreview,
                            colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                        ) {
                            Text("Go to Generator")
                        }
                    }
                }
            }
            return
        }

        // Filter questions that are auto-checkable (MCQs, True/False, or Fill-in-the-blanks)
        val checkableQuestions = remember(paper) {
            val list = mutableListOf<Pair<QuestionItem, String>>() // QuestionItem to expected answer
            paper?.sections?.forEachIndexed { secIdx, sec ->
                val akSec = paper?.answerKey?.getOrNull(secIdx)
                sec.questions.forEach { q ->
                    val akItem = akSec?.items?.firstOrNull { it.questionNumber == q.number }
                    val ans = akItem?.answerText ?: ""
                    list.add(Pair(q, ans))
                }
            }
            list
        }

        if (checkableQuestions.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("No Practice Questions Available", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "This paper does not contain structured questions suitable for interactive practice (e.g. only contains essay prompts).",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onBackToPreview,
                            colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                        ) {
                            Text("Back to Exam Paper")
                        }
                    }
                }
            }
            return
        }

        var currentQuestionIndex by remember { mutableIntStateOf(0) }
        var selectedOption by remember { mutableStateOf<String?>(null) }
        var hasSubmittedAnswer by remember { mutableStateOf(false) }
        var score by remember { mutableIntStateOf(0) }
        var isQuizCompleted by remember { mutableStateOf(false) }

        val safeIndex = currentQuestionIndex.coerceIn(0, checkableQuestions.size - 1)
        val (currentQuestion, expectedAnswer) = checkableQuestions[safeIndex]

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Student Practice Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AcademicBlue
                    )
                    Text(
                        text = paper!!.subjectTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AmberAccent.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "Score: $score / ${checkableQuestions.size}",
                        fontWeight = FontWeight.Bold,
                        color = AmberAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Progress bar
            val progress = (safeIndex + 1).toFloat() / checkableQuestions.size.toFloat()
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = AcademicBlue
            )

            if (isQuizCompleted) {
                // Completion Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Quiz, contentDescription = null, tint = AcademicBlue, modifier = Modifier.size(56.dp))
                        Text("Practice Completed!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val percent = ((score.toFloat() / checkableQuestions.size.toFloat()) * 100).toInt()
                        Text("You scored $score out of ${checkableQuestions.size} ($percent%)", fontSize = 16.sp)

                        Button(
                            onClick = {
                                currentQuestionIndex = 0
                                score = 0
                                selectedOption = null
                                hasSubmittedAnswer = false
                                isQuizCompleted = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retake Quiz")
                        }

                        OutlinedButton(onClick = onBackToPreview) {
                            Text("Back to Paper Preview")
                        }
                    }
                }
            } else {
                // Question Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = "Question ${safeIndex + 1} of ${checkableQuestions.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AcademicBlue,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = currentQuestion.questionText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        // Options for MCQs
                        if (!currentQuestion.options.isNullOrEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                currentQuestion.options.forEach { opt ->
                                    val isSelected = selectedOption == opt
                                    val isCorrect = opt.equals(expectedAnswer, ignoreCase = true) ||
                                            expectedAnswer.contains(opt.take(2), ignoreCase = true)

                                    val backgroundColor = when {
                                        hasSubmittedAnswer && isCorrect -> Color(0xFF10B981).copy(alpha = 0.2f)
                                        hasSubmittedAnswer && isSelected && !isCorrect -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                        isSelected -> AcademicBlue.copy(alpha = 0.15f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    }

                                    val borderColor = when {
                                        hasSubmittedAnswer && isCorrect -> Color(0xFF10B981)
                                        hasSubmittedAnswer && isSelected && !isCorrect -> Color(0xFFEF4444)
                                        isSelected -> AcademicBlue
                                        else -> LightBorder
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = backgroundColor,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !hasSubmittedAnswer) {
                                                selectedOption = opt
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            Text(
                                                text = opt,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 14.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (hasSubmittedAnswer && isCorrect) {
                                                Icon(Icons.Default.Check, contentDescription = "Correct", tint = Color(0xFF10B981))
                                            } else if (hasSubmittedAnswer && isSelected && !isCorrect) {
                                                Icon(Icons.Default.Close, contentDescription = "Incorrect", tint = Color(0xFFEF4444))
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Free answer / explanation view
                            Text("Answer: $expectedAnswer", fontWeight = FontWeight.Bold, color = AcademicBlue)
                        }

                        // Explanation Box if submitted
                        AnimatedVisibility(visible = hasSubmittedAnswer) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Correct Answer & Explanation:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AcademicBlue)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(expectedAnswer, fontSize = 13.sp)
                                }
                            }
                        }

                        // Bottom Next / Check button
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!hasSubmittedAnswer) {
                                Button(
                                    onClick = {
                                        hasSubmittedAnswer = true
                                        val isCorrect = selectedOption?.let { opt ->
                                            opt.equals(expectedAnswer, ignoreCase = true) ||
                                                    expectedAnswer.contains(opt.take(2), ignoreCase = true)
                                        } ?: false
                                        if (isCorrect) score++
                                    },
                                    enabled = selectedOption != null || currentQuestion.options.isNullOrEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                                ) {
                                    Text("Check Answer")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (safeIndex < checkableQuestions.size - 1) {
                                            currentQuestionIndex = safeIndex + 1
                                            selectedOption = null
                                            hasSubmittedAnswer = false
                                        } else {
                                            isQuizCompleted = true
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AcademicBlue)
                                ) {
                                    Text(if (safeIndex < checkableQuestions.size - 1) "Next Question" else "See Results")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
