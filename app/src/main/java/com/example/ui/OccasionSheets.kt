package com.example.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.BirthdayEntity
import com.example.ui.theme.BackgroundPresets
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandRose
import com.example.ui.theme.BrandViolet
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OccasionDetailSheet(
    entity: BirthdayEntity,
    info: OccasionCountdownInfo,
    prepTasks: List<OccasionPrepTask>,
    onDismiss: () -> Unit,
    onSendWish: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    onAddPrepTask: (String) -> Unit,
    onTogglePrepTask: (String) -> Unit,
    onDeletePrepTask: (String) -> Unit,
    onAddStarterPrepTasks: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val type = info.parsedCategory.type
    val theme = resolveOccasionTheme(entity.customBgImage, type)
    val scenicUrl = entity.customBgImage?.takeIf { isScenicImageUrl(it) }
    val fontFamily = resolveOccasionFontFamily(entity.customFontStyle)
    var newPrepText by remember { mutableStateOf("") }

    val activeReminders = remember(entity.remindMe, entity.reminderOptions) {
        if (!entity.remindMe) emptyList()
        else entity.reminderOptions
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() && !it.equals("None", ignoreCase = true) }
            .orEmpty()
            .ifEmpty { listOf("On the day (9AM)") }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Themed Hero Banner
            Card(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(theme.colors))
                ) {
                    if (scenicUrl != null) {
                        AsyncImage(
                            model = BackgroundPresets.getOptimizedUnsplashUrl(scenicUrl, width = 900),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.54f))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.22f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (info.isCountUp) Icons.Rounded.Schedule else type.icon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${type.shortLabel} • ${info.parsedCategory.relationship.label}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close details", tint = Color.White)
                            }
                        }

                        Text(
                            text = entity.name,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = fontFamily,
                            color = Color.White
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.24f)
                            ) {
                                Text(
                                    text = info.formattedDate,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            info.milestoneBadge?.let { badge ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.26f)
                                ) {
                                    Text(
                                        text = badge,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Live Breakdown Tiles: Months / Weeks / Days
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DetailCountdownTile(
                                value = if (info.isToday) "🎉" else info.daysValue.toString(),
                                label = if (info.isToday) "TODAY" else if (info.isCountUp) "TOTAL DAYS" else "DAYS LEFT",
                                modifier = Modifier.weight(1.2f)
                            )
                            DetailCountdownTile(
                                value = info.monthsPart.toString(),
                                label = "MONTHS",
                                modifier = Modifier.weight(1f)
                            )
                            DetailCountdownTile(
                                value = info.weeksPart.toString(),
                                label = "WEEKS",
                                modifier = Modifier.weight(1f)
                            )
                            DetailCountdownTile(
                                value = info.remainingDaysPart.toString(),
                                label = "DAYS",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Quick Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailActionButton(
                    icon = Icons.Rounded.Send,
                    label = "Wish",
                    tint = BrandRose,
                    filled = true,
                    onClick = onSendWish,
                    testTagName = "occasion_detail_wish_btn",
                    modifier = Modifier.weight(1.2f)
                )
                DetailActionButton(
                    icon = Icons.Rounded.PushPin,
                    label = if (entity.isPinned) "Pinned" else "Pin",
                    tint = BrandAmber,
                    filled = entity.isPinned,
                    onClick = onTogglePin,
                    testTagName = "occasion_detail_pin_btn",
                    modifier = Modifier.weight(1f)
                )
                DetailActionButton(
                    icon = Icons.Rounded.Edit,
                    label = "Edit",
                    tint = BrandIndigo,
                    filled = false,
                    onClick = onEdit,
                    testTagName = "occasion_detail_edit_btn",
                    modifier = Modifier.weight(1f)
                )
                DetailActionButton(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete",
                    tint = BrandRose,
                    filled = false,
                    onClick = onDeleteRequest,
                    testTagName = "occasion_detail_delete_btn",
                    modifier = Modifier.weight(1f)
                )
            }

            // Gift Idea & Preparation Checklist Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checklist,
                                contentDescription = null,
                                tint = BrandIndigo,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Gift & Prep Checklist",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (prepTasks.isNotEmpty()) {
                            val done = prepTasks.count { it.isDone }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (done == prepTasks.size) BrandGreen.copy(alpha = 0.16f) else BrandIndigo.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "$done/${prepTasks.size} Ready",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (done == prepTasks.size) BrandGreen else BrandIndigo,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Gift Idea Note if saved
                    if (!entity.giftIdea.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BrandAmber.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CardGiftcard,
                                    contentDescription = "Gift idea",
                                    tint = BrandAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = entity.giftIdea,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Starter checklist button if empty
                    if (prepTasks.isEmpty()) {
                        OutlinedButton(
                            onClick = onAddStarterPrepTasks,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("occasion_detail_add_starter_prep")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Starter Prep Steps", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            prepTasks.forEach { task ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onTogglePrepTask(task.id) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (task.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = if (task.isDone) "Completed" else "Pending",
                                            tint = if (task.isDone) BrandGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = task.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onDeletePrepTask(task.id) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove step",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Inline add prep step
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newPrepText,
                            onValueChange = { newPrepText = it },
                            placeholder = { Text("Add prep step (e.g. Wrap gift)...", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (newPrepText.isNotBlank()) {
                                        onAddPrepTask(newPrepText)
                                        newPrepText = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("occasion_prep_input")
                        )
                        Surface(
                            onClick = {
                                if (newPrepText.isNotBlank()) {
                                    onAddPrepTask(newPrepText)
                                    newPrepText = ""
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("occasion_prep_add_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add prep step", tint = Color.White)
                            }
                        }
                    }
                }
            }

            // Active Reminders Summary Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (activeReminders.isNotEmpty()) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = if (activeReminders.isNotEmpty()) BrandGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (activeReminders.isNotEmpty()) "Scheduled Alerts (${entity.reminderTime ?: "09:00"})" else "Reminders Off",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(onClick = onEdit) {
                            Text("Adjust", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (activeReminders.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activeReminders.forEach { rem ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = BrandGreen.copy(alpha = 0.13f)
                                ) {
                                    Text(
                                        text = rem,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandGreen,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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

@Composable
private fun DetailCountdownTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Text(
                text = label,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DetailActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    filled: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (filled) tint else tint.copy(alpha = 0.11f),
        border = if (filled) null else BorderStroke(1.dp, tint.copy(alpha = 0.25f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTagName)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (filled) Color.White else tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (filled) Color.White else tint,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OccasionWishSheet(
    entity: BirthdayEntity,
    info: OccasionCountdownInfo,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val wishesMap = remember(entity, info) { generateOccasionWishes(entity, info) }
    var selectedTone by remember { mutableStateOf(WishTone.WARM) }
    var messageText by remember(entity, info) {
        mutableStateOf(wishesMap[WishTone.WARM].orEmpty())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wish Studio",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Crafted for ${info.cleanPersonName} • ${info.parsedCategory.type.shortLabel}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close wish studio")
                }
            }

            // Tone Picker Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WishTone.entries.forEach { tone ->
                    val selected = selectedTone == tone
                    Surface(
                        onClick = {
                            selectedTone = tone
                            messageText = wishesMap[tone].orEmpty()
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) BrandRose else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("occasion_wish_tone_${tone.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = tone.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                label = { Text("Customize Your Message") },
                minLines = 4,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("occasion_wish_message_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(messageText))
                        Toast.makeText(context, "Wish copied to clipboard", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    enabled = messageText.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("occasion_wish_copy_btn")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, messageText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Send Wish"))
                        onDismiss()
                    },
                    enabled = messageText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRose),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("occasion_wish_share_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Wish", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OccasionEditorSheet(
    existingOccasion: BirthdayEntity?,
    prefillTemplate: OccasionQuickTemplate?,
    onDismiss: () -> Unit,
    onSave: (BirthdayEntity) -> Unit,
    onRequestDelete: (() -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary

    val parsedExisting = remember(existingOccasion) {
        existingOccasion?.let { parseOccasionCategory(it.category) }
    }

    var selectedType by remember(existingOccasion, prefillTemplate) {
        mutableStateOf(parsedExisting?.type ?: prefillTemplate?.type ?: OccasionType.BIRTHDAY)
    }
    var name by remember(existingOccasion) {
        mutableStateOf(existingOccasion?.let { stripOccasionSuffix(it.name) } ?: "")
    }
    var relationship by remember(existingOccasion, prefillTemplate) {
        mutableStateOf(parsedExisting?.relationship ?: prefillTemplate?.relationship ?: OccasionRelationship.FAMILY)
    }
    var calendarType by remember(existingOccasion) {
        mutableStateOf(parsedExisting?.calendarType ?: "Gregorian")
    }
    var countingMode by remember(existingOccasion, prefillTemplate) {
        mutableStateOf(existingOccasion?.countingMode ?: prefillTemplate?.countingMode ?: "Count Down")
    }

    // Parse initial date components
    val todayCal = remember { Calendar.getInstance() }
    val initParts = remember(existingOccasion) {
        existingOccasion?.date?.split("-").orEmpty()
    }
    var includeYear by remember(existingOccasion) {
        mutableStateOf(
            if (existingOccasion != null) initParts.size == 3 else true
        )
    }
    var pickedYear by remember(existingOccasion) {
        mutableStateOf(
            if (initParts.size == 3) initParts[0].toIntOrNull() ?: todayCal.get(Calendar.YEAR)
            else todayCal.get(Calendar.YEAR)
        )
    }
    var pickedMonth by remember(existingOccasion) {
        mutableStateOf(
            when (initParts.size) {
                3 -> initParts[1].toIntOrNull() ?: (todayCal.get(Calendar.MONTH) + 1)
                2 -> initParts[0].toIntOrNull() ?: (todayCal.get(Calendar.MONTH) + 1)
                else -> todayCal.get(Calendar.MONTH) + 1
            }
        )
    }
    var pickedDay by remember(existingOccasion) {
        mutableStateOf(
            when (initParts.size) {
                3 -> initParts[2].toIntOrNull() ?: todayCal.get(Calendar.DAY_OF_MONTH)
                2 -> initParts[1].toIntOrNull() ?: todayCal.get(Calendar.DAY_OF_MONTH)
                else -> todayCal.get(Calendar.DAY_OF_MONTH)
            }
        )
    }

    var remindMe by remember(existingOccasion, prefillTemplate) {
        mutableStateOf(existingOccasion?.remindMe ?: true)
    }
    var selectedReminders by remember(existingOccasion, prefillTemplate) {
        val existingSet = existingOccasion?.reminderOptions
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() && !it.equals("None", ignoreCase = true) }
            ?.toSet()
            .orEmpty()
        mutableStateOf(
            when {
                existingSet.isNotEmpty() -> existingSet
                existingOccasion != null && existingOccasion.remindMe -> setOf("On the day (9AM)")
                prefillTemplate != null -> prefillTemplate.defaultReminders
                else -> setOf("On the day (9AM)", "1 day early (9AM)")
            }
        )
    }
    var reminderTime by remember(existingOccasion) {
        mutableStateOf(existingOccasion?.reminderTime?.ifBlank { "09:00" } ?: "09:00")
    }
    var giftIdea by remember(existingOccasion) {
        mutableStateOf(existingOccasion?.giftIdea ?: "")
    }
    var customBgImage by remember(existingOccasion, prefillTemplate) {
        val initTheme = existingOccasion?.customBgImage
            ?: "grad:${(prefillTemplate?.type ?: OccasionType.BIRTHDAY).defaultThemeId}"
        mutableStateOf(initTheme)
    }
    var bgManuallyPicked by remember(existingOccasion) {
        mutableStateOf(existingOccasion != null)
    }
    var themeStudioTab by remember { mutableStateOf(0) } // 0 = Gradients, 1 = Scenic
    var fontStyle by remember(existingOccasion) {
        mutableStateOf(existingOccasion?.customFontStyle ?: "Default")
    }

    val formattedStoredDate = if (includeYear || countingMode == "Count Up") {
        String.format(Locale.US, "%04d-%02d-%02d", pickedYear, pickedMonth, pickedDay)
    } else {
        String.format(Locale.US, "%02d-%02d", pickedMonth, pickedDay)
    }
    val previewDateLabel = formatOccasionDisplayDate(formattedStoredDate, calendarType)
    val previewTheme = resolveOccasionTheme(customBgImage, selectedType)
    val previewScenicUrl = customBgImage.takeIf { isScenicImageUrl(it) }
    val previewFont = resolveOccasionFontFamily(fontStyle)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (existingOccasion == null) "New Occasion" else "Edit Occasion",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Customize date, reminders & live card theme",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }

            // Live Card Preview
            Card(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(previewTheme.colors))
                ) {
                    if (previewScenicUrl != null) {
                        AsyncImage(
                            model = BackgroundPresets.getOptimizedUnsplashUrl(previewScenicUrl, width = 720),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.48f))
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (countingMode == "Count Up") Icons.Rounded.Schedule else selectedType.icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name.trim().ifBlank { prefillTemplate?.label ?: selectedType.label },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = previewFont,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$previewDateLabel • ${relationship.label} • $countingMode",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Name Field
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Person or Event Name") },
                placeholder = { Text(prefillTemplate?.nameHint ?: "e.g. Sarah, Parents, Summer Trip") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("occasion_editor_name_input")
            )

            // Occasion Type 2-Column Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Occasion Type",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OccasionType.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { type ->
                            val selected = selectedType == type
                            Surface(
                                onClick = {
                                    selectedType = type
                                    if (!bgManuallyPicked) {
                                        customBgImage = "grad:${type.defaultThemeId}"
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) type.tint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) type.tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp)
                                    .testTag("occasion_editor_type_${type.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = type.icon,
                                        contentDescription = null,
                                        tint = type.tint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = type.shortLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) type.tint else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = type.tint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Relationship Tag Pills
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Relationship Tag",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OccasionRelationship.entries.forEach { rel ->
                        val selected = relationship == rel
                        Surface(
                            onClick = { relationship = rel },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) rel.tint else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("occasion_editor_rel_${rel.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = rel.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Date & Counting Mode Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Date Picker Row
                    Surface(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    pickedYear = y
                                    pickedMonth = m + 1
                                    pickedDay = d
                                },
                                pickedYear,
                                (pickedMonth - 1).coerceIn(0, 11),
                                pickedDay.coerceIn(1, 31)
                            ).show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("occasion_editor_pick_date_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = primary)
                                Column {
                                    Text(
                                        text = "Occasion Date",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = previewDateLabel,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Text(
                                text = "Change",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = primary
                            )
                        }
                    }

                    // Include Year Toggle (for Turning Age / Anniversary Year)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Include Year (Age / Milestone)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Calculates turning age or anniversary years",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = includeYear || countingMode == "Count Up",
                            onCheckedChange = { includeYear = it },
                            enabled = countingMode != "Count Up",
                            modifier = Modifier.testTag("occasion_editor_include_year_toggle")
                        )
                    }

                    // Count Down vs Count Up
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Count Down" to "Upcoming Event", "Count Up" to "Days Since").forEach { (mode, desc) ->
                            val active = countingMode == mode
                            Surface(
                                onClick = {
                                    countingMode = mode
                                    if (mode == "Count Up") includeYear = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) BrandViolet.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) BrandViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("occasion_editor_mode_${mode.lowercase().replace(" ", "_")}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = mode,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (active) BrandViolet else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = desc,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Calendar Type Toggle (Gregorian / Urdu Hijri)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Calendar",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Gregorian", "Urdu").forEach { calOpt ->
                                val active = calendarType == calOpt
                                Surface(
                                    onClick = { calendarType = calOpt },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, if (active) primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = if (calOpt == "Urdu") "Hijri / Urdu" else "Gregorian",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Smart Multi-Day Reminder Presets Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = BrandGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Smart Reminders",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Select one or more advance alerts",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = remindMe,
                            onCheckedChange = { remindMe = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = BrandGreen),
                            modifier = Modifier.testTag("occasion_editor_remind_toggle")
                        )
                    }

                    AnimatedVisibility(visible = remindMe) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OccasionReminderPresets.forEach { preset ->
                                    val checked = selectedReminders.contains(preset.token)
                                    Surface(
                                        onClick = {
                                            selectedReminders = if (checked && selectedReminders.size > 1) {
                                                selectedReminders - preset.token
                                            } else {
                                                selectedReminders + preset.token
                                            }
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (checked) BrandGreen else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (checked) BrandGreen else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .testTag("occasion_reminder_preset_${preset.shortLabel.lowercase().replace(" ", "_")}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (checked) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Text(
                                                text = preset.shortLabel,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (checked) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            // Reminder Time Picker
                            Surface(
                                onClick = {
                                    val tParts = reminderTime.split(":")
                                    val h = tParts.getOrNull(0)?.toIntOrNull() ?: 9
                                    val m = tParts.getOrNull(1)?.toIntOrNull() ?: 0
                                    TimePickerDialog(
                                        context,
                                        { _, selH, selM ->
                                            reminderTime = String.format(Locale.US, "%02d:%02d", selH, selM)
                                        },
                                        h,
                                        m,
                                        true
                                    ).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = BrandGreen, modifier = Modifier.size(17.dp))
                                        Text("Alert Time", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(
                                        text = reminderTime,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BrandGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Gift Idea / Note Field
            OutlinedTextField(
                value = giftIdea,
                onValueChange = { giftIdea = it },
                label = { Text("Gift Idea or Celebration Note (Optional)") },
                placeholder = { Text("e.g. Watch, handwritten letter, dinner spot") },
                leadingIcon = {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = BrandAmber)
                },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("occasion_editor_gift_input")
            )

            // Card Theme Studio
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Card Theme Studio",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "Gradients", 1 to "Scenic").forEach { (idx, lbl) ->
                                val active = themeStudioTab == idx
                                Surface(
                                    onClick = { themeStudioTab = idx },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) primary else MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (themeStudioTab == 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OccasionCardThemes.forEach { grad ->
                                val selected = customBgImage == grad.storageKey
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(grad.colors))
                                            .clickable {
                                                customBgImage = grad.storageKey
                                                bgManuallyPicked = true
                                            }
                                            .testTag("occasion_theme_grad_${grad.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected gradient",
                                                    tint = grad.colors.first(),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = grad.name.substringBefore(" "),
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        val scenicSample = remember { BackgroundPresets.allPresets.take(12) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            scenicSample.forEachIndexed { idx, url ->
                                val selected = customBgImage == url
                                Surface(
                                    onClick = {
                                        customBgImage = url
                                        bgManuallyPicked = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                    ),
                                    modifier = Modifier
                                        .size(width = 74.dp, height = 52.dp)
                                        .testTag("occasion_theme_scenic_$idx")
                                ) {
                                    Box {
                                        AsyncImage(
                                            model = BackgroundPresets.getOptimizedUnsplashUrl(url, isThumb = true),
                                            contentDescription = "Scenic backdrop",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.matchParentSize()
                                        )
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .background(Color.Black.copy(alpha = 0.35f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Card Font Style Pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OccasionFontStyles.forEach { style ->
                            val active = fontStyle == style
                            Surface(
                                onClick = { fontStyle = style },
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (active) primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                                )
                            ) {
                                Text(
                                    text = style,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = resolveOccasionFontFamily(style),
                                    color = if (active) primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Save / Delete Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onRequestDelete != null) {
                    OutlinedButton(
                        onClick = onRequestDelete,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandRose.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandRose),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("occasion_editor_delete_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete occasion")
                    }
                }

                Button(
                    onClick = {
                        val cleanedName = name.trim()
                        if (cleanedName.isNotEmpty()) {
                            val encodedCategory = encodeOccasionCategory(selectedType, relationship, calendarType)
                            val reminderOptionsStr = if (remindMe && selectedReminders.isNotEmpty()) {
                                selectedReminders.joinToString(",")
                            } else {
                                "None"
                            }
                            val entity = (existingOccasion ?: BirthdayEntity(
                                id = "birthday-${System.currentTimeMillis()}",
                                userId = "",
                                name = cleanedName,
                                date = formattedStoredDate
                            )).copy(
                                name = cleanedName,
                                date = formattedStoredDate,
                                giftIdea = giftIdea.trim().ifBlank { null },
                                category = encodedCategory,
                                remindMe = remindMe,
                                reminderTime = reminderTime,
                                reminderOptions = reminderOptionsStr,
                                countingMode = countingMode,
                                customBgImage = customBgImage,
                                customFontStyle = fontStyle,
                                repeatPattern = if (selectedType == OccasionType.EVENT && countingMode == "Count Down") "None" else "Yearly"
                            )
                            onSave(entity)
                        }
                    },
                    enabled = name.trim().isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("occasion_editor_save_btn")
                ) {
                    Icon(
                        imageVector = if (existingOccasion == null) Icons.Rounded.Add else Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (existingOccasion == null) "Save Occasion" else "Update Occasion",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
