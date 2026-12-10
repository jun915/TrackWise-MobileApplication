package com.example.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*
import com.example.utils.SoundChannel
import com.example.utils.SoundPreviewController
import com.example.utils.SoundStudioLibrary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SettingsSoundsStudioPage(
    viewModel: TrackWiseViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val alarmSound by viewModel.alarmSound.collectAsState()
    val alarmSoundLabel by viewModel.alarmSoundLabel.collectAsState()
    val medSound by viewModel.medSound.collectAsState()
    val medSoundLabel by viewModel.medSoundLabel.collectAsState()
    val reminderSound by viewModel.reminderSound.collectAsState()
    val reminderSoundLabel by viewModel.reminderSoundLabel.collectAsState()
    val taskSound by viewModel.taskSound.collectAsState()
    val taskSoundLabel by viewModel.taskSoundLabel.collectAsState()

    val vibrationEnabled by viewModel.vibrationEnabled.collectAsState()
    val hapticPreset by viewModel.hapticPreset.collectAsState()
    val vibrateOnTaskCompletion by viewModel.vibrateOnTaskCompletion.collectAsState()
    val vibrateOnSwipe by viewModel.vibrateOnSwipe.collectAsState()
    val vibrateOnNotification by viewModel.vibrateOnNotification.collectAsState()

    val quietHoursEnabled by viewModel.quietHoursEnabled.collectAsState()
    val quietHoursStart by viewModel.quietHoursStart.collectAsState()
    val quietHoursEnd by viewModel.quietHoursEnd.collectAsState()
    val quietHoursAllowMeds by viewModel.quietHoursAllowMeds.collectAsState()
    val snoozeMinutes by viewModel.notificationSnoozeMinutes.collectAsState()
    val use24HourTime by viewModel.use24HourTime.collectAsState()
    val notificationHealth by viewModel.notificationHealth.collectAsState()

    val previewPlayer = remember(context) { SoundPreviewController(context) }
    var playingKey by remember { mutableStateOf<String?>(null) }
    var activeLibraryChannel by remember { mutableStateOf<SoundChannel?>(null) }
    var pendingSystemPickerChannel by remember { mutableStateOf<SoundChannel?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            previewPlayer.stop()
        }
    }

    // Native Android System Ringtone Picker (Play-Policy compliant, zero permissions)
    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val channel = pendingSystemPickerChannel
        pendingSystemPickerChannel = null
        if (result.resultCode == Activity.RESULT_OK && channel != null) {
            @Suppress("DEPRECATION")
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri == null) {
                viewModel.setChannelSound(channel, "None", customLabel = "Silent (Muted)", playPreview = false)
            } else {
                val title = try {
                    RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)?.takeIf { it.isNotBlank() }
                        ?: "Custom Phone Ringtone"
                } catch (_: Exception) {
                    "Custom Phone Ringtone"
                }
                viewModel.setChannelSound(channel, pickedUri.toString(), customLabel = title, playPreview = true)
            }
        }
    }

    fun launchSystemRingtonePicker(channel: SoundChannel, currentVal: String) {
        pendingSystemPickerChannel = channel
        val existingUri = SoundStudioLibrary.resolveNotificationSoundUri(
            context = context,
            storedValue = currentVal,
            isAlarm = channel == SoundChannel.ALARM
        )
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, channel.ringtonePickerType)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select ${channel.title} Ringtone")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            if (existingUri != null) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
            }
        }
        try {
            ringtonePickerLauncher.launch(intent)
        } catch (_: Exception) {
            pendingSystemPickerChannel = null
            activeLibraryChannel = channel
        }
    }

    fun togglePreview(key: String, toneValue: String, isAlarm: Boolean) {
        if (playingKey == key) {
            previewPlayer.stop()
            playingKey = null
        } else {
            playingKey = key
            previewPlayer.play(toneValue, isAlarmStream = isAlarm) {
                if (playingKey == key) playingKey = null
            }
        }
    }

    fun currentSoundFor(channel: SoundChannel): Pair<String, String> = when (channel) {
        SoundChannel.ALARM -> alarmSound to alarmSoundLabel
        SoundChannel.MEDICATION -> medSound to medSoundLabel
        SoundChannel.REMINDER -> reminderSound to reminderSoundLabel
        SoundChannel.COMPLETION -> taskSound to taskSoundLabel
    }

    // Built-in & System Tone Library Modal
    val sheetChannel = activeLibraryChannel
    if (sheetChannel != null) {
        val (selectedVal, _) = currentSoundFor(sheetChannel)
        BuiltInToneLibraryDialog(
            channel = sheetChannel,
            selectedToneId = selectedVal,
            playingKey = playingKey,
            onPreviewToggle = { toneId ->
                togglePreview(
                    key = "lib_${sheetChannel.key}_$toneId",
                    toneValue = toneId,
                    isAlarm = sheetChannel == SoundChannel.ALARM
                )
            },
            onSelectTone = { toneId ->
                previewPlayer.stop()
                playingKey = null
                viewModel.setChannelSound(sheetChannel, toneId, customLabel = "", playPreview = true)
                activeLibraryChannel = null
            },
            onPickFromPhone = {
                previewPlayer.stop()
                playingKey = null
                activeLibraryChannel = null
                launchSystemRingtonePicker(sheetChannel, selectedVal)
            },
            onDismiss = {
                previewPlayer.stop()
                playingKey = null
                activeLibraryChannel = null
            }
        )
    }

    val themeColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Per-Channel Ringtones & Alert Sounds (4 Distinct Channels)
        SettingsStudioSectionCard(
            overline = "ALERT CHANNELS",
            title = "Ringtones & Alert Sounds",
            icon = Icons.Rounded.LibraryMusic,
            tint = themeColor,
            trailingBadge = "4 Channels"
        ) {
            Text(
                text = "Assign distinct built-in chimes or pick any ringtone from your phone. Tap Play to audition instantly.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            val channelStyles = listOf(
                Triple(SoundChannel.ALARM, Icons.Rounded.Alarm, BrandRose),
                Triple(SoundChannel.MEDICATION, Icons.Rounded.Medication, BrandCyan),
                Triple(SoundChannel.REMINDER, Icons.Rounded.NotificationsActive, BrandIndigo),
                Triple(SoundChannel.COMPLETION, Icons.Rounded.TaskAlt, BrandGreen)
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                channelStyles.forEach { (channel, icon, accent) ->
                    val (storedVal, storedLabel) = currentSoundFor(channel)
                    val displayName = remember(storedVal, storedLabel) {
                        SoundStudioLibrary.resolveDisplayName(context, storedVal, storedLabel)
                    }
                    val playKey = "channel_${channel.key}"
                    val isPlaying = playingKey == playKey
                    val isSilent = storedVal.equals("None", ignoreCase = true)

                    SoundChannelStudioCard(
                        channel = channel,
                        icon = icon,
                        accent = accent,
                        toneDisplayName = displayName,
                        isCustomPhoneTone = SoundStudioLibrary.isCustomUri(storedVal),
                        isSilent = isSilent,
                        isPlaying = isPlaying,
                        onTogglePlay = {
                            if (!isSilent) {
                                togglePreview(playKey, storedVal, channel == SoundChannel.ALARM)
                            }
                        },
                        onOpenLibrary = { activeLibraryChannel = channel },
                        onOpenPhonePicker = { launchSystemRingtonePicker(channel, storedVal) }
                    )
                }
            }
        }

        // 2. Quiet Hours & Smart Snooze
        SettingsStudioSectionCard(
            overline = "REST & TIMING",
            title = "Quiet Hours & Snooze",
            icon = Icons.Rounded.Bedtime,
            tint = BrandViolet,
            trailingBadge = if (quietHoursEnabled) "Active" else "Off"
        ) {
            SettingsToggleRow(
                icon = Icons.Rounded.DoNotDisturbOn,
                iconTint = BrandViolet,
                title = "Mute alerts during Quiet Hours",
                subtitle = "Silence non-urgent notifications while you sleep",
                checked = quietHoursEnabled,
                onCheckedChange = { viewModel.setQuietHoursEnabled(it) },
                testTagName = "sounds_quiet_hours_toggle"
            )

            AnimatedVisibility(visible = quietHoursEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioTimeChip(
                            label = "Starts",
                            time24 = quietHoursStart,
                            use24Hour = use24HourTime,
                            onClick = {
                                val parts = quietHoursStart.split(":")
                                android.app.TimePickerDialog(
                                    context,
                                    { _, h, m -> viewModel.setQuietHoursStart(String.format(Locale.US, "%02d:%02d", h, m)) },
                                    parts.getOrNull(0)?.toIntOrNull() ?: 22,
                                    parts.getOrNull(1)?.toIntOrNull() ?: 0,
                                    use24HourTime
                                ).show()
                            },
                            modifier = Modifier.weight(1f).testTag("sounds_quiet_start")
                        )
                        StudioTimeChip(
                            label = "Ends",
                            time24 = quietHoursEnd,
                            use24Hour = use24HourTime,
                            onClick = {
                                val parts = quietHoursEnd.split(":")
                                android.app.TimePickerDialog(
                                    context,
                                    { _, h, m -> viewModel.setQuietHoursEnd(String.format(Locale.US, "%02d:%02d", h, m)) },
                                    parts.getOrNull(0)?.toIntOrNull() ?: 7,
                                    parts.getOrNull(1)?.toIntOrNull() ?: 0,
                                    use24HourTime
                                ).show()
                            },
                            modifier = Modifier.weight(1f).testTag("sounds_quiet_end")
                        )
                    }

                    SettingsToggleRow(
                        icon = Icons.Rounded.MedicalServices,
                        iconTint = BrandRose,
                        title = "Allow Medication Alerts",
                        subtitle = "Critical medicine doses bypass Quiet Hours",
                        checked = quietHoursAllowMeds,
                        onCheckedChange = { viewModel.setQuietHoursAllowMeds(it) },
                        testTagName = "sounds_quiet_allow_meds"
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SMART SNOOZE DURATION",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.7.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 10, 15, 30).forEach { mins ->
                        val selected = snoozeMinutes == mins
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) themeColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.setNotificationSnoozeMinutes(mins) }
                                .testTag("sounds_snooze_${mins}m")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${mins}m",
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Vibration & Haptics Studio
        SettingsStudioSectionCard(
            overline = "TACTILE FEEDBACK",
            title = "Vibration & Haptics",
            icon = Icons.Rounded.Vibration,
            tint = BrandOrange,
            trailingBadge = if (vibrationEnabled) hapticPreset.replaceFirstChar { it.uppercase() } else "Off"
        ) {
            SettingsToggleRow(
                icon = Icons.Rounded.Vibration,
                iconTint = BrandOrange,
                title = "Enable Haptics & Vibration",
                subtitle = "Tactile pulse for completions, swipes, and reminders",
                checked = vibrationEnabled,
                onCheckedChange = { viewModel.setVibrationEnabled(it) },
                testTagName = "sounds_haptics_master"
            )

            AnimatedVisibility(visible = vibrationEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "HAPTIC STRENGTH PRESET (TAP TO FEEL)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.6.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("light" to "Light", "balanced" to "Balanced", "strong" to "Strong").forEach { (key, label) ->
                                val selected = hapticPreset == key
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) BrandOrange else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.setHapticPreset(key) }
                                        .testTag("sounds_haptic_preset_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                    SettingsToggleRow(
                        icon = Icons.Rounded.CheckCircle,
                        iconTint = BrandGreen,
                        title = "Completion Pulse",
                        subtitle = "Vibrate when checking off tasks or habits",
                        checked = vibrateOnTaskCompletion,
                        onCheckedChange = { viewModel.setVibrateOnTaskCompletion(it) }
                    )
                    SettingsToggleRow(
                        icon = Icons.Rounded.Swipe,
                        iconTint = BrandCyan,
                        title = "Gesture Swipe Pulse",
                        subtitle = "Subtle buzz on card swipes and sliders",
                        checked = vibrateOnSwipe,
                        onCheckedChange = { viewModel.setVibrateOnSwipe(it) }
                    )
                    SettingsToggleRow(
                        icon = Icons.Rounded.NotificationsActive,
                        iconTint = BrandIndigo,
                        title = "Notification Vibration",
                        subtitle = "Vibrate when scheduled alerts arrive",
                        checked = vibrateOnNotification,
                        onCheckedChange = { viewModel.setVibrateOnNotification(it) }
                    )
                }
            }
        }

        // 4. Notification Delivery Health Diagnostics
        NotificationHealthCheckerCard(
            health = notificationHealth,
            themeColor = themeColor,
            onRefresh = { viewModel.refreshNotificationHealth() },
            onSendInstantTest = { viewModel.sendTestNotification() },
            onSendDelayedAlarmTest = { viewModel.sendDelayedBackgroundTestAlarm() },
            onRescheduleAll = { viewModel.rescheduleAllNotificationsNow() }
        )
    }
}

@Composable
private fun SoundChannelStudioCard(
    channel: SoundChannel,
    icon: ImageVector,
    accent: Color,
    toneDisplayName: String,
    isCustomPhoneTone: Boolean,
    isSilent: Boolean,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPhonePicker: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
        border = BorderStroke(
            width = if (isPlaying) 1.5.dp else 1.dp,
            color = if (isPlaying) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sound_channel_card_${channel.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = channel.title, tint = accent, modifier = Modifier.size(20.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = channel.subtitle,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Instant Play / Stop Preview Button (48dp touch target)
                Surface(
                    shape = CircleShape,
                    color = if (isSilent) MaterialTheme.colorScheme.surfaceVariant else if (isPlaying) accent else accent.copy(alpha = 0.16f),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isSilent, onClick = onTogglePlay)
                        .testTag("sound_preview_${channel.key}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isSilent -> Icons.Rounded.VolumeOff
                                isPlaying -> Icons.Rounded.Stop
                                else -> Icons.Rounded.PlayArrow
                            },
                            contentDescription = if (isPlaying) "Stop preview" else "Preview ${channel.title}",
                            tint = when {
                                isSilent -> MaterialTheme.colorScheme.outline
                                isPlaying -> Color.White
                                else -> accent
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Current Assigned Tone Badge + Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenLibrary)
                        .testTag("sound_library_${channel.key}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isCustomPhoneTone) Icons.Rounded.PhoneAndroid else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = toneDisplayName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isCustomPhoneTone) "Phone ringtone • Tap for library" else "Tap to change tone",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }

                FilledTonalButton(
                    onClick = onOpenPhonePicker,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sound_phone_picker_${channel.key}")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = "Pick phone ringtone", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Phone", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BuiltInToneLibraryDialog(
    channel: SoundChannel,
    selectedToneId: String,
    playingKey: String?,
    onPreviewToggle: (String) -> Unit,
    onSelectTone: (String) -> Unit,
    onPickFromPhone: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .fillMaxHeight(0.80f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${channel.title} Library",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Audition built-in & device tones or pick a custom phone ringtone",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close tone library")
                    }
                }

                // Quick Phone Ringtone Picker Banner
                OutlinedButton(
                    onClick = onPickFromPhone,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("library_pick_phone_ringtone")
                ) {
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Browse All Phone Ringtones (System Picker)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SoundStudioLibrary.builtInTones, key = { it.id }) { tone ->
                        val isSelected = selectedToneId.equals(tone.id, ignoreCase = true)
                        val isPlaying = playingKey == "lib_${channel.key}_${tone.id}"
                        val isSilent = tone.id.equals("None", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectTone(tone.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSilent) MaterialTheme.colorScheme.surfaceVariant
                                    else if (isPlaying) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isSilent) { onPreviewToggle(tone.id) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = when {
                                                isSilent -> Icons.Rounded.VolumeOff
                                                isPlaying -> Icons.Rounded.Stop
                                                else -> Icons.Rounded.PlayArrow
                                            },
                                            contentDescription = "Preview ${tone.displayName}",
                                            tint = if (isPlaying) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = tone.displayName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                                        ) {
                                            Text(
                                                text = tone.category,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = tone.description,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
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
private fun StudioTimeChip(
    label: String,
    time24: String,
    use24Hour: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formatted = remember(time24, use24Hour) {
        if (use24Hour) time24 else {
            try {
                val parsed = SimpleDateFormat("HH:mm", Locale.US).parse(time24)
                if (parsed != null) SimpleDateFormat("h:mm a", Locale.US).format(parsed) else time24
            } catch (_: Exception) {
                time24
            }
        }
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = formatted, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
