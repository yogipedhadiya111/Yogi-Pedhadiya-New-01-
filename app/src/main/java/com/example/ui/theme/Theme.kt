package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppFontSize

private val MessagesDarkColorScheme = darkColorScheme(
    primary = MessagesBlue,
    onPrimary = Color.White,
    primaryContainer = MessagesBlueContainer,
    onPrimaryContainer = MessagesOnBlueContainer,
    secondary = MessaFlowCyan,
    onSecondary = Color(0xFF062530),
    tertiary = MessaFlowIndigo,
    onTertiary = MessaFlowWhite,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = DarkTextPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceRaised,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceRaised,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF363943),
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFFFFD6D6),
)

private val MessagesLightColorScheme = lightColorScheme(
    primary = MessagesBlue,
    onPrimary = MessaFlowWhite,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = MessaFlowIndigo,
    onSecondary = MessaFlowWhite,
    tertiary = Color(0xFF0891B2),
    onTertiary = MessaFlowWhite,
    secondaryContainer = LightSurfaceRaised,
    onSecondaryContainer = LightTextPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceRaised,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = LightSurfaceRaised,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD8DEE8),
    outline = LightOutline,
    outlineVariant = Color(0xFFE4E8F0),
    error = Color(0xFFC53939),
    onError = Color.White,
    errorContainer = Color(0xFFFFE5E5),
    onErrorContainer = Color(0xFF5A1010),
)

private val MessagesShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Immutable
data class MessagesExtraColors(
    val sentBubble: Color,
    val onSentBubble: Color,
    val receivedBubble: Color,
    val onReceivedBubble: Color,
    val floatingNavBar: Color,
    val isDark: Boolean,
)

private val DarkExtraColors = MessagesExtraColors(
    sentBubble = DarkSentBubble,
    onSentBubble = Color.White,
    receivedBubble = DarkReceivedBubble,
    onReceivedBubble = DarkTextPrimary,
    floatingNavBar = DarkFloatingBar,
    isDark = true,
)

private val LightExtraColors = MessagesExtraColors(
    sentBubble = LightSentBubble,
    onSentBubble = Color.White,
    receivedBubble = LightReceivedBubble,
    onReceivedBubble = LightTextPrimary,
    floatingNavBar = Color(0xFFFFFFFF),
    isDark = false,
)

val LocalMessagesExtraColors = staticCompositionLocalOf { DarkExtraColors }

@Composable
fun MessagesTheme(
    darkTheme: Boolean = true,
    fontSize: AppFontSize = AppFontSize.NORMAL,
    useSystemFont: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) MessagesDarkColorScheme else MessagesLightColorScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors
    val typography = remember(fontSize, useSystemFont) {
        buildAppTypography(fontSize = fontSize, useSystemFont = useSystemFont)
    }

    CompositionLocalProvider(LocalMessagesExtraColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = MessagesShapes,
            content = content,
        )
    }
}
