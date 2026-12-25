package com.example

import android.content.Intent
import android.content.res.Configuration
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
import com.example.data.PreferencesStore
import com.example.model.OnboardingStep
import com.example.model.ThemeMode
import com.example.notifications.AppLifecycleTracker
import com.example.notifications.NotificationHelper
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

        val initialDarkTheme = when (PreferencesStore(this).load().themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        val initialBarStyle = if (initialDarkTheme) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            )
        }
        enableEdgeToEdge(
            statusBarStyle = initialBarStyle,
            navigationBarStyle = initialBarStyle,
        )

        handleSmsIntent(intent)
        handleNotificationIntent(intent)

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

    override fun onStart() {
        super.onStart()
        AppLifecycleTracker.setForeground(true)
        NotificationHelper.recordAppOpened(this)
        com.example.analytics.MetaAnalytics.activateAppIfEligible(application)
    }

    override fun onStop() {
        com.example.analytics.MetaAnalytics.onAppStopped()
        AppLifecycleTracker.setForeground(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSmsIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val action = intent?.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_ACTION) ?: return
        val greetingText = intent.getStringExtra(NotificationHelper.EXTRA_GREETING_TEXT)
        val notifId = intent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_ID).orEmpty()
        val category = intent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_CATEGORY).orEmpty()
        intent.removeExtra(NotificationHelper.EXTRA_NOTIFICATION_ACTION)
        intent.removeExtra(NotificationHelper.EXTRA_GREETING_TEXT)
        intent.removeExtra(NotificationHelper.EXTRA_NOTIFICATION_ID)
        intent.removeExtra(NotificationHelper.EXTRA_NOTIFICATION_CATEGORY)

        if (category.isNotBlank() || notifId.isNotBlank()) {
            NotificationHelper.recordNotificationOpened(this, category, notifId)
        }

        if (action == NotificationHelper.ACTION_SHARE_GREETING && !greetingText.isNullOrBlank()) {
            com.example.notifications.EngagementAnalytics.record(
                context = this,
                eventType = com.example.notifications.db.EngagementRepository.EVENT_SHARED,
                category = category,
                notificationId = notifId,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, greetingText)
            }
            runCatching {
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_greeting_chooser)))
            }
            return
        }

        messagesViewModel.handleNotificationAction(action, greetingText)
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
