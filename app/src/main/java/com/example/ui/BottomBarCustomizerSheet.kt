package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

private data class BottomBarCategoryGroup(
    val title: String,
    val tabIds: List<String>
)

private val BOTTOM_BAR_GROUPS = listOf(
    BottomBarCategoryGroup(
        title = "Core & Workspace",
        tabIds = listOf("dashboard", "tasks", "habits", "notes", "countdown", "focus")
    ),
    BottomBarCategoryGroup(
        title = "Money & Markets",
        tabIds = listOf("finance", "stock_market", "net_worth", "wishlist", "grocery")
    ),
    BottomBarCategoryGroup(
        title = "Health, Calendar & Insights",
        tabIds = listOf("health", "calendar", "habit_breaker", "social", "missed_items")
    )
)

/**
 * Redesigned, easy-to-use Customize Bottom Bar interface:
 * - Live interactive Bottom Bar preview with slot counter & Reset Defaults
 * - Reorderable pinned strip with left/right arrows and one-tap unpin
 * - Categorized tap-to-pin / tap-to-swap grid (no nested-scroll traps, adaptive to large text)
 */
@Composable
fun BottomBarCustomizerSection(
    bottomBarIds: List<String>,
    onTogglePin: (String) -> Unit,
    onSwapLast: (String) -> Unit,
    onMoveTab: (Int, Int) -> Unit,
    onResetDefaults: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLargeFont = LocalIsLargeFont.current
    val isFull = bottomBarIds.size >= 4
    val canUnpin = bottomBarIds.size > 2
    var statusTip by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Bottom Bar Preview Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ),
            border = BorderStroke(1.dp, BrandViolet.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "LIVE BAR PREVIEW",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BrandViolet,
                            letterSpacing = 1.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isFull) BrandGreen.copy(alpha = 0.16f) else BrandViolet.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${bottomBarIds.size}/4 pinned",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFull) BrandGreen else BrandViolet,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            onResetDefaults()
                            statusTip = "Restored default tabs."
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("bottom_bar_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset bottom bar defaults",
                            tint = BrandViolet,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reset",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandViolet
                        )
                    }
                }

                // Miniature replica of the real bottom dock
                CompactChromeScope(maxFontScale = 1.12f) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            bottomBarIds.forEachIndexed { idx, id ->
                                val spec = ALL_NAV_TABS.find { it.id == id } ?: return@forEachIndexed
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(spec.color.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = spec.label,
                                            tint = spec.color,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = spec.label,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            // Fixed More tab preview
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = AppSectionIcons.MoreTools,
                                        contentDescription = "More",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "More",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        // Docked '+' preview dot
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(BrandViolet),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Quick Add",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Reorder & Unpin controls for currently pinned tabs
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Pinned order (tap arrows to reorder or × to unpin)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    bottomBarIds.forEachIndexed { index, id ->
                        val spec = ALL_NAV_TABS.find { it.id == id } ?: return@forEachIndexed
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, spec.color.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = spec.color.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = spec.color,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = null,
                                    tint = spec.color,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = spec.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onMoveTab(index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("move_left_${spec.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Move ${spec.label} left",
                                        tint = if (index > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveTab(index, index + 1) },
                                    enabled = index < bottomBarIds.lastIndex,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("move_right_${spec.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Move ${spec.label} right",
                                        tint = if (index < bottomBarIds.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (canUnpin) {
                                            onTogglePin(spec.id)
                                            statusTip = null
                                        } else {
                                            statusTip = "Keep at least 2 tabs pinned."
                                        }
                                    },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("unpin_${spec.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Unpin ${spec.label}",
                                        tint = if (canUnpin) BrandRose else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Helper banner when bar is full or a tip is active
        val helperText = statusTip ?: if (isFull) {
            "4/4 tabs pinned. Tap any card below to swap slot #4, or unpin a tab above first."
        } else {
            "Tap any section below to pin it straight to your bottom bar."
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isFull) BrandAmber.copy(alpha = 0.12f) else BrandViolet.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, (if (isFull) BrandAmber else BrandViolet).copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isFull) Icons.Default.SwapHoriz else Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = if (isFull) BrandAmber else BrandViolet,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = helperText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                )
            }
        }

        // 2. Categorized One-Tap Selection Grid (no nested scroll container!)
        val columns = if (isLargeFont) 1 else 2
        BOTTOM_BAR_GROUPS.forEach { group ->
            val specs = group.tabIds.mapNotNull { id -> ALL_NAV_TABS.find { it.id == id } }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = group.title.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.sp
                )
                specs.chunked(columns).forEach { rowSpecs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowSpecs.forEach { spec ->
                            val pinIndex = bottomBarIds.indexOf(spec.id)
                            val isPinned = pinIndex >= 0
                            BottomBarSelectableTile(
                                spec = spec,
                                isPinned = isPinned,
                                pinOrder = if (isPinned) pinIndex + 1 else null,
                                isBarFull = isFull,
                                onClick = {
                                    if (isPinned) {
                                        if (canUnpin) {
                                            onTogglePin(spec.id)
                                            statusTip = "Unpinned ${spec.label}."
                                        } else {
                                            statusTip = "Keep at least 2 tabs pinned."
                                        }
                                    } else if (isFull) {
                                        onSwapLast(spec.id)
                                        statusTip = "Pinned ${spec.label} into slot #4."
                                    } else {
                                        onTogglePin(spec.id)
                                        statusTip = "Pinned ${spec.label} to bottom bar."
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowSpecs.size < columns) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("bottom_bar_done_button"),
            colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Done Customizing", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BottomBarSelectableTile(
    spec: NavTabItemSpec,
    isPinned: Boolean,
    pinOrder: Int?,
    isBarFull: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isPinned) spec.color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        border = BorderStroke(
            width = if (isPinned) 1.5.dp else 1.dp,
            color = if (isPinned) spec.color.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
        ),
        modifier = modifier
            .heightIn(min = 54.dp)
            .testTag("pin_tile_${spec.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(spec.color.copy(alpha = if (isPinned) 0.22f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = spec.label,
                    tint = spec.color,
                    modifier = Modifier.size(17.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPinned) spec.color else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isPinned -> "Slot #$pinOrder"
                        isBarFull -> "Tap to swap"
                        else -> "Tap to pin"
                    },
                    fontSize = 10.sp,
                    color = if (isPinned) spec.color.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isPinned) spec.color else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        width = 1.dp,
                        color = if (isPinned) spec.color else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isPinned -> Icons.Default.Check
                        isBarFull -> Icons.Default.SwapHoriz
                        else -> Icons.Default.Add
                    },
                    contentDescription = null,
                    tint = if (isPinned) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
