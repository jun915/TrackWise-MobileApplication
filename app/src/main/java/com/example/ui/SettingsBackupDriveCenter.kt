package com.example.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.utils.GoogleDriveBackupHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsBackupDriveCenterPage(
    viewModel: TrackWiseViewModel,
    onImportClick: () -> Unit,
    onOpenLogsExplorer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val autoBackupFreq by viewModel.autoBackupFrequency.collectAsState()
    val lastAutoBackupTime by viewModel.lastAutoBackupTime.collectAsState()
    val googleDriveConnected by viewModel.googleDriveConnected.collectAsState()
    val googleDriveConnectedEmail by viewModel.googleDriveConnectedEmail.collectAsState()
    val googleDriveLastBackupStatus by viewModel.googleDriveLastBackupStatus.collectAsState()
    val googleDriveSyncing by viewModel.googleDriveSyncing.collectAsState()
    val googleDriveCloudBackups by viewModel.googleDriveCloudBackups.collectAsState()
    val googleDriveClientId by viewModel.googleDriveClientId.collectAsState()
    val googleDriveHasClientId by viewModel.googleDriveHasClientId.collectAsState()
    val googleDriveSkipSmaller by viewModel.googleDriveSkipSmaller.collectAsState()
    val safLinkedFolderLabel by viewModel.safLinkedFolderLabel.collectAsState()
    val safLastExportStatus by viewModel.safLastExportStatus.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    val tasksCount by viewModel.allTasks.collectAsState()
    val habitsCount by viewModel.allHabits.collectAsState()
    val financeCount by viewModel.allFinanceLogs.collectAsState()
    val notesCount by viewModel.allNotes.collectAsState()
    val occasionsCount by viewModel.allBirthdays.collectAsState()
    val totalRecords = tasksCount.size + habitsCount.size + financeCount.size + notesCount.size + occasionsCount.size

    var showOAuthSetup by remember { mutableStateOf(false) }
    var clientIdDraft by remember(googleDriveClientId) { mutableStateOf(googleDriveClientId) }

    LaunchedEffect(Unit) {
        viewModel.initGoogleDriveStatus()
    }

    // 1. Native Android SAF Document Creator -> Saves directly to Google Drive or Device Files
    val createBackupDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToDocumentUri(uri)
        }
    }

    // 2. Native Android SAF Document Picker -> Restores directly from Google Drive or Device Files
    val openBackupDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareBackupImportFromUri(uri)
        }
    }

    // 3. Native Android SAF Folder Picker -> Grants persistent 1-tap export folder
    val linkFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.linkSafBackupFolder(treeUri)
        }
    }

    val themeColor = MaterialTheme.colorScheme.primary
    val isLargeFont = LocalIsLargeFont.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // --- 1. Backup Health Hero Card ---
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, themeColor.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_health_hero")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                themeColor.copy(alpha = 0.12f),
                                MaterialTheme.colorScheme.surface,
                                BrandGreen.copy(alpha = 0.06f)
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(BrandGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (googleDriveConnected) Icons.Rounded.CloudDone else Icons.Rounded.Backup,
                                contentDescription = "Backup status",
                                tint = BrandGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "DATA VAULT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BrandGreen,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "$totalRecords records ready to export",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (googleDriveConnected) BrandGreen.copy(alpha = 0.16f) else themeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (googleDriveConnected) "Drive Linked" else "SAF Ready",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (googleDriveConnected) BrandGreen else themeColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "LAST DRIVE / FILE EXPORT",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = safLastExportStatus,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // --- 2. Instant Google Drive & Device Export / Restore (Android Storage Access Framework) ---
        SettingsStudioSectionCard(
            overline = "ZERO-SETUP GOOGLE DRIVE & FILES",
            title = "Instant Export & Restore",
            icon = Icons.Rounded.AddToDrive,
            tint = BrandGreen,
            trailingBadge = "Works Offline & Drive"
        ) {
            Text(
                text = "Uses Android's native file picker so you can save or restore backups directly inside your Google Drive account or device folders — no extra sign-in required.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            // Primary Save & Restore Buttons
            val primaryActions: @Composable () -> Unit = {
                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
                        createBackupDocLauncher.launch("trackwise_backup_$stamp.json")
                    },
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("backup_saf_save_drive")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save to Google Drive / Files", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                FilledTonalButton(
                    onClick = {
                        openBackupDocLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("backup_saf_restore_drive")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restore from Google Drive / Files", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                primaryActions()
            }

            // Linked Persistent Folder Row (1-Tap Re-Export)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.FolderSpecial, contentDescription = null, tint = BrandAmber, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "One-Tap Export Folder",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = safLinkedFolderLabel ?: "Link a folder once to export timestamped snapshots in 1 tap",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (safLinkedFolderLabel != null) {
                            Button(
                                onClick = { viewModel.quickExportToLinkedFolder() },
                                enabled = !isSyncing,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("backup_saf_quick_folder_save")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Quick Save", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.clearSafBackupFolder() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Unlink", fontSize = 12.sp)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { linkFolderLauncher.launch(null) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("backup_saf_link_folder")
                            ) {
                                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Link Backup Folder", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Secondary Quick Actions: Share File / Paste JSON / Sync States
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.exportData() },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("backup_share_sheet")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    AutoFitText(text = "Share JSON", maxFontSize = 12.sp, minFontSize = 9.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onImportClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("backup_paste_import")
                ) {
                    Icon(Icons.Rounded.ContentPasteGo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    AutoFitText(text = "Paste JSON", maxFontSize = 12.sp, minFontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // --- 3. Direct Google Drive Cloud Auto-Sync (External Browser PKCE OAuth) ---
        SettingsStudioSectionCard(
            overline = "DIRECT CLOUD SYNC",
            title = "Google Drive OAuth Sync",
            icon = Icons.Rounded.CloudSync,
            tint = BrandCyan,
            trailingBadge = if (googleDriveConnected) "Connected" else "Optional"
        ) {
            Text(
                text = "Sign in via your secure system browser (PKCE) to sync directly to your TrackWise folder on Google Drive and restore any previous cloud snapshot.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            if (googleDriveConnected) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BrandGreen.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, BrandGreen.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = BrandGreen, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Connected Google Account", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandGreen)
                            Text(
                                text = googleDriveConnectedEmail ?: "Google Drive Linked",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = googleDriveLastBackupStatus,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.performGoogleDriveBackupManual() },
                        enabled = !googleDriveSyncing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("drive_oauth_backup_now")
                    ) {
                        if (googleDriveSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Backup Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.disconnectGoogleDrive() },
                        enabled = !googleDriveSyncing,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("drive_oauth_disconnect")
                    ) {
                        Text("Disconnect", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                SettingsToggleRow(
                    icon = Icons.Rounded.DataSaverOn,
                    iconTint = BrandCyan,
                    title = "Skip smaller auto-backups",
                    subtitle = "Prevent background sync from overwriting with fewer records",
                    checked = googleDriveSkipSmaller,
                    onCheckedChange = { viewModel.setGoogleDriveSkipSmaller(it) }
                )

                // Cloud Backups History & 1-Tap Restore
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CLOUD SNAPSHOTS (TRACKWISE FOLDER)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.6.sp
                    )
                    TextButton(
                        onClick = { viewModel.refreshGoogleDriveCloudBackups() },
                        enabled = !googleDriveSyncing
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh cloud list", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Refresh", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (googleDriveCloudBackups.isEmpty()) {
                    Text(
                        text = "No cloud snapshots found yet. Tap Backup Now to create your first Google Drive snapshot.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        googleDriveCloudBackups.take(5).forEach { file ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, tint = BrandCyan, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "%.1f KB • %s",
                                                file.sizeBytes / 1024.0,
                                                file.modifiedTime.take(16).replace("T", " ")
                                            ),
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { viewModel.restoreFromGoogleDriveBackup(file) },
                                        enabled = !googleDriveSyncing,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 42.dp)
                                    ) {
                                        Text("Restore", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Disconnected OAuth Card
                if (googleDriveLastBackupStatus.isNotBlank() && googleDriveLastBackupStatus != "Not synced yet.") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BrandAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, BrandAmber.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = googleDriveLastBackupStatus,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                            lineHeight = 15.sp
                        )
                    }
                }

                Button(
                    onClick = {
                        val (ok, msg) = viewModel.startGoogleDriveAuth()
                        if (!ok) {
                            showOAuthSetup = true
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("drive_oauth_connect_browser")
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Connect Google Drive (System Browser)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                // Expandable OAuth Client ID Setup Panel
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showOAuthSetup = !showOAuthSetup }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (googleDriveHasClientId) "OAuth Client ID Configured" else "Configure OAuth Client ID",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (googleDriveHasClientId) BrandGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (showOAuthSetup) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Toggle OAuth setup",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(visible = showOAuthSetup) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "For direct cloud sync, set GOOGLE_DRIVE_CLIENT_ID in AI Studio Secrets or enter your Google Cloud Android OAuth Client ID below.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp
                            )

                            OutlinedTextField(
                                value = clientIdDraft,
                                onValueChange = { clientIdDraft = it },
                                label = { Text("Google OAuth Client ID") },
                                placeholder = { Text("12345-xxxx.apps.googleusercontent.com") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("drive_oauth_client_id_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.saveGoogleDriveClientId(clientIdDraft)
                                        Toast.makeText(context, "Saved OAuth Client ID", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Save Client ID", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(GoogleDriveBackupHelper.REDIRECT_URI))
                                        Toast.makeText(context, "Copied redirect URI", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy redirect URI", modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("URI", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 4. Auto Local Backup Schedule & Action Logs ---
        SettingsStudioSectionCard(
            overline = "SCHEDULED PROTECTION",
            title = "Auto Local Backup & Logs",
            icon = Icons.Rounded.Schedule,
            tint = themeColor,
            trailingBadge = autoBackupFreq.replaceFirstChar { it.uppercase() }
        ) {
            val freqItems = listOf("none" to "Off", "hourly" to "Hourly", "daily" to "Daily", "weekly" to "Weekly")
            if (isLargeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    freqItems.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (key, label) ->
                                FrequencyChip(
                                    label = label,
                                    selected = autoBackupFreq == key,
                                    onClick = { viewModel.updateAutoBackupFrequency(key) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    freqItems.forEach { (key, label) ->
                        FrequencyChip(
                            label = label,
                            selected = autoBackupFreq == key,
                            onClick = { viewModel.updateAutoBackupFrequency(key) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (autoBackupFreq != "none") {
                val formatted = if (lastAutoBackupTime > 0L) {
                    "Last automatic backup: ${SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(Date(lastAutoBackupTime))}"
                } else {
                    "Automatic local backup enabled ($autoBackupFreq)."
                }
                Text(
                    text = formatted,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.syncDeviceState() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    AutoFitText(text = "Sync State", maxFontSize = 12.sp, minFontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = onOpenLogsExplorer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("backup_open_logs_explorer")
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    AutoFitText(text = "All Logs", maxFontSize = 12.sp, minFontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FrequencyChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            AutoFitText(
                text = label,
                maxFontSize = 12.sp,
                minFontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
