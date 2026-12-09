package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Raw Android system fontScale before TrackWise's in-app Text Size multiplier is applied.
 */
val LocalSystemFontScale = compositionLocalOf { 1.0f }

/**
 * Combined effective fontScale (System x In-App, safely bounded to 0.82f..1.85f).
 */
val LocalEffectiveFontScale = compositionLocalOf { 1.0f }

/**
 * True when effective text scaling is >= 1.25x, triggering single-column Bento reflow
 * and spacious multi-line layouts across TrackWise.
 */
val LocalIsLargeFont = compositionLocalOf { false }

/**
 * True when effective text scaling is >= 1.45x (accessibility / huge text mode).
 */
val LocalIsExtraLargeFont = compositionLocalOf { false }

data class FontSizePresetSpec(
    val id: String,
    val label: String,
    val badge: String,
    val subtitle: String,
    val multiplier: Float
)

val AppFontSizePresets = listOf(
    FontSizePresetSpec("Small", "Small", "88%", "Compact density, fits more cards on screen", 0.88f),
    FontSizePresetSpec("Medium", "Standard", "100%", "Balanced default readability", 1.00f),
    FontSizePresetSpec("Large", "Large", "115%", "Comfortably larger text across all screens", 1.15f),
    FontSizePresetSpec("Extra Large", "Extra Large", "130%", "Spacious reading with automatic single-column reflow", 1.30f),
    FontSizePresetSpec("Huge", "Huge", "145%", "Maximum accessibility clarity with full layout reflow", 1.45f)
)

fun fontSizePresetMultiplier(preset: String): Float = when (preset) {
    "Small" -> 0.88f
    "Medium", "Standard" -> 1.00f
    "Large" -> 1.15f
    "Extra Large" -> 1.30f
    "Huge" -> 1.45f
    else -> 1.00f
}

/**
 * Caps fontScale locally for ultra-dense structural chrome (Bottom Navigation bar labels,
 * tiny status chips, chart axis ticks, calendar weekday headers) so dense chrome stays
 * sharp and never collides even when body text scales up to 185%.
 */
@Composable
fun CompactChromeScope(
    maxFontScale: Float = 1.20f,
    content: @Composable () -> Unit
) {
    val currentDensity = LocalDensity.current
    val cappedScale = currentDensity.fontScale.coerceAtMost(maxFontScale)
    if (cappedScale == currentDensity.fontScale) {
        content()
    } else {
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = currentDensity.density,
                fontScale = cappedScale
            ),
            content = content
        )
    }
}

/**
 * Single-line auto-fitting text designed for large KPI numbers, currency amounts (+₹12,45,890),
 * progress ring counters, and compact pill labels. Automatically shrinks down to [minFontSize]
 * whenever visual width overflow is detected before ever falling back to ellipsis.
 */
@Composable
fun AutoFitText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxFontSize: TextUnit = 18.sp,
    minFontSize: TextUnit = 10.sp,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    style: TextStyle = LocalTextStyle.current
) {
    val densityScale = LocalDensity.current.fontScale
    var scaledSizeSp by remember(text, maxFontSize, minFontSize, densityScale) {
        mutableFloatStateOf(maxFontSize.value)
    }

    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = scaledSizeSp.sp,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        style = style,
        onTextLayout = { result ->
            if ((result.didOverflowWidth || result.hasVisualOverflow) && scaledSizeSp > minFontSize.value) {
                val next = (scaledSizeSp * 0.90f).coerceAtLeast(minFontSize.value)
                if (next < scaledSizeSp) {
                    scaledSizeSp = next
                }
            }
        }
    )
}

/**
 * Renders two Bento tiles side-by-side at normal text sizes, and automatically reflows
 * into a clean full-width vertical stack when [LocalIsLargeFont] is active (or [forceStack] is true).
 */
@Composable
fun AdaptiveBentoRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 10.dp,
    forceStack: Boolean = false,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    val shouldStack = forceStack || LocalIsLargeFont.current
    if (shouldStack) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.Top
        ) {
            first(Modifier.weight(1f).fillMaxHeight())
            second(Modifier.weight(1f).fillMaxHeight())
        }
    }
}
