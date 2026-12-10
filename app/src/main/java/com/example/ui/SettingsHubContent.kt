package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandRose
import com.example.ui.theme.BrandViolet
import com.example.ui.theme.resolveThemePreset

internal enum class SettingsDestination(
    val title: String,
    val subtitle: String,
    val tag: String
) {
    HUB("Settings", "Themes, sounds, backups & daily defaults", "hub"),
    APPEARANCE("Appearance & Theme Studio", "Curated palettes, AMOLED, Material You & canvas", "appearance"),
    SOUNDS("Sounds & Ringtones Studio", "Per-channel tones, Quiet Hours & haptics", "sounds"),
    BACKUP("Backup & Google Drive", "Instant Drive save, OAuth sync & cloud restore", "backup"),
    DEFAULTS("Daily Defaults & Layout", "Goals, priority, clock format & shortcuts", "defaults"),
    ACCOUNT("Account & Data Safety", "Password, sign out & reset controls", "account"),
    ABOUT("About & Diagnostics", "App info, activity logs & guide", "about")
}

private data class SettingsSearchItem(
    val title: String,
    val subtitle: String,
    val keywords: String,
    val destination: SettingsDestination,
    val icon: ImageVector,
    val tint: Color
)

@Composable
internal fun SettingsHubScreen(
    viewModel: TrackWiseViewModel,
    onBack: () -> Unit,
    onImportClick: () -> Unit,
    onOpenBottomBarCustomizer: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var activeDestination by remember { mutableStateOf(SettingsDestination.HUB) }
    var searchQuery by remember { mutableStateOf("") }
    var showLogExplorer by remember { mutableStateOf(false) }
    var showClearDataConfirm by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val currentUser by viewModel.sessionUser.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val themeAccent by viewModel.appThemeSelection.collectAsState()
    val amoledDark by viewModel.amoledDarkEnabled.collectAsState()
    val dynamicColor by viewModel.dynamicColorEnabled.collectAsState()

    val alarmSoundLabel by viewModel.alarmSoundLabel.collectAsState()
    val quietHoursEnabled by viewModel.quietHoursEnabled.collectAsState()

    val googleDriveConnected by viewModel.googleDriveConnected.collectAsState()
    val googleDriveEmail by viewModel.googleDriveConnectedEmail.collectAsState()
    val safLinkedFolderLabel by viewModel.safLinkedFolderLabel.collectAsState()
    val autoBackupFreq by viewModel.autoBackupFrequency.collectAsState()

    val defaultTaskPriority by viewModel.defaultTaskPriority.collectAsState()
    val use24HourTime by viewModel.use24HourTime.collectAsState()
    val weekStartDay by viewModel.weekStartDay.collectAsState()

    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val activePreset = remember(themeAccent) { resolveThemePreset(themeAccent) }
    val primaryColor = MaterialTheme.colorScheme.primary

    BackHandler(enabled = activeDestination != SettingsDestination.HUB) {
        activeDestination = SettingsDestination.HUB
    }

    val searchIndex = remember(primaryColor) {
        listOf(
            SettingsSearchItem("Theme Studio & Live Preview", "Curated palettes with instant preview", "theme color palette accent violet ocean emerald sunset crimson midnight amber rose", SettingsDestination.APPEARANCE, Icons.Rounded.Palette, primaryColor),
            SettingsSearchItem("Light, Dark & System Mode", "Switch app brightness mode", "dark light mode brightness system night", SettingsDestination.APPEARANCE, Icons.Rounded.DarkMode, BrandViolet),
            SettingsSearchItem("True Black AMOLED Mode", "Pure #000000 surfaces for OLED screens", "amoled oled pure black battery dark", SettingsDestination.APPEARANCE, Icons.Rounded.SettingsBrightness, BrandIndigo),
            SettingsSearchItem("Material You Dynamic Colors", "Match your Android wallpaper colors", "material you dynamic wallpaper android 12 monet", SettingsDestination.APPEARANCE, Icons.Rounded.ColorLens, BrandCyan),
            SettingsSearchItem("Typography & Font Size", "Change font family and text scale", "font typography text size large serif rounded", SettingsDestination.APPEARANCE, Icons.Rounded.FormatSize, BrandAmber),
            SettingsSearchItem("Canvas Backgrounds & Gradients", "Solid tints, gradients, or custom photo", "background wallpaper gradient image photo canvas", SettingsDestination.APPEARANCE, Icons.Rounded.Wallpaper, BrandGreen),

            SettingsSearchItem("Clock Alarm Ringtone", "Choose & preview alarm sound", "alarm ringtone clock sound tone audio wake", SettingsDestination.SOUNDS, Icons.Rounded.Alarm, BrandRose),
            SettingsSearchItem("Medication Alert Tone", "Distinct alert for tablet reminders", "medicine medication tablet pill ringtone alert", SettingsDestination.SOUNDS, Icons.Rounded.Medication, BrandGreen),
            SettingsSearchItem("Tasks & Habits Reminder Sound", "Notification tone for daily items", "task habit reminder notification tone sound", SettingsDestination.SOUNDS, Icons.Rounded.NotificationsActive, BrandIndigo),
            SettingsSearchItem("Completion Chime", "Audio feedback when finishing items", "chime complete success sound effect", SettingsDestination.SOUNDS, Icons.Rounded.MusicNote, BrandViolet),
            SettingsSearchItem("Quiet Hours & Med Override", "Mute alerts at night with safe overrides", "quiet hours sleep dnd mute schedule night", SettingsDestination.SOUNDS, Icons.Rounded.Bedtime, BrandViolet),
            SettingsSearchItem("Smart Snooze Duration", "Default snooze interval (5m to 30m)", "snooze delay minutes repeat alert", SettingsDestination.SOUNDS, Icons.Rounded.Snooze, BrandAmber),
            SettingsSearchItem("Haptics & Vibration Presets", "Light, Balanced, or Strong vibration", "haptics vibrate vibration feedback buzz", SettingsDestination.SOUNDS, Icons.Rounded.Vibration, BrandCyan),

            SettingsSearchItem("Save Backup to Google Drive", "Zero-setup Android Drive/Files export", "export save backup google drive json file saf", SettingsDestination.BACKUP, Icons.Rounded.CloudUpload, BrandGreen),
            SettingsSearchItem("Restore Backup from Drive / Files", "Preview and import JSON backup", "import restore backup json file recovery", SettingsDestination.BACKUP, Icons.Rounded.Restore, BrandIndigo),
            SettingsSearchItem("1-Tap Backup Folder Link", "Pin a folder for instant local/Drive saves", "folder saf quick backup link directory", SettingsDestination.BACKUP, Icons.Rounded.FolderOpen, BrandAmber),
            SettingsSearchItem("Google Drive OAuth Cloud Sync", "Direct Drive sync & cloud snapshots", "google drive oauth cloud sync sign in snapshots", SettingsDestination.BACKUP, Icons.Rounded.CloudSync, BrandViolet),
            SettingsSearchItem("Complete Activity Logs", "Inspect and copy every TrackWise record", "logs ledger history audit explorer", SettingsDestination.BACKUP, Icons.Rounded.History, BrandCyan),

            SettingsSearchItem("Daily Water Goal", "Adjust daily glasses hydration target", "water hydration glasses goal health target", SettingsDestination.DEFAULTS, Icons.Rounded.WaterDrop, BrandCyan),
            SettingsSearchItem("Default Task Priority", "Low, Medium, or High for new tasks", "task priority default high medium low", SettingsDestination.DEFAULTS, Icons.Rounded.Flag, BrandRose),
            SettingsSearchItem("12h / 24h Time Format", "Choose clock display format", "time format 12 hour 24 hour military clock", SettingsDestination.DEFAULTS, Icons.Rounded.AccessTime, BrandIndigo),
            SettingsSearchItem("Week Starts On", "Monday, Sunday, or Saturday start", "week start calendar monday sunday saturday", SettingsDestination.DEFAULTS, Icons.Rounded.CalendarMonth, BrandViolet),
            SettingsSearchItem("Customize Bottom Bar", "Pin and reorder bottom navigation tabs", "bottom bar navigation tabs pin reorder layout", SettingsDestination.DEFAULTS, Icons.Rounded.DashboardCustomize, primaryColor),

            SettingsSearchItem("Change Account Password", "Update your TrackWise password", "password security credentials lock", SettingsDestination.ACCOUNT, Icons.Rounded.Lock, primaryColor),
            SettingsSearchItem("Sign Out", "Log out of your TrackWise session", "sign out logout exit account", SettingsDestination.ACCOUNT, Icons.AutoMirrored.Rounded.Logout, BrandAmber),
            SettingsSearchItem("Clear All Local Data", "Reset logs while keeping your account", "clear reset wipe fresh start data", SettingsDestination.ACCOUNT, Icons.Rounded.DeleteSweep, BrandRose),
            SettingsSearchItem("Delete Account Permanently", "Irreversibly remove profile & database", "delete account remove profile danger", SettingsDestination.ACCOUNT, Icons.Rounded.DeleteForever, BrandRose),

            SettingsSearchItem("How It Works & Help Guide", "Feature guide and tips for TrackWise", "help guide faq tutorial how it works", SettingsDestination.ABOUT, Icons.AutoMirrored.Rounded.HelpOutline, BrandIndigo),
            SettingsSearchItem("About & App Diagnostics", "Version info and system health", "about version diagnostics info", SettingsDestination.ABOUT, Icons.Rounded.Info, BrandCyan)
        )
    }

    val filteredSearchResults = remember(searchQuery, searchIndex) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else searchIndex.filter { item ->
            item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.keywords.lowercase().contains(q) ||
                item.destination.title.lowercase().contains(q)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedContent(
            targetState = activeDestination,
            transitionSpec = {
                if (targetState != SettingsDestination.HUB) {
                    (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 6 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 6 } + fadeOut())
                }
            },
            label = "settings_navigation",
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) { destination ->
            if (destination == SettingsDestination.HUB) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Profile & Live Status Hero Card
                    SettingsProfileHeroCard(
                        fullName = currentUser?.fullName?.ifBlank { "TrackWise Member" } ?: "TrackWise Member",
                        email = currentUser?.email ?: "Local Profile",
                        themePillText = buildString {
                            append(if (dynamicColor) "Material You" else activePreset.displayName)
                            append(" • ")
                            append(if (amoledDark && isDark) "AMOLED" else themeMode.replaceFirstChar { it.uppercase() })
                        },
                        backupPillText = when {
                            googleDriveConnected -> "Drive Synced"
                            !safLinkedFolderLabel.isNullOrBlank() -> "Folder Linked"
                            autoBackupFreq != "off" -> "Auto: ${autoBackupFreq.replaceFirstChar { it.uppercase() }}"
                            else -> "Drive Ready"
                        },
                        backupConnected = googleDriveConnected || !safLinkedFolderLabel.isNullOrBlank(),
                        onThemePillClick = { activeDestination = SettingsDestination.APPEARANCE },
                        onBackupPillClick = { activeDestination = SettingsDestination.BACKUP }
                    )

                    // 2. Live Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search themes, ringtones, Drive, water goal...",
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search settings",
                                tint = primaryColor
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("settings_search_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_search_input")
                    )

                    if (searchQuery.isNotBlank()) {
                        // Filtered Live Search Results
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (filteredSearchResults.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = "No matching settings",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Try searching \"AMOLED\", \"ringtone\", \"Drive\", or \"water\".",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                    filteredSearchResults.forEachIndexed { idx, item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 58.dp)
                                                .clickable {
                                                    focusManager.clearFocus()
                                                    searchQuery = ""
                                                    activeDestination = item.destination
                                                }
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                                .testTag("settings_search_result_${idx}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(11.dp))
                                                    .background(item.tint.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    item.icon,
                                                    contentDescription = item.title,
                                                    tint = item.tint,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.title,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = item.subtitle,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = item.tint.copy(alpha = 0.11f)
                                            ) {
                                                Text(
                                                    text = item.destination.tag.replaceFirstChar { it.uppercase() },
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = item.tint,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Icon(
                                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (idx < filteredSearchResults.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // 3. Quick Toggles Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val nextMode = when (themeMode) {
                                "light" -> "dark"
                                "dark" -> "system"
                                else -> "light"
                            }
                            SettingsQuickTile(
                                icon = when (themeMode) {
                                    "dark" -> Icons.Rounded.DarkMode
                                    "light" -> Icons.Rounded.LightMode
                                    else -> Icons.Rounded.SettingsBrightness
                                },
                                label = "Mode",
                                value = themeMode.replaceFirstChar { it.uppercase() },
                                tint = primaryColor,
                                active = isDark,
                                onClick = { viewModel.setThemeMode(nextMode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_quick_theme_cycle")
                            )

                            SettingsQuickTile(
                                icon = Icons.Rounded.Bedtime,
                                label = "Quiet Hours",
                                value = if (quietHoursEnabled) "On" else "Off",
                                tint = BrandViolet,
                                active = quietHoursEnabled,
                                onClick = { viewModel.setQuietHoursEnabled(!quietHoursEnabled) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_quick_quiet_toggle")
                            )

                            SettingsQuickTile(
                                icon = Icons.Rounded.CloudUpload,
                                label = "Backup",
                                value = if (!safLinkedFolderLabel.isNullOrBlank()) "1-Tap" else "Drive",
                                tint = BrandGreen,
                                active = googleDriveConnected || !safLinkedFolderLabel.isNullOrBlank(),
                                onClick = {
                                    if (!safLinkedFolderLabel.isNullOrBlank()) {
                                        viewModel.quickExportToLinkedFolder()
                                        Toast.makeText(context, "Saving backup to $safLinkedFolderLabel...", Toast.LENGTH_SHORT).show()
                                    } else {
                                        activeDestination = SettingsDestination.BACKUP
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_quick_backup")
                            )
                        }

                        // 4. Categorized Settings Hub Cards
                        val appearanceSubtitle = buildString {
                            append(if (dynamicColor) "Material You" else activePreset.displayName)
                            append(" • ")
                            append(if (amoledDark && isDark) "True Black AMOLED" else "${themeMode.replaceFirstChar { it.uppercase() }} mode")
                        }
                        SettingsHubCategoryCard(
                            icon = Icons.Rounded.Palette,
                            tint = primaryColor,
                            title = "Appearance & Theme Studio",
                            subtitle = appearanceSubtitle,
                            badge = if (dynamicColor) "Dynamic" else if (amoledDark && isDark) "AMOLED" else "8 Themes",
                            onClick = { activeDestination = SettingsDestination.APPEARANCE },
                            testTagName = "settings_hub_appearance"
                        )

                        SettingsHubCategoryCard(
                            icon = Icons.Rounded.GraphicEq,
                            tint = BrandViolet,
                            title = "Sounds & Ringtones Studio",
                            subtitle = "Alarm: $alarmSoundLabel • Quiet Hours ${if (quietHoursEnabled) "Active" else "Off"}",
                            badge = "4 Channels",
                            onClick = { activeDestination = SettingsDestination.SOUNDS },
                            testTagName = "settings_hub_sounds"
                        )

                        val backupSubtitle = when {
                            googleDriveConnected -> "Drive synced${googleDriveEmail?.let { " ($it)" } ?: ""}"
                            !safLinkedFolderLabel.isNullOrBlank() -> "Pinned folder: $safLinkedFolderLabel"
                            else -> "Instant Android Drive save, OAuth sync & restore"
                        }
                        SettingsHubCategoryCard(
                            icon = Icons.Rounded.CloudDone,
                            tint = BrandGreen,
                            title = "Backup & Google Drive",
                            subtitle = backupSubtitle,
                            badge = if (googleDriveConnected) "Synced" else "Drive",
                            onClick = { activeDestination = SettingsDestination.BACKUP },
                            testTagName = "settings_hub_backup"
                        )

                        val waterGoal = (currentUser?.waterGoalGlasses ?: 8).coerceIn(4, 20)
                        SettingsHubCategoryCard(
                            icon = Icons.Rounded.Tune,
                            tint = BrandIndigo,
                            title = "Daily Defaults & Layout",
                            subtitle = "$waterGoal glasses • ${defaultTaskPriority.replaceFirstChar { it.uppercase() }} • ${if (use24HourTime) "24h" else "12h"} • ${weekStartDay.take(3).replaceFirstChar { it.uppercase() }}",
                            badge = null,
                            onClick = { activeDestination = SettingsDestination.DEFAULTS },
                            testTagName = "settings_hub_defaults"
                        )

                        SettingsHubCategoryCard(
                            icon = Icons.Rounded.VerifiedUser,
                            tint = BrandAmber,
                            title = "Account & Data Safety",
                            subtitle = "Change password, sign out & data reset controls",
                            badge = null,
                            onClick = { activeDestination = SettingsDestination.ACCOUNT },
                            testTagName = "settings_hub_account"
                        )

                        SettingsHubCategoryCard(
                            icon = Icons.Rounded.Info,
                            tint = BrandCyan,
                            title = "About & Diagnostics",
                            subtitle = "TrackWise info, activity logs explorer & user guide",
                            badge = null,
                            onClick = { activeDestination = SettingsDestination.ABOUT },
                            testTagName = "settings_hub_about"
                        )
                    }
                }
            } else {
                // Dedicated Sub-Page Shell with Back Header
                Column(modifier = Modifier.fillMaxSize()) {
                    SettingsSubPageTopBar(
                        title = destination.title,
                        subtitle = destination.subtitle,
                        onBack = { activeDestination = SettingsDestination.HUB }
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (destination) {
                            SettingsDestination.APPEARANCE -> {
                                SettingsThemeStudioPage(viewModel = viewModel)
                            }
                            SettingsDestination.SOUNDS -> {
                                SettingsSoundsStudioPage(viewModel = viewModel)
                            }
                            SettingsDestination.BACKUP -> {
                                SettingsBackupDriveCenterPage(
                                    viewModel = viewModel,
                                    onImportClick = onImportClick,
                                    onOpenLogsExplorer = { showLogExplorer = true }
                                )
                            }
                            SettingsDestination.DEFAULTS -> {
                                SettingsDailyDefaultsPage(
                                    viewModel = viewModel,
                                    onOpenBottomBarCustomizer = onOpenBottomBarCustomizer,
                                    onNavigate = onNavigate
                                )
                            }
                            SettingsDestination.ACCOUNT -> {
                                SettingsAccountPage(
                                    viewModel = viewModel,
                                    onSignOutClick = { showSignOutConfirm = true },
                                    onClearDataClick = { showClearDataConfirm = true },
                                    onDeleteAccountClick = { showDeleteAccountConfirm = true }
                                )
                            }
                            SettingsDestination.ABOUT -> {
                                SettingsAboutDiagnosticsPage(
                                    viewModel = viewModel,
                                    onOpenLogsExplorer = { showLogExplorer = true },
                                    onOpenHelp = onOpenHelp,
                                    onOpenSoundsDiagnostics = { activeDestination = SettingsDestination.SOUNDS }
                                )
                            }
                            SettingsDestination.HUB -> Unit
                        }
                    }
                }
            }
        }
    }

    // --- Full Activity Logs Explorer Modal ---
    if (showLogExplorer) {
        AllLogsExplorerDialog(
            viewModel = viewModel,
            onDismiss = { showLogExplorer = false }
        )
    }

    // --- Confirmation Dialogs ---
    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign Out", fontWeight = FontWeight.Bold) },
            text = { Text("Sign out of your TrackWise session? Your local data stays safely saved on this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        viewModel.logout()
                    },
                    modifier = Modifier.testTag("sign_out_confirm")
                ) {
                    Text("Sign Out", color = BrandAmber, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearDataConfirm) {
        AlertDialog(
            onDismissRequest = { showClearDataConfirm = false },
            title = { Text("Clear All Data", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to clear all your local logs, tracking history, and health statistics? This action cannot be undone, but your user account will remain active.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDataConfirm = false
                        viewModel.clearAllData()
                    },
                    modifier = Modifier.testTag("clear_data_confirm")
                ) {
                    Text("Clear All", color = BrandRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirm = false },
            title = { Text("Delete User Account", fontWeight = FontWeight.Bold) },
            text = { Text("Are you absolutely sure you want to delete your entire user profile and all associated data permanently? This action is completely irreversible!") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAccountConfirm = false
                        viewModel.deleteAccount()
                    },
                    modifier = Modifier.testTag("delete_account_confirm")
                ) {
                    Text("Delete Permanently", color = BrandRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsProfileHeroCard(
    fullName: String,
    email: String,
    themePillText: String,
    backupPillText: String,
    backupConnected: Boolean,
    onThemePillClick: () -> Unit,
    onBackupPillClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val initials = remember(fullName) {
        fullName.trim().split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "TW" }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, primary.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.13f),
                            secondary.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(primary, secondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = fullName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = email,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onThemePillClick,
                        shape = RoundedCornerShape(999.dp),
                        color = primary.copy(alpha = 0.13f),
                        border = BorderStroke(1.dp, primary.copy(alpha = 0.26f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                            .testTag("settings_hero_theme_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = primary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = themePillText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val backupTint = if (backupConnected) BrandGreen else BrandAmber
                    Surface(
                        onClick = onBackupPillClick,
                        shape = RoundedCornerShape(999.dp),
                        color = backupTint.copy(alpha = 0.13f),
                        border = BorderStroke(1.dp, backupTint.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                            .testTag("settings_hero_backup_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                if (backupConnected) Icons.Rounded.CheckCircle else Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                tint = backupTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = backupPillText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = backupTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsQuickTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (active) tint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) tint.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
        ),
        modifier = modifier.heightIn(min = 70.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (active) tint else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsHubCategoryCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    badge: String?,
    onClick: () -> Unit,
    testTagName: String
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tint.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = badge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = tint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun SettingsSubPageTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_subpage_back")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Settings Hub",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsDailyDefaultsPage(
    viewModel: TrackWiseViewModel,
    onOpenBottomBarCustomizer: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val currentUser by viewModel.sessionUser.collectAsState()
    val defaultPriority by viewModel.defaultTaskPriority.collectAsState()
    val use24HourTime by viewModel.use24HourTime.collectAsState()
    val weekStartDay by viewModel.weekStartDay.collectAsState()
    val waterGoal = (currentUser?.waterGoalGlasses ?: 8).coerceIn(4, 20)
    val primary = MaterialTheme.colorScheme.primary

    // 1. Daily Health & Focus Defaults
    SettingsStudioSectionCard(
        overline = "DAILY TARGETS",
        title = "Hydration & Task Defaults",
        icon = Icons.Rounded.WaterDrop,
        tint = BrandCyan,
        trailingBadge = "$waterGoal glasses"
    ) {
        // Water Goal Stepper
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Daily Water Goal",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${waterGoal * 250} ml/day (${waterGoal} × 250ml)",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        if (waterGoal > 4) {
                            viewModel.updateHealthGoals(heightCm = null, waterGoalGlasses = waterGoal - 1)
                        }
                    },
                    enabled = waterGoal > 4,
                    shape = CircleShape,
                    color = BrandCyan.copy(alpha = if (waterGoal > 4) 0.16f else 0.06f),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("defaults_water_minus")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease water goal", tint = BrandCyan)
                    }
                }
                Text(
                    text = "$waterGoal",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.widthIn(min = 28.dp)
                )
                Surface(
                    onClick = {
                        if (waterGoal < 20) {
                            viewModel.updateHealthGoals(heightCm = null, waterGoalGlasses = waterGoal + 1)
                        }
                    },
                    enabled = waterGoal < 20,
                    shape = CircleShape,
                    color = BrandCyan.copy(alpha = if (waterGoal < 20) 0.16f else 0.06f),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("defaults_water_plus")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase water goal", tint = BrandCyan)
                    }
                }
            }
        }

        // Default Task Priority
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Default Task Priority",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val priorities = listOf(
                    Triple("low", "Low", BrandGreen),
                    Triple("medium", "Medium", BrandAmber),
                    Triple("high", "High", BrandRose)
                )
                priorities.forEach { (key, label, tint) ->
                    val selected = defaultPriority == key
                    Surface(
                        onClick = { viewModel.setDefaultTaskPriority(key) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) tint.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("defaults_priority_$key")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) tint else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    // 2. Clock & Calendar Formatting
    SettingsStudioSectionCard(
        overline = "DATE & TIME",
        title = "Clock & Calendar Format",
        icon = Icons.Rounded.AccessTime,
        tint = BrandIndigo,
        trailingBadge = if (use24HourTime) "24-Hour" else "12-Hour"
    ) {
        SettingsToggleRow(
            icon = Icons.Rounded.AccessTime,
            iconTint = BrandIndigo,
            title = "Use 24-Hour Clock",
            subtitle = if (use24HourTime) "Display times as 14:30 instead of 2:30 PM" else "Display times with AM / PM",
            checked = use24HourTime,
            onCheckedChange = { viewModel.setUse24HourTime(it) },
            testTagName = "defaults_24h_toggle"
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Week Starts On",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val days = listOf("monday" to "Monday", "sunday" to "Sunday", "saturday" to "Saturday")
                days.forEach { (key, label) ->
                    val selected = weekStartDay == key
                    Surface(
                        onClick = { viewModel.setWeekStartDay(key) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) BrandViolet.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) BrandViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("defaults_week_$key")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) BrandViolet else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    // 3. Layout & Workspace Shortcuts
    SettingsStudioSectionCard(
        overline = "WORKSPACE",
        title = "Navigation & Shortcuts",
        icon = Icons.Rounded.DashboardCustomize,
        tint = primary
    ) {
        SettingsActionRow(
            icon = Icons.Rounded.DashboardCustomize,
            tint = primary,
            title = "Customize Bottom Navigation Bar",
            subtitle = "Pin your favorite 4 tabs and drag to reorder",
            onClick = onOpenBottomBarCustomizer,
            testTagName = "defaults_open_bottom_bar"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
        SettingsActionRow(
            icon = Icons.Rounded.AccountCircle,
            tint = BrandIndigo,
            title = "Profile & Health Measurements",
            subtitle = "Edit height, blood type, religion & personal details",
            onClick = { onNavigate("profile") },
            testTagName = "defaults_open_profile"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
        SettingsActionRow(
            icon = Icons.Rounded.Archive,
            tint = BrandAmber,
            title = "Archived Items",
            subtitle = "View or restore previously archived entries",
            onClick = { onNavigate("archive") },
            testTagName = "defaults_open_archive"
        )
    }
}

@Composable
private fun SettingsAccountPage(
    viewModel: TrackWiseViewModel,
    onSignOutClick: () -> Unit,
    onClearDataClick: () -> Unit,
    onDeleteAccountClick: () -> Unit
) {
    val currentUser by viewModel.sessionUser.collectAsState()

    SettingsStudioSectionCard(
        overline = "SESSION",
        title = "Active Account",
        icon = Icons.Rounded.AccountCircle,
        tint = MaterialTheme.colorScheme.primary
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentUser?.fullName?.ifBlank { "TrackWise Member" } ?: "TrackWise Member",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = currentUser?.email ?: "Local account",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onSignOutClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = BrandAmber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sign Out", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandAmber)
            }
        }
    }

    AccountSection(
        viewModel = viewModel,
        onClearDataClick = onClearDataClick,
        onDeleteAccountClick = onDeleteAccountClick
    )
}

@Composable
private fun SettingsAboutDiagnosticsPage(
    viewModel: TrackWiseViewModel,
    onOpenLogsExplorer: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSoundsDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val notificationHealth by viewModel.notificationHealth.collectAsState()
    val versionName = remember(context) {
        try {
            val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
            pkg.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    SettingsStudioSectionCard(
        overline = "APPLICATION",
        title = "TrackWise Personal Hub",
        icon = Icons.Rounded.Info,
        tint = BrandCyan,
        trailingBadge = "v$versionName"
    ) {
        Text(
            text = "All-in-one offline-first productivity, habits, wellness, finance, and reflection companion with local Room storage and Google Drive backup support.",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    SettingsStudioSectionCard(
        overline = "DIAGNOSTICS & SUPPORT",
        title = "Tools & Guides",
        icon = Icons.Rounded.History,
        tint = BrandIndigo
    ) {
        SettingsActionRow(
            icon = Icons.Rounded.History,
            tint = BrandViolet,
            title = "Complete Activity Logs Explorer",
            subtitle = "Search, filter, and copy your entire TrackWise ledger",
            onClick = onOpenLogsExplorer,
            testTagName = "about_open_logs"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
        SettingsActionRow(
            icon = Icons.Rounded.NotificationsActive,
            tint = if (notificationHealth.systemNotificationsEnabled && notificationHealth.exactAlarmsAllowed) BrandGreen else BrandAmber,
            title = "Notification & Alarm Health",
            subtitle = if (notificationHealth.systemNotificationsEnabled && notificationHealth.exactAlarmsAllowed)
                "All alert permissions healthy"
            else
                "Review permissions & battery optimization in Sounds Studio",
            onClick = onOpenSoundsDiagnostics,
            testTagName = "about_open_notif_health"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
        SettingsActionRow(
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            tint = BrandIndigo,
            title = "How It Works & User Guide",
            subtitle = "Explore every TrackWise module, shortcut & workflow",
            onClick = onOpenHelp,
            testTagName = "about_open_help"
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTagName: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp)
        )
    }
}
