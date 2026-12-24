package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ads.AdPlacement
import com.example.ads.NativeAdCard
import com.example.ads.NativeAdStyle
import com.example.model.ThemeMode
import com.example.ui.theme.MessaFlowBlue

/**
 * Dedicated Theme Mode screen matching Screenshots 4, 5, and 6.
 * Displays Day Mode, Night Mode, and System Mode cards with live preview icons,
 * highlighted blue border for the selected card, radio buttons, immediate theme
 * updates, and a stably cached Large Native Ad at the bottom that never reloads
 * when toggling themes.
 */
@Composable
fun ThemeModeScreen(
    currentMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val orderedModes = listOf(
        ThemeMode.LIGHT,
        ThemeMode.DARK,
        ThemeMode.SYSTEM,
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("theme_mode_screen"),
    ) {
        val showLargeNativeAd = maxHeight >= 560.dp && maxWidth < maxHeight

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("theme_mode_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_content_description),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.drawer_theme_mode),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                orderedModes.forEach { mode ->
                    val label = when (mode) {
                        ThemeMode.LIGHT -> stringResource(R.string.theme_day_mode)
                        ThemeMode.DARK -> stringResource(R.string.theme_night_mode)
                        ThemeMode.SYSTEM -> stringResource(R.string.theme_system_mode)
                    }
                    ThemeOptionCard(
                        mode = mode,
                        label = label,
                        isSelected = currentMode == mode,
                        onClick = { onSelectMode(mode) },
                    )
                }
            }

            if (showLargeNativeAd) {
                // Uses existing verified NATIVE_LANGUAGE_LARGE unit ID with stable cache key
                // so toggling Day/Night/System does not reload the ad.
                NativeAdCard(
                    placement = AdPlacement.NATIVE_LANGUAGE_LARGE,
                    style = NativeAdStyle.LARGE,
                    cacheKey = "theme_mode_large_native",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    mode: ThemeMode,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (isSelected) {
        MessaFlowBlue
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }
    val borderWidth = if (isSelected) 1.6.dp else 1.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                selected = isSelected
                role = Role.RadioButton
            }
            .clickable(onClick = onClick)
            .testTag("theme_card_${mode.name.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ThemePreviewThumbnail(
                mode = mode,
                modifier = Modifier.size(width = 76.dp, height = 56.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 18.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            RadioButton(
                selected = isSelected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = MessaFlowBlue,
                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                ),
            )
        }
    }
}

@Composable
private fun ThemePreviewThumbnail(
    mode: ThemeMode,
    modifier: Modifier = Modifier,
) {
    val isDarkPreview = mode == ThemeMode.DARK
    val frameColor = Color(0xFF8E95A2)
    val bodyFill = if (isDarkPreview) Color(0xFF3F434A) else Color(0xFFFFFFFF)
    val titleBarFill = if (isDarkPreview) Color(0xFFDDE2E8) else Color(0xFFE7EAEE)
    val linePrimary = if (isDarkPreview) Color(0xFFECEFF3) else Color(0xFF4A4E57)
    val lineSecondary = if (isDarkPreview) Color(0xFFC5CBD3) else Color(0xFF7B818C)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cr = CornerRadius(w * 0.10f, w * 0.10f)

        // Outer window body
        drawRoundRect(
            color = bodyFill,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = cr,
        )
        // Top title bar strip
        drawRoundRect(
            color = titleBarFill,
            topLeft = Offset(0f, 0f),
            size = Size(w, h * 0.25f),
            cornerRadius = cr,
        )
        // Square off bottom edge of title bar
        drawRect(
            color = titleBarFill,
            topLeft = Offset(0f, h * 0.14f),
            size = Size(w, h * 0.11f),
        )
        // Window dots
        val dotY = h * 0.125f
        val dotR = h * 0.032f
        val dotColor = Color(0xFF4B5058)
        drawCircle(dotColor, dotR, Offset(w * 0.11f, dotY))
        drawCircle(dotColor, dotR, Offset(w * 0.19f, dotY))
        drawCircle(dotColor, dotR, Offset(w * 0.27f, dotY))

        // Top bar right pill
        drawCircle(Color(0xFF4B5058), dotR, Offset(w * 0.90f, dotY))

        // Subtle mock chat lines inside window preview
        drawRoundRect(
            color = linePrimary,
            topLeft = Offset(w * 0.08f, h * 0.34f),
            size = Size(w * 0.80f, h * 0.06f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = linePrimary,
            topLeft = Offset(w * 0.08f, h * 0.62f),
            size = Size(w * 0.26f, h * 0.065f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = lineSecondary,
            topLeft = Offset(w * 0.08f, h * 0.74f),
            size = Size(w * 0.44f, h * 0.065f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = linePrimary,
            topLeft = Offset(w * 0.08f, h * 0.86f),
            size = Size(w * 0.32f, h * 0.065f),
            cornerRadius = CornerRadius(4f, 4f),
        )

        // Outer border
        drawRoundRect(
            color = frameColor,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = cr,
            style = Stroke(width = 2.2f),
        )
    }
}
