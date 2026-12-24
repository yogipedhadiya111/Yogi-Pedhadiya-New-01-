package com.example.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.text.TextUtils
import android.view.View
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.model.AppLanguage
import java.util.Locale

/**
 * Wraps the Activity base context so localized resources & assets are served while keeping
 * `baseContext` pointing to the Activity (preserving startActivity, ActivityResultRegistryOwner,
 * and OnBackPressedDispatcherOwner lookups).
 */
private class LocalizedContextWrapper(
    activityBase: Context,
    private val localizedResourcesContext: Context,
) : ContextWrapper(activityBase) {
    override fun getResources(): Resources = localizedResourcesContext.resources
    override fun getAssets(): AssetManager = localizedResourcesContext.assets
}

/**
 * Provides an immediately localized Context, Configuration, and Compose LayoutDirection
 * (including RTL for Arabic and Urdu) across API 24–37+ whenever the user changes the app language.
 */
@Composable
fun ProvideLocalizedAppContext(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val activityResultOwner = LocalActivityResultRegistryOwner.current
    val backPressedOwner = LocalOnBackPressedDispatcherOwner.current

    val targetLocale = remember(baseContext, language) {
        when (language) {
            AppLanguage.SYSTEM -> {
                val sys = baseContext.applicationContext.resources.configuration.locales
                if (!sys.isEmpty) sys[0] else Locale.getDefault()
            }
            AppLanguage.INDONESIAN -> Locale.forLanguageTag("id")
            else -> Locale.forLanguageTag(language.code)
        }
    }

    val localizedContext = remember(baseContext, baseConfig, targetLocale) {
        Locale.setDefault(targetLocale)
        val newConfig = Configuration(baseConfig).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        val resContext = baseContext.createConfigurationContext(newConfig)
        LocalizedContextWrapper(baseContext, resContext)
    }

    val localizedConfig = remember(localizedContext) {
        localizedContext.resources.configuration
    }

    val layoutDirection = remember(language, targetLocale) {
        val isRtl = if (language == AppLanguage.SYSTEM) {
            TextUtils.getLayoutDirectionFromLocale(targetLocale) == View.LAYOUT_DIRECTION_RTL
        } else {
            language.isRtl ||
                TextUtils.getLayoutDirectionFromLocale(targetLocale) == View.LAYOUT_DIRECTION_RTL
        }
        if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    }

    val providedValues = buildList<ProvidedValue<*>> {
        add(LocalContext provides localizedContext)
        add(LocalConfiguration provides localizedConfig)
        add(LocalLayoutDirection provides layoutDirection)
        if (activityResultOwner != null) {
            add(LocalActivityResultRegistryOwner provides activityResultOwner)
        }
        if (backPressedOwner != null) {
            add(LocalOnBackPressedDispatcherOwner provides backPressedOwner)
        }
    }

    CompositionLocalProvider(
        values = providedValues.toTypedArray(),
        content = content,
    )
}
