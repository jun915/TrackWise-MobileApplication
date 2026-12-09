package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Unified option model used across both compact floating themed dropdowns
 * and searchable bottom-sheet selectors throughout TrackWise.
 */
data class AppDropdownOption<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val badgeText: String? = null,
    val badgeColor: Color? = null,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    val accentDotColor: Color? = null,
    val isDestructive: Boolean = false,
    val searchKeywords: String = ""
)

/**
 * Theme-matched floating dropdown popover with rounded corners, subtle theme-accent border,
 * elevated surface contrast, and clean internal padding for short action & filter menus.
 */
@Composable
fun AppThemedDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 6.dp),
    minWidth: Dp = 196.dp,
    properties: androidx.compose.ui.window.PopupProperties = androidx.compose.ui.window.PopupProperties(focusable = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        properties = properties,
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        modifier = modifier
            .widthIn(min = minWidth, max = 300.dp)
            .padding(vertical = 4.dp)
    ) {
        content()
    }
}

/**
 * Single styled row inside [AppThemedDropdownMenu] with leading icon badge, optional subtitle
 * or status pill, active selection highlight + checkmark, and destructive styling support.
 */
@Composable
fun AppThemedDropdownItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badgeText: String? = null,
    badgeColor: Color? = null,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color? = null,
    accentDotColor: Color? = null,
    selected: Boolean = false,
    isDestructive: Boolean = false,
    enabled: Boolean = true
) {
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val activeTint = when {
        isDestructive -> errorColor
        leadingIconTint != null -> leadingIconTint
        selected -> primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val rowBg by animateColorAsState(
        targetValue = when {
            selected -> primary.copy(alpha = 0.13f)
            isDestructive -> errorColor.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        label = "dropdown_row_bg"
    )

    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        isDestructive -> errorColor
        selected -> primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .clickable(enabled = enabled, onClick = onClick)
            .defaultMinSize(minHeight = 46.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        if (accentDotColor != null) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accentDotColor.copy(alpha = 0.16f))
                    .border(1.dp, accentDotColor.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accentDotColor)
                )
            }
        } else if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(activeTint.copy(alpha = if (selected || isDestructive) 0.16f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = activeTint,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!badgeText.isNullOrBlank()) {
            val pillColor = badgeColor ?: primary
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = pillColor.copy(alpha = 0.14f),
                border = BorderStroke(0.7.dp, pillColor.copy(alpha = 0.35f))
            ) {
                Text(
                    text = badgeText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = pillColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Selected",
                tint = primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun AppThemedDropdownDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        thickness = 0.8.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
}

/**
 * Convenience floating menu driven directly from a list of [AppDropdownOption].
 */
@Composable
fun <T> AppThemedOptionsMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    options: List<AppDropdownOption<T>>,
    selectedValue: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 204.dp
) {
    AppThemedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        minWidth = minWidth
    ) {
        options.forEachIndexed { idx, opt ->
            if (opt.isDestructive && idx > 0 && !options[idx - 1].isDestructive) {
                AppThemedDropdownDivider()
            }
            AppThemedDropdownItem(
                text = opt.label,
                subtitle = opt.subtitle,
                badgeText = opt.badgeText,
                badgeColor = opt.badgeColor,
                leadingIcon = opt.icon,
                leadingIconTint = opt.iconTint,
                accentDotColor = opt.accentDotColor,
                selected = opt.value == selectedValue,
                isDestructive = opt.isDestructive,
                onClick = {
                    onSelect(opt.value)
                    onDismissRequest()
                }
            )
        }
    }
}

/**
 * Standardized theme-matched clickable trigger field for dropdowns and bottom-sheet selectors.
 * Features a leading tinted icon badge, animated rotating chevron, and subtle theme accent border.
 */
@Composable
fun AppDropdownTriggerField(
    valueText: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    subtitle: String? = null,
    badgeText: String? = null,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color = MaterialTheme.colorScheme.primary,
    accentDotColor: Color? = null,
    compact: Boolean = false
) {
    val primary = MaterialTheme.colorScheme.primary
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dropdown_chevron_rot"
    )
    val borderColor by animateColorAsState(
        targetValue = if (expanded) primary.copy(alpha = 0.72f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        label = "dropdown_trigger_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (expanded) primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        label = "dropdown_trigger_bg"
    )

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(if (compact) 12.dp else 14.dp),
            color = bgColor,
            border = BorderStroke(if (expanded) 1.4.dp else 1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (compact) 42.dp else 48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (accentDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentDotColor.copy(alpha = 0.16f))
                            .border(1.dp, accentDotColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(accentDotColor)
                        )
                    }
                } else if (leadingIcon != null) {
                    SectionIconBadge(
                        icon = leadingIcon,
                        tint = leadingIconTint,
                        size = if (compact) 26.dp else 30.dp,
                        isActive = expanded
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = valueText,
                        fontSize = if (compact) 12.5.sp else 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Open selector",
                    tint = if (expanded) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }
        }
    }
}

/**
 * Thumb-friendly themed ModalBottomSheet for long or rich selector lists
 * (Currencies, Themes, Sound Tones, Categories, Tranches, Stocks, Folders, Chapters).
 * Automatically displays a live search bar when there are 6+ items or [showSearch] is true.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> AppThemedSelectorSheet(
    visible: Boolean,
    title: String,
    options: List<AppDropdownOption<T>>,
    selectedValue: T?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    headerIconTint: Color = MaterialTheme.colorScheme.primary,
    showSearch: Boolean = options.size >= 6,
    searchPlaceholder: String = "Search options..."
) {
    if (!visible) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember(visible) { mutableStateOf("") }
    val primary = MaterialTheme.colorScheme.primary

    val filtered = remember(options, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) options
        else options.filter { opt ->
            opt.label.lowercase().contains(q) ||
                (opt.subtitle?.lowercase()?.contains(q) == true) ||
                (opt.badgeText?.lowercase()?.contains(q) == true) ||
                opt.searchKeywords.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 4.dp,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = primary.copy(alpha = 0.35f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeBottomActionBarPadding(extraBottom = 20.dp, liftWithKeyboard = true)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (headerIcon != null) {
                    SectionIconBadge(
                        icon = headerIcon,
                        tint = headerIconTint,
                        size = 40.dp,
                        isActive = true
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .testTag("selector_sheet_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Live search input for long lists
            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = searchPlaceholder,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = primary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selector_sheet_search")
                )
            }

            // Scrollable options list
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matching options",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(filtered) { opt ->
                        val isSelected = opt.value == selectedValue
                        val itemAccent = opt.iconTint ?: primary
                        Surface(
                            onClick = {
                                onSelect(opt.value)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) primary.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
                            border = BorderStroke(
                                width = if (isSelected) 1.4.dp else 0.8.dp,
                                color = if (isSelected) primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("selector_option_${opt.label.lowercase().replace(" ", "_")}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (opt.accentDotColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(opt.accentDotColor.copy(alpha = 0.16f))
                                            .border(1.2.dp, opt.accentDotColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(15.dp)
                                                .clip(CircleShape)
                                                .background(opt.accentDotColor)
                                        )
                                    }
                                } else if (opt.icon != null) {
                                    SectionIconBadge(
                                        icon = opt.icon,
                                        tint = if (opt.isDestructive) MaterialTheme.colorScheme.error else itemAccent,
                                        size = 34.dp,
                                        isActive = isSelected
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = opt.label,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = when {
                                            opt.isDestructive -> MaterialTheme.colorScheme.error
                                            isSelected -> primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!opt.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = opt.subtitle,
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (!opt.badgeText.isNullOrBlank()) {
                                    val pillColor = opt.badgeColor ?: primary
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = pillColor.copy(alpha = 0.14f),
                                        border = BorderStroke(0.7.dp, pillColor.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = opt.badgeText,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = pillColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
