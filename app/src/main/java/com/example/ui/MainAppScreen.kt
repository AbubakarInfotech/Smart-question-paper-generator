package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.LoadingOverlay
import com.example.ui.screens.InputConfigScreen
import com.example.ui.screens.PaperPreviewScreen
import com.example.ui.screens.PracticeModeScreen
import com.example.ui.screens.SavedPapersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AcademicBlue

enum class MainNavScreen {
    GENERATE,
    EXAM_PAPER,
    SAVED_PAPERS,
    PRACTICE_QUIZ,
    SETTINGS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    viewModel: QuestionPaperViewModel = viewModel()
) {
    var currentScreen by remember { mutableStateOf(MainNavScreen.GENERATE) }
    var previousScreen by remember { mutableStateOf(MainNavScreen.GENERATE) }

    val generationState by viewModel.generationState.collectAsState()

    val isLoading = generationState is GenerationState.Loading
    val loadingMessage = (generationState as? GenerationState.Loading)?.message ?: "Generating question paper..."

    fun navigateTo(screen: MainNavScreen) {
        if (currentScreen != screen) {
            previousScreen = currentScreen
            currentScreen = screen
        }
    }

    Scaffold(
        topBar = {
            if (currentScreen != MainNavScreen.PRACTICE_QUIZ && currentScreen != MainNavScreen.SETTINGS) {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier
                                    .size(38.dp)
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
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Smart Exam Generator",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "AI Question Paper Creator",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { navigateTo(MainNavScreen.PRACTICE_QUIZ) },
                            modifier = Modifier.testTag("top_bar_practice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Quiz,
                                contentDescription = "Practice Mode",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = { navigateTo(MainNavScreen.SETTINGS) },
                            modifier = Modifier.testTag("top_bar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AcademicBlue
                    )
                )
            }
        },
        bottomBar = {
            if (currentScreen != MainNavScreen.PRACTICE_QUIZ && currentScreen != MainNavScreen.SETTINGS) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = currentScreen == MainNavScreen.GENERATE,
                        onClick = { navigateTo(MainNavScreen.GENERATE) },
                        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "Create") },
                        label = { Text("Generate") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AcademicBlue,
                            indicatorColor = AcademicBlue.copy(alpha = 0.15f)
                        )
                    )
                    NavigationBarItem(
                        selected = currentScreen == MainNavScreen.EXAM_PAPER,
                        onClick = { navigateTo(MainNavScreen.EXAM_PAPER) },
                        icon = { Icon(Icons.Default.Description, contentDescription = "Preview") },
                        label = { Text("Exam Paper") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AcademicBlue,
                            indicatorColor = AcademicBlue.copy(alpha = 0.15f)
                        )
                    )
                    NavigationBarItem(
                        selected = currentScreen == MainNavScreen.SAVED_PAPERS,
                        onClick = { navigateTo(MainNavScreen.SAVED_PAPERS) },
                        icon = { Icon(Icons.Default.FolderSpecial, contentDescription = "Saved") },
                        label = { Text("Saved Papers") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AcademicBlue,
                            indicatorColor = AcademicBlue.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                MainNavScreen.GENERATE -> InputConfigScreen(
                    viewModel = viewModel,
                    onGenerateClicked = { navigateTo(MainNavScreen.EXAM_PAPER) }
                )
                MainNavScreen.EXAM_PAPER -> PaperPreviewScreen(
                    viewModel = viewModel,
                    onEditConfigClicked = { navigateTo(MainNavScreen.GENERATE) },
                    onPracticeQuiz = { navigateTo(MainNavScreen.PRACTICE_QUIZ) }
                )
                MainNavScreen.SAVED_PAPERS -> SavedPapersScreen(
                    viewModel = viewModel,
                    onPaperSelected = { navigateTo(MainNavScreen.EXAM_PAPER) }
                )
                MainNavScreen.PRACTICE_QUIZ -> PracticeModeScreen(
                    viewModel = viewModel,
                    onBackToPreview = { navigateTo(MainNavScreen.EXAM_PAPER) }
                )
                MainNavScreen.SETTINGS -> SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navigateTo(previousScreen) }
                )
            }

            // Loading overlay on top
            LoadingOverlay(
                isLoading = isLoading,
                message = loadingMessage
            )
        }
    }
}
