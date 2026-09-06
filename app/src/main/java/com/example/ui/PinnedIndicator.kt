package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandAmber

/**
 * Modern slanted, compact pin icon positioned at the top-right corner of a pinned card/tile.
 */
@Composable
fun BoxScope.PinnedTopCornerIcon(
    modifier: Modifier = Modifier,
    size: Dp = 13.dp,
    tint: Color = BrandAmber,
    rotation: Float = -35f,
    topPadding: Dp = 8.dp,
    endPadding: Dp = 8.dp
) {
    Icon(
        imageVector = Icons.Default.PushPin,
        contentDescription = "Pinned",
        tint = tint,
        modifier = modifier
            .align(Alignment.TopEnd)
            .padding(top = topPadding, end = endPadding)
            .rotate(rotation)
            .size(size)
    )
}

/**
 * Reusable slanted inline/row pin icon for tight lists or badges.
 */
@Composable
fun PinnedSlantedIcon(
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
    tint: Color = BrandAmber,
    rotation: Float = -35f
) {
    Icon(
        imageVector = Icons.Default.PushPin,
        contentDescription = "Pinned",
        tint = tint,
        modifier = modifier
            .rotate(rotation)
            .size(size)
    )
}
