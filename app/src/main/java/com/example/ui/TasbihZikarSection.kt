package com.example.ui

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.TasbihZikarItem
import com.example.data.TasbihZikarStore
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandViolet
import com.example.utils.TrackWiseUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TasbihSubSection(viewModel: TrackWiseViewModel) {
    val context = LocalContext.current
    val zikars by viewModel.tasbihZikars.collectAsState()
    val selectedZikarId by viewModel.selectedTasbihZikarId.collectAsState()

    // Ensure counts reset when a new scheduled period starts
    LaunchedEffect(Unit) {
        viewModel.refreshTasbihZikarsForCurrentPeriod()
    }

    // Free counter local state (when no Zikar tile is selected)
    var freeCount by rememberSaveable { mutableStateOf(0) }
    var freeCycles by rememberSaveable { mutableStateOf(0) }
    var freeTargetLimitText by rememberSaveable { mutableStateOf("33") }
    val freeTargetLimit = freeTargetLimitText.toIntOrNull() ?: 0

    // Dialog states
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingZikar by remember { mutableStateOf<TasbihZikarItem?>(null) }
    var zikarToDelete by remember { mutableStateOf<TasbihZikarItem?>(null) }

    val activeZikar = remember(zikars, selectedZikarId) {
        zikars.firstOrNull { it.id == selectedZikarId }
    }
    val todayStr = remember { TrackWiseUtils.getTodayString() }

    val triggerVibration = { duration: Long ->
        try {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vm = context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator
            }
            if (vibrator.hasVibrator()) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator.vibrate(android.os.VibrationEffect.createOneShot(duration, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(duration)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "📿 Tasbih Counter",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            FilledTonalButton(
                onClick = {
                    editingZikar = null
                    showAddEditDialog = true
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = BrandViolet.copy(alpha = 0.14f),
                    contentColor = BrandViolet
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("add_zikar_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Zikar", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Zikar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Quick Select Zikar Strip
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Quick Select Zikar",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Free Counter Chip
                item(key = "free_mode_tile") {
                    val isFreeSelected = activeZikar == null
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isFreeSelected) BrandViolet else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isFreeSelected) 1.5.dp else 1.dp,
                            color = if (isFreeSelected) BrandViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        ),
                        tonalElevation = if (isFreeSelected) 4.dp else 1.dp,
                        modifier = Modifier
                            .height(84.dp)
                            .widthIn(min = 96.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { viewModel.selectTasbihZikar(null) }
                            .testTag("free_tasbih_chip")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = AppSectionIcons.Tasbih,
                                contentDescription = "Free Counter",
                                tint = if (isFreeSelected) Color.White else BrandViolet,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Free Counter",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFreeSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Quick Select Zikar Tiles (Built-in presets + custom pasted Arabic/Urdu Zikar)
                items(zikars, key = { it.id }) { zikar ->
                    val isSelected = activeZikar?.id == zikar.id
                    val safeTarget = zikar.targetCount.coerceAtLeast(1)
                    val periodKey = TasbihZikarStore.getCurrentPeriodKey(zikar, todayStr)
                    val isCompleted = zikar.isCompletedForPeriod(periodKey)
                    val isRtl = TasbihZikarStore.containsArabicOrUrdu(zikar.zikarText)
                    val accentColor = if (isCompleted) BrandGreen else BrandViolet

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isSelected -> accentColor.copy(alpha = 0.16f)
                            isCompleted -> BrandGreen.copy(alpha = 0.08f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        ),
                        tonalElevation = if (isSelected) 3.dp else 1.dp,
                        modifier = Modifier
                            .height(84.dp)
                            .widthIn(min = 136.dp, max = 186.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = { viewModel.selectTasbihZikar(zikar.id) },
                                onLongClick = {
                                    editingZikar = zikar
                                    showAddEditDialog = true
                                }
                            )
                            .testTag("zikar_tile_${zikar.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = zikar.displayTitle(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (zikar.remindMe && !zikar.reminderTime.isNullOrBlank()) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "Reminder set",
                                        tint = BrandOrange,
                                        modifier = Modifier
                                            .padding(start = 4.dp)
                                            .size(13.dp)
                                    )
                                }
                            }

                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                Text(
                                    text = zikar.zikarText,
                                    fontSize = if (isRtl) 13.sp else 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accentColor.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (isCompleted) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Completed",
                                                tint = BrandGreen,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = "${zikar.currentCount}/$safeTarget",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor
                                        )
                                    }
                                }

                                Text(
                                    text = TasbihZikarStore.formatFrequencySummary(zikar),
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dedicated Large RTL Reading Card (when a Zikar tile is selected) OR Free Counter target input
        AnimatedContent(
            targetState = activeZikar,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tasbih_reading_card"
        ) { selected ->
            if (selected != null) {
                DedicatedZikarReadingCard(
                    zikar = selected,
                    todayStr = todayStr,
                    onEdit = {
                        editingZikar = selected
                        showAddEditDialog = true
                    },
                    onDelete = if (!selected.isPreset) {
                        { zikarToDelete = selected }
                    } else null
                )
            } else {
                // Free-flow Target Limit Input
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = "Target Limit (0 or empty for free-flow)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    OutlinedTextField(
                        value = freeTargetLimitText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() }) {
                                freeTargetLimitText = input
                            }
                        },
                        placeholder = { Text("Enter target limit") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("free_target_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandViolet,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    )
                }
            }
        }

        // Giant Circular Tap Counter
        val activeTarget = activeZikar?.targetCount?.coerceAtLeast(1) ?: freeTargetLimit
        val activeCount = activeZikar?.currentCount ?: freeCount
        val isActiveCompleted = activeZikar != null && activeCount >= activeTarget
        val targetProgress = if (activeTarget > 0) {
            (activeCount.toFloat() / activeTarget.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val animatedProgress by animateFloatAsState(
            targetValue = targetProgress,
            animationSpec = spring(dampingRatio = 0.75f, stiffness = 350f),
            label = "tasbih_ring_progress"
        )
        val ringColor = if (isActiveCompleted) BrandGreen else BrandViolet

        Box(
            modifier = Modifier.size(210.dp),
            contentAlignment = Alignment.Center
        ) {
            if (activeTarget > 0) {
                CircularProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxSize(),
                    color = ringColor,
                    strokeWidth = 10.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            } else {
                CircularProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 6.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Surface(
                modifier = Modifier
                    .size(184.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (activeZikar != null) {
                            if (activeZikar.currentCount < activeTarget) {
                                val nextCount = activeZikar.currentCount + 1
                                viewModel.incrementTasbihZikar(activeZikar.id)
                                if (nextCount >= activeTarget) {
                                    // Celebratory haptic vibration when Zikar target is reached
                                    triggerVibration(180L)
                                } else {
                                    triggerVibration(20L)
                                }
                            } else {
                                // Already completed for this period; keep count visible with gentle tap feedback
                                triggerVibration(25L)
                            }
                        } else {
                            freeCount++
                            if (freeTargetLimit > 0 && freeCount >= freeTargetLimit) {
                                freeCycles++
                                freeCount = 0
                                triggerVibration(150L)
                            } else {
                                triggerVibration(20L)
                            }
                        }
                    }
                    .testTag("tasbih_tap_button"),
                shape = CircleShape,
                color = ringColor.copy(alpha = 0.14f),
                border = BorderStroke(1.5.dp, ringColor.copy(alpha = 0.35f))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = activeZikar?.displayTitle() ?: "Tasbih",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    Text(
                        text = "$activeCount",
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Black,
                        color = ringColor,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )

                    if (activeZikar != null) {
                        Text(
                            text = if (isActiveCompleted) "DONE ✓ ($activeCount/$activeTarget)" else "of $activeTarget • TAP",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ringColor.copy(alpha = 0.9f),
                            letterSpacing = 0.6.sp
                        )
                    } else {
                        Text(
                            text = "TAP",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandViolet.copy(alpha = 0.8f),
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }

        // Status Feedback Row
        if (activeZikar != null && isActiveCompleted) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BrandGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, BrandGreen.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = BrandGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Completed for this period! Tap Reset to recite again.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandGreen
                    )
                }
            }
        } else if (activeZikar == null && freeCycles > 0) {
            Text(
                text = "Completed Cycles: $freeCycles 🔄",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = BrandGreen
            )
        }

        // Undo & Reset Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    if (activeZikar != null) {
                        viewModel.decrementTasbihZikar(activeZikar.id)
                    } else {
                        if (freeCount > 0) {
                            freeCount--
                        } else if (freeCycles > 0 && freeTargetLimit > 0) {
                            freeCycles--
                            freeCount = freeTargetLimit - 1
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("tasbih_undo_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Icon(Icons.Default.Undo, contentDescription = "Undo", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Undo")
            }

            Button(
                onClick = {
                    if (activeZikar != null) {
                        viewModel.resetTasbihZikar(activeZikar.id)
                    } else {
                        freeCount = 0
                        freeCycles = 0
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("tasbih_reset_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reset")
            }
        }
    }

    // Add / Edit Zikar Modal
    if (showAddEditDialog) {
        AddEditZikarDialog(
            existingZikar = editingZikar,
            onDismiss = {
                showAddEditDialog = false
                editingZikar = null
            },
            onSave = { item ->
                viewModel.addOrUpdateTasbihZikar(item)
                showAddEditDialog = false
                editingZikar = null
            },
            onDelete = if (editingZikar != null && !editingZikar!!.isPreset) {
                {
                    val targetDelete = editingZikar!!
                    showAddEditDialog = false
                    editingZikar = null
                    zikarToDelete = targetDelete
                }
            } else null
        )
    }

    // Delete Confirmation Dialog
    if (zikarToDelete != null) {
        val target = zikarToDelete!!
        AlertDialog(
            onDismissRequest = { zikarToDelete = null },
            title = { Text("Delete Zikar", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${target.displayTitle()}\" from Quick Select Zikar?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTasbihZikar(target.id)
                        zikarToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { zikarToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DedicatedZikarReadingCard(
    zikar: TasbihZikarItem,
    todayStr: String,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val safeTarget = zikar.targetCount.coerceAtLeast(1)
    val periodKey = TasbihZikarStore.getCurrentPeriodKey(zikar, todayStr)
    val isCompleted = zikar.isCompletedForPeriod(periodKey)
    val isRtl = TasbihZikarStore.containsArabicOrUrdu(zikar.zikarText)
    val accentColor = if (isCompleted) BrandGreen else BrandViolet
    val progress = (zikar.currentCount.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("zikar_reading_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.09f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header: Title + Schedule/Reminder + Edit/Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = zikar.displayTitle(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isCompleted) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BrandGreen.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Completed ✓",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    val metaParts = buildList {
                        add("Target: $safeTarget")
                        add(TasbihZikarStore.formatFrequencySummary(zikar))
                        if (zikar.remindMe && !zikar.reminderTime.isNullOrBlank()) {
                            add("🔔 ${zikar.reminderTime}")
                        }
                    }
                    Text(
                        text = metaParts.joinToString(" • "),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("edit_active_zikar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Zikar",
                            tint = BrandViolet,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("delete_active_zikar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete Zikar",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Dedicated Large RTL Reading Area
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp, max = 180.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = zikar.zikarText,
                            style = TextStyle(
                                fontSize = if (isRtl) 25.sp else 18.sp,
                                lineHeight = if (isRtl) 42.sp else 28.sp,
                                fontWeight = FontWeight.SemiBold,
                                textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Period Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Progress",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = "${zikar.currentCount} / $safeTarget",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accentColor,
                    trackColor = accentColor.copy(alpha = 0.16f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditZikarDialog(
    existingZikar: TasbihZikarItem?,
    onDismiss: () -> Unit,
    onSave: (TasbihZikarItem) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var zikarText by remember(existingZikar) { mutableStateOf(existingZikar?.zikarText ?: "") }
    var titleText by remember(existingZikar) { mutableStateOf(existingZikar?.title ?: "") }
    var targetInput by remember(existingZikar) { mutableStateOf((existingZikar?.targetCount ?: 33).toString()) }

    // Habit-style Frequency State
    var selectedFrequency by remember(existingZikar) {
        mutableStateOf((existingZikar?.repeatType ?: "daily").uppercase(Locale.US))
    }
    var customRepeatValue by remember(existingZikar) {
        mutableStateOf((existingZikar?.customRepeatValue ?: 2).toString())
    }
    var customRepeatUnit by remember(existingZikar) {
        mutableStateOf(existingZikar?.customRepeatUnit ?: "days")
    }
    var selectedDaysOfWeek by remember(existingZikar) {
        mutableStateOf(
            existingZikar?.customRepeatDaysOfWeek
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: emptySet()
        )
    }

    // Habit-style Reminder Time(s) State
    var remindMe by remember(existingZikar) { mutableStateOf(existingZikar?.remindMe ?: false) }
    var reminderTimes by remember(existingZikar) {
        mutableStateOf(
            existingZikar?.reminderTime
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList()
        )
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    val openTimePicker = { editingIndex: Int? ->
        val cal = Calendar.getInstance()
        val existingTime = editingIndex?.let { reminderTimes.getOrNull(it) }
        if (!existingTime.isNullOrBlank()) {
            val time24 = com.example.receiver.ReminderReceiver.parseTo24HourTime(existingTime)
            if (time24 != null) {
                val parts = time24.split(":")
                if (parts.size == 2) {
                    cal.set(Calendar.HOUR_OF_DAY, parts[0].toIntOrNull() ?: cal.get(Calendar.HOUR_OF_DAY))
                    cal.set(Calendar.MINUTE, parts[1].toIntOrNull() ?: cal.get(Calendar.MINUTE))
                }
            }
        }
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                val pickedCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hourOfDay)
                    set(Calendar.MINUTE, minute)
                }
                val formatted = SimpleDateFormat("hh:mm a", Locale.US).format(pickedCal.time)
                val updated = reminderTimes.toMutableList()
                if (editingIndex != null && editingIndex in updated.indices) {
                    updated[editingIndex] = formatted
                } else if (!updated.contains(formatted)) {
                    updated.add(formatted)
                }
                reminderTimes = updated
                remindMe = true
            },
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            false
        ).show()
    }

    val isTextRtl = remember(zikarText) { TasbihZikarStore.containsArabicOrUrdu(zikarText) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ConfigureEdgeToEdgeDialogWindow()

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .safeTopStatusBarPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_zikar_dialog_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                        Text(
                            text = if (existingZikar == null) "Add Quick Select Zikar" else "Edit Zikar",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("dialog_delete_zikar_button")
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Zikar",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(48.dp))
                        }
                    }
                }

                // Scrollable Form Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Arabic / Urdu Zikar Text with Paste Button
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                                Text(
                                    text = "Zikar Text (Arabic / Urdu)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FilledTonalButton(
                                    onClick = {
                                        val pasted = clipboardManager.getText()?.text?.toString()
                                        if (!pasted.isNullOrBlank()) {
                                            zikarText = pasted.trim()
                                            validationError = null
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = BrandViolet.copy(alpha = 0.14f),
                                        contentColor = BrandViolet
                                    ),
                                    modifier = Modifier.testTag("paste_zikar_button")
                                ) {
                                    Icon(
                                        Icons.Default.ContentPaste,
                                        contentDescription = "Paste Arabic or Urdu text",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Paste", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (isTextRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                OutlinedTextField(
                                    value = zikarText,
                                    onValueChange = {
                                        zikarText = it
                                        validationError = null
                                    },
                                    placeholder = {
                                        Text(
                                            "Paste or type Arabic / Urdu Zikar here...",
                                            fontSize = 14.sp
                                        )
                                    },
                                    textStyle = TextStyle(
                                        fontSize = if (isTextRtl) 20.sp else 15.sp,
                                        lineHeight = if (isTextRtl) 34.sp else 22.sp,
                                        textDirection = if (isTextRtl) TextDirection.Rtl else TextDirection.Ltr
                                    ),
                                    minLines = 3,
                                    maxLines = 6,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("zikar_text_input"),
                                    trailingIcon = if (zikarText.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { zikarText = "" }) {
                                                Icon(Icons.Default.Clear, contentDescription = "Clear text")
                                            }
                                        }
                                    } else null
                                )
                            }

                            OutlinedTextField(
                                value = titleText,
                                onValueChange = { titleText = it },
                                label = { Text("Short Title (Optional)") },
                                placeholder = { Text("e.g., Morning Durood, Istighfar") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zikar_title_input")
                            )
                        }
                    }

                    // 2. How Many Times (Target Count)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "How Many Times (Target Count)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                listOf(33, 34, 99, 100, 1000).forEach { presetCount ->
                                    val isChosen = targetInput == presetCount.toString()
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = {
                                            targetInput = presetCount.toString()
                                            validationError = null
                                        },
                                        label = {
                                            Text(
                                                text = "$presetCount×",
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BrandViolet.copy(alpha = 0.18f),
                                            selectedLabelColor = BrandViolet
                                        )
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = targetInput,
                                onValueChange = { input ->
                                    if (input.all { it.isDigit() }) {
                                        targetInput = input
                                        validationError = null
                                    }
                                },
                                label = { Text("Custom Count") },
                                placeholder = { Text("Enter number of times") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zikar_target_input")
                            )
                        }
                    }

                    // 3. Frequency (Matches Habits Section)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Frequency",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(
                                    "DAILY" to "Daily",
                                    "WEEKDAYS" to "Weekdays",
                                    "WEEKLY" to "Weekly",
                                    "MONTHLY" to "Monthly",
                                    "YEARLY" to "Yearly",
                                    "CUSTOM" to "Custom"
                                ).forEach { (key, label) ->
                                    val isSel = selectedFrequency == key
                                    FilterChip(
                                        selected = isSel,
                                        onClick = { selectedFrequency = key },
                                        label = {
                                            Text(
                                                text = label,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BrandViolet.copy(alpha = 0.18f),
                                            selectedLabelColor = BrandViolet
                                        )
                                    )
                                }
                            }

                            // Custom interval controls
                            AnimatedVisibility(visible = selectedFrequency == "CUSTOM") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Every", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        OutlinedTextField(
                                            value = customRepeatValue,
                                            onValueChange = { if (it.all { ch -> ch.isDigit() }) customRepeatValue = it },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.width(72.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            listOf("days", "weeks", "months", "years").forEach { unit ->
                                                val sel = customRepeatUnit == unit
                                                FilterChip(
                                                    selected = sel,
                                                    onClick = { customRepeatUnit = unit },
                                                    label = { Text(unit.replaceFirstChar { it.uppercase() }, fontSize = 12.sp) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = BrandViolet.copy(alpha = 0.18f),
                                                        selectedLabelColor = BrandViolet
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Days of week selector for Weekly or Custom-weeks
                            AnimatedVisibility(
                                visible = selectedFrequency == "WEEKLY" ||
                                    (selectedFrequency == "CUSTOM" && customRepeatUnit == "weeks")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Repeat on Days",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { day ->
                                            val isDaySelected = selectedDaysOfWeek.contains(day)
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isDaySelected) BrandViolet
                                                        else MaterialTheme.colorScheme.surfaceVariant
                                                    )
                                                    .clickable {
                                                        selectedDaysOfWeek = if (isDaySelected) {
                                                            selectedDaysOfWeek - day
                                                        } else {
                                                            selectedDaysOfWeek + day
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = day.take(2),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDaySelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Reminder Time(s) (Matches Habits Section)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                                Column {
                                    Text(
                                        text = "Reminder Time",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Get a mobile notification on scheduled days",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                                Switch(
                                    checked = remindMe,
                                    onCheckedChange = { checked ->
                                        remindMe = checked
                                        if (checked && reminderTimes.isEmpty()) {
                                            openTimePicker(null)
                                        }
                                    }
                                )
                            }

                            if (reminderTimes.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    reminderTimes.forEachIndexed { idx, time ->
                                        AssistChip(
                                            onClick = { openTimePicker(idx) },
                                            label = { Text(time, fontWeight = FontWeight.SemiBold) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Alarm,
                                                    contentDescription = null,
                                                    tint = BrandViolet,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = {
                                                        val updated = reminderTimes.toMutableList().apply { removeAt(idx) }
                                                        reminderTimes = updated
                                                        if (updated.isEmpty()) remindMe = false
                                                    },
                                                    modifier = Modifier.size(20.dp)
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = "Remove time", modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            TextButton(
                                onClick = { openTimePicker(null) },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("add_zikar_reminder_time_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = BrandViolet, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Reminder Time", color = BrandViolet, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Bottom Docked Save Bar (Always 16dp above system nav bars & glides above keyboard)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                                .safeBottomActionBarPadding(extraBottom = APP_SAFE_BOTTOM_GAP, liftWithKeyboard = true),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Cancel")
                        }

                        Button(
                            onClick = {
                                val cleanedZikar = zikarText.trim()
                                val parsedTarget = targetInput.toIntOrNull() ?: 0
                                if (cleanedZikar.isEmpty()) {
                                    validationError = "Please paste or enter your Zikar text."
                                    return@Button
                                }
                                if (parsedTarget <= 0) {
                                    validationError = "Please enter a target count of at least 1."
                                    return@Button
                                }

                                val repeatTypeVal = selectedFrequency.lowercase(Locale.US)
                                val customVal = if (repeatTypeVal == "custom") {
                                    (customRepeatValue.toIntOrNull() ?: 1).coerceAtLeast(1)
                                } else 1
                                val customUnit = when (repeatTypeVal) {
                                    "custom" -> customRepeatUnit
                                    "weekly" -> "weeks"
                                    "monthly" -> "months"
                                    "yearly" -> "years"
                                    else -> "days"
                                }
                                val customDays = when {
                                    repeatTypeVal == "weekdays" -> "Mon,Tue,Wed,Thu,Fri"
                                    (repeatTypeVal == "weekly" || (repeatTypeVal == "custom" && customRepeatUnit == "weeks")) &&
                                        selectedDaysOfWeek.isNotEmpty() -> selectedDaysOfWeek.joinToString(",")
                                    else -> null
                                }

                                val todayStr = TrackWiseUtils.getTodayString()
                                val baseItem = existingZikar?.copy(
                                    title = titleText.trim(),
                                    zikarText = cleanedZikar,
                                    targetCount = parsedTarget,
                                    repeatType = repeatTypeVal,
                                    customRepeatValue = customVal,
                                    customRepeatUnit = customUnit,
                                    customRepeatDaysOfWeek = customDays,
                                    remindMe = remindMe && reminderTimes.isNotEmpty(),
                                    reminderTime = if (remindMe && reminderTimes.isNotEmpty()) reminderTimes.joinToString(", ") else null
                                ) ?: TasbihZikarItem(
                                    id = "zikar_${UUID.randomUUID()}",
                                    title = titleText.trim(),
                                    zikarText = cleanedZikar,
                                    targetCount = parsedTarget,
                                    currentCount = 0,
                                    lastPeriodKey = todayStr,
                                    repeatType = repeatTypeVal,
                                    customRepeatValue = customVal,
                                    customRepeatUnit = customUnit,
                                    customRepeatDaysOfWeek = customDays,
                                    startDate = todayStr,
                                    remindMe = remindMe && reminderTimes.isNotEmpty(),
                                    reminderTime = if (remindMe && reminderTimes.isNotEmpty()) reminderTimes.joinToString(", ") else null,
                                    isPreset = false
                                )

                                val normalized = baseItem.copy(
                                    lastPeriodKey = TasbihZikarStore.getCurrentPeriodKey(baseItem, todayStr),
                                    currentCount = baseItem.currentCount.coerceAtMost(parsedTarget)
                                )
                                onSave(normalized)
                            },
                            modifier = Modifier
                                .weight(1.5f)
                                .heightIn(min = 48.dp)
                                .testTag("save_zikar_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandViolet),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (existingZikar == null) "Save Zikar" else "Update Zikar",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}
