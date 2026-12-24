package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.OnboardingStep
import com.example.model.ThemeMode
import com.example.ui.screens.MessagesApp
import com.example.ui.theme.MessagesTheme
import com.example.util.ProvideLocalizedAppContext
import com.example.util.configureAppCheck
import com.example.viewmodel.AiChatViewModel
import com.example.viewmodel.MessagesViewModel

class MainActivity : ComponentActivity() {

    private val messagesViewModel: MessagesViewModel by viewModels()
    private val aiChatViewModel: AiChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        handleSmsIntent(intent)

        setContent {
            val uiState by messagesViewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when (uiState.preferences.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            ProvideLocalizedAppContext(language = uiState.preferences.language) {
                MessagesTheme(
                    darkTheme = darkTheme,
                    fontSize = uiState.preferences.fontSize,
                    useSystemFont = uiState.preferences.useSystemFont,
                ) {
                    MessagesApp(
                        messagesViewModel = messagesViewModel,
                        aiChatViewModel = aiChatViewModel,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-check default SMS role on resume; immediately stops accessing SMS if role revoked.
        if (messagesViewModel.uiState.value.onboardingStep != OnboardingStep.SPLASH) {
            messagesViewModel.refreshDefaultSmsState()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleSmsIntent(intent)
    }

    private fun handleSmsIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (action == Intent.ACTION_SENDTO || action == Intent.ACTION_SEND) {
            val schemeSpecific = intent.data?.schemeSpecificPart?.trim()
            if (!schemeSpecific.isNullOrEmpty() &&
                intent.data?.scheme?.startsWith("sms") == true
            ) {
                messagesViewModel.openNewMessageDialog(prefillRecipient = schemeSpecific)
            }
        }
    }
}
