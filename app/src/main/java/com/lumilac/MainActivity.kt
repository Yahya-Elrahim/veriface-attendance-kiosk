package com.lumilac

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.lumilac.ui.navigation.MainNavGraph
import com.lumilac.ui.theme.FaceRecognitionTheme
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.ui.viewmodel.ThemeMode

class MainActivity : ComponentActivity() {

    private val viewModel: FaceRecognitionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleIncomingDeepLink(intent?.data)
        setContent {
            val themeMode by viewModel.currentThemeMode.collectAsState()
            val currentLanguage by viewModel.currentLanguage.collectAsState()
            val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val isDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            com.lumilac.util.AppLanguageProvider(language = currentLanguage) {
                FaceRecognitionTheme(darkTheme = isDarkTheme) {
                    MainNavGraph(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingDeepLink(intent.data)
    }
}
