package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.receiver.NotificationHealthStatus
import com.example.receiver.ReminderReceiver
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandOrange

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationHealthCheckerCard(
    health: NotificationHealthStatus,
    themeColor: Color,
    onRefresh: () -> Unit,
    onSendInstantTest: () -> Unit,
    onSendDelayedAlarmTest: () -> Unit,
    onRescheduleAll: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefresh()
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val openAppNotificationSettings: () -> Unit = {
        try {
            ReminderReceiver.ensureAllNotificationChannels(context)
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {}
        }
    }

    val openExactAlarmSettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                try {
                    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(fallback)
                } catch (_: Exception) {}
            }
        }
    }

    val openBatterySettings: () -> Unit = {
        try {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {}
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header row with overall live health badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LIVE NOTIFICATION HEALTH",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColor
                )
                Text(
                    text = "2-hour missed alert recovery • All 10 sections active",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = if (health.allHealthy) BrandGreen.copy(alpha = 0.14f) else BrandOrange.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = if (health.allHealthy) "All Ready" else "Fix Needed",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (health.allHealthy) BrandGreen else BrandOrange,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Diagnostic Checklist Card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
            ),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (health.allHealthy) BrandGreen.copy(alpha = 0.28f) else BrandOrange.copy(alpha = 0.35f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HealthCheckRow(
                    icon = Icons.Default.NotificationsActive,
                    title = "Mobile Notifications",
                    subtitle = if (health.notificationsReady) {
                        "Allowed for Tasks, Habits, Meds, Notes & more"
                    } else {
                        "Permission disabled — tap Fix to enable alerts"
                    },
                    isHealthy = health.notificationsReady,
                    actionLabel = if (!health.postNotificationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Allow" else "Fix",
                    testTag = "health_fix_notifications_button",
                    onFixClick = {
                        if (!health.postNotificationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppNotificationSettings()
                        }
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                HealthCheckRow(
                    icon = Icons.Default.AlarmOn,
                    title = "Exact Alarm Timing",
                    subtitle = if (health.exactAlarmsAllowed) {
                        "Exact-minute wakeups enabled when app is closed"
                    } else {
                        "Android may delay reminders — grant Exact Alarms"
                    },
                    isHealthy = health.exactAlarmsAllowed,
                    actionLabel = "Allow",
                    testTag = "health_fix_exact_alarms_button",
                    onFixClick = openExactAlarmSettings
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                HealthCheckRow(
                    icon = Icons.Default.BatteryChargingFull,
                    title = "Battery Background Run",
                    subtitle = if (health.batteryUnrestricted) {
                        "Unrestricted — safe from Doze & battery savers"
                    } else {
                        "Battery optimization may silence alerts in sleep"
                    },
                    isHealthy = health.batteryUnrestricted,
                    actionLabel = "Fix",
                    testTag = "health_fix_battery_button",
                    onFixClick = openBatterySettings
                )

                if (health.quietHoursEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (health.quietHoursActiveNow) BrandAmber.copy(alpha = 0.18f)
                                    else themeColor.copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "Quiet Hours Status",
                                tint = if (health.quietHoursActiveNow) BrandAmber else themeColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (health.quietHoursActiveNow) "Quiet Hours Active Now" else "Quiet Hours Scheduled",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (health.quietHoursActiveNow) {
                                    "Non-alarm alerts are muted until Quiet Hours end"
                                } else {
                                    "Configured above • Alarms always ring through"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Active Scheduled Summary across all 10 sections
        val activeSections = remember(health.sectionSummary) {
            health.sectionSummary.entries.filter { it.value > 0 }
        }
        Surface(
            color = themeColor.copy(alpha = 0.08f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, themeColor.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Scheduled Alerts (${health.scheduledTotal})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onRescheduleAll,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("reschedule_all_notifications_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reschedule all", tint = themeColor, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync All", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColor)
                    }
                }

                if (activeSections.isEmpty()) {
                    Text(
                        text = "No upcoming reminders scheduled yet. Set a time on any Task, Habit, Medicine, Note, Alarm, Wishlist, Occasion, Zikar, or Water tracker to activate.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeSections.forEach { (section, count) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, themeColor.copy(alpha = 0.25f))
                            ) {
                                Text(
                                    text = "$section: $count",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = themeColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Action Buttons Row 1: Instant Test + 5s Real Background Alarm Test
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSendInstantTest,
                colors = ButtonDefaults.buttonColors(containerColor = themeColor),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("send_test_notification_button")
            ) {
                Icon(Icons.Default.Notifications, contentDescription = "Send instant test", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test Now", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            FilledTonalButton(
                onClick = onSendDelayedAlarmTest,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("send_5s_background_test_button")
            ) {
                Icon(Icons.Default.Timer, contentDescription = "Test 5 second background alarm", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test 5s Alarm", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Action Button Row 2: System Channels Settings
        OutlinedButton(
            onClick = openAppNotificationSettings,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("open_notification_channels_button")
        ) {
            Icon(Icons.Default.Tune, contentDescription = "Open Android notification channels", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Manage Android Notification Channels", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HealthCheckRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isHealthy: Boolean,
    actionLabel: String,
    testTag: String,
    onFixClick: () -> Unit
) {
    val statusColor = if (isHealthy) BrandGreen else BrandOrange
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(statusColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = statusColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isHealthy) {
            Surface(
                color = BrandGreen.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "$title OK",
                        tint = BrandGreen,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "OK",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandGreen
                    )
                }
            }
        } else {
            Button(
                onClick = onFixClick,
                colors = ButtonDefaults.buttonColors(containerColor = BrandOrange),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .testTag(testTag)
            ) {
                Text(
                    text = actionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
