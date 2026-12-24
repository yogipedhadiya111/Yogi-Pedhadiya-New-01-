package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark charcoal + bright blue palette inspired by reference direction
val DarkBackground = Color(0xFF141416)
val DarkSurface = Color(0xFF1C1D21)
val DarkSurfaceRaised = Color(0xFF23252B)
val DarkSurfaceHigh = Color(0xFF2C2F37)
val DarkFloatingBar = Color(0xFF202227)
val DarkTextPrimary = Color(0xFFF3F4F6)
val DarkTextSecondary = Color(0xFF9EA4B0)
val DarkOutline = Color(0xFF343842)
val DarkOutlineSubtle = Color(0xFF2A2D35)

// MessaFlow brand palette: Blue #2563EB, Indigo #4338CA, Cyan #22D3EE, White #FFFFFF
val MessaFlowBlue = Color(0xFF2563EB)
val MessaFlowIndigo = Color(0xFF4338CA)
val MessaFlowCyan = Color(0xFF22D3EE)
val MessaFlowWhite = Color(0xFFFFFFFF)

val MessagesBlue = MessaFlowBlue
val MessagesBluePressed = MessaFlowIndigo
val MessagesBlueLight = MessaFlowCyan
val MessagesBlueContainer = Color(0xFF1A3168)
val MessagesOnBlueContainer = Color(0xFFDBEAFE)

// Sent & Received bubbles (dark)
val DarkSentBubble = MessaFlowIndigo
val DarkReceivedBubble = Color(0xFF24272E)

// Light mode alternative for theme toggle
val LightBackground = Color(0xFFF6F8FC)
val LightSurface = MessaFlowWhite
val LightSurfaceRaised = Color(0xFFECEFF6)
val LightSurfaceHigh = Color(0xFFE2E6F0)
val LightTextPrimary = Color(0xFF14161B)
val LightTextSecondary = Color(0xFF5A6272)
val LightOutline = Color(0xFFD2D8E4)
val LightSentBubble = MessaFlowBlue
val LightReceivedBubble = Color(0xFFE9EEF7)

// Status accents
val StatusError = Color(0xFFEF6B6B)
val StatusErrorContainer = Color(0xFF422224)
val StatusSuccess = Color(0xFF52C78E)
val StatusWarning = Color(0xFFF2B857)

// Pastel circular avatar tints (used with dark charcoal initial text)
val AvatarLavender = Color(0xFFE5D8FA)
val AvatarCream = Color(0xFFF6F1C6)
val AvatarMint = Color(0xFFCCEAD3)
val AvatarSky = Color(0xFFD2E5FB)
val AvatarPeach = Color(0xFFF9DDD0)
val AvatarInitialInk = Color(0xFF262A34)

val AvatarPalette = listOf(
    AvatarSky,
    AvatarCream,
    AvatarLavender,
    AvatarMint,
    AvatarPeach,
)
