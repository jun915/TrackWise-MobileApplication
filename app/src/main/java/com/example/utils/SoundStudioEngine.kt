package com.example.utils

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.example.R

enum class SoundChannel(
    val key: String,
    val prefSoundKey: String,
    val prefLabelKey: String,
    val title: String,
    val subtitle: String,
    val ringtonePickerType: Int,
    val defaultTone: String
) {
    ALARM(
        key = "alarm",
        prefSoundKey = "alarm_sound",
        prefLabelKey = "alarm_sound_label",
        title = "Clock Alarms",
        subtitle = "Wake-up alarms & high-priority timers",
        ringtonePickerType = RingtoneManager.TYPE_ALARM,
        defaultTone = "iPhone"
    ),
    MEDICATION(
        key = "medication",
        prefSoundKey = "med_sound",
        prefLabelKey = "med_sound_label",
        title = "Medication Alerts",
        subtitle = "Scheduled medicine & supplement doses",
        ringtonePickerType = RingtoneManager.TYPE_NOTIFICATION,
        defaultTone = "Notification"
    ),
    REMINDER(
        key = "reminder",
        prefSoundKey = "reminder_sound",
        prefLabelKey = "reminder_sound_label",
        title = "Tasks & Habits",
        subtitle = "Task deadlines, habit reminders & notes",
        ringtonePickerType = RingtoneManager.TYPE_NOTIFICATION,
        defaultTone = "Soft Notification"
    ),
    COMPLETION(
        key = "completion",
        prefSoundKey = "task_sound",
        prefLabelKey = "task_sound_label",
        title = "Completion Chime",
        subtitle = "Played when you check off a task or habit",
        ringtonePickerType = RingtoneManager.TYPE_NOTIFICATION,
        defaultTone = "Cute Sound"
    )
}

data class BuiltInToneSpec(
    val id: String,
    val displayName: String,
    val category: String,
    val description: String,
    val rawResId: Int? = null,
    val systemRingtoneType: Int? = null,
    val synthToneType: Int? = null
)

object SoundStudioLibrary {
    val builtInTones: List<BuiltInToneSpec> = listOf(
        BuiltInToneSpec(
            id = "iPhone",
            displayName = "Classic Chime",
            category = "Featured",
            description = "Bright, unmistakable ringtone",
            rawResId = R.raw.i_phone
        ),
        BuiltInToneSpec(
            id = "Messages",
            displayName = "Crisp Message",
            category = "Featured",
            description = "Quick upbeat notification ping",
            rawResId = R.raw.messages
        ),
        BuiltInToneSpec(
            id = "Notification",
            displayName = "Clear Alert",
            category = "Featured",
            description = "Balanced reminder alert",
            rawResId = R.raw.notification
        ),
        BuiltInToneSpec(
            id = "Soft Notification",
            displayName = "Soft Mist",
            category = "Calm",
            description = "Gentle low-stress chime",
            rawResId = R.raw.soft_notification
        ),
        BuiltInToneSpec(
            id = "Cute Sound",
            displayName = "Sparkle Pop",
            category = "Playful",
            description = "Cheerful completion chime",
            rawResId = R.raw.cute_sound
        ),
        BuiltInToneSpec(
            id = "System Alarm",
            displayName = "Phone Default Alarm",
            category = "System",
            description = "Uses your device's default alarm ringtone",
            systemRingtoneType = RingtoneManager.TYPE_ALARM
        ),
        BuiltInToneSpec(
            id = "System Notification",
            displayName = "Phone Default Alert",
            category = "System",
            description = "Uses your device's default notification sound",
            systemRingtoneType = RingtoneManager.TYPE_NOTIFICATION
        ),
        BuiltInToneSpec(
            id = "System Ringtone",
            displayName = "Phone Default Ringtone",
            category = "System",
            description = "Uses your device's primary ringtone",
            systemRingtoneType = RingtoneManager.TYPE_RINGTONE
        ),
        BuiltInToneSpec(
            id = "Gentle Pulse",
            displayName = "Gentle Pulse",
            category = "Minimal",
            description = "Subtle short acoustic beep",
            synthToneType = ToneGenerator.TONE_PROP_BEEP
        ),
        BuiltInToneSpec(
            id = "Crystal Bell",
            displayName = "Crystal Double Beep",
            category = "Minimal",
            description = "Clean double-tone confirmation",
            synthToneType = ToneGenerator.TONE_PROP_BEEP2
        ),
        BuiltInToneSpec(
            id = "Crisp Ack",
            displayName = "Crisp Tick",
            category = "Minimal",
            description = "Snappy acknowledgement ping",
            synthToneType = ToneGenerator.TONE_PROP_ACK
        ),
        BuiltInToneSpec(
            id = "None",
            displayName = "Silent (Muted)",
            category = "Silent",
            description = "No sound — visual or haptic only"
        )
    )

    fun isCustomUri(value: String?): Boolean {
        val v = value?.trim() ?: return false
        return v.startsWith("content://") || v.startsWith("file://") || v.startsWith("android.resource://")
    }

    fun getRawResId(toneId: String?): Int? {
        if (toneId.isNullOrBlank()) return null
        return builtInTones.firstOrNull { it.id.equals(toneId, ignoreCase = true) }?.rawResId
    }

    fun resolveDisplayName(context: Context, storedValue: String?, storedLabel: String? = null): String {
        val clean = storedValue?.trim().orEmpty()
        if (clean.isEmpty()) return "Default"
        if (!storedLabel.isNullOrBlank() && isCustomUri(clean)) return storedLabel
        val builtIn = builtInTones.firstOrNull { it.id.equals(clean, ignoreCase = true) }
        if (builtIn != null) return builtIn.displayName
        if (isCustomUri(clean)) {
            return try {
                val ringtone = RingtoneManager.getRingtone(context, Uri.parse(clean))
                ringtone?.getTitle(context)?.takeIf { it.isNotBlank() } ?: "Custom Phone Ringtone"
            } catch (_: Exception) {
                "Custom Phone Ringtone"
            }
        }
        return clean
    }

    fun resolveNotificationSoundUri(context: Context, storedValue: String?, isAlarm: Boolean): Uri? {
        val clean = storedValue?.trim().orEmpty()
        if (clean.equals("None", ignoreCase = true)) return null
        if (isCustomUri(clean)) {
            return try {
                Uri.parse(clean)
            } catch (_: Exception) {
                null
            }
        }
        val spec = builtInTones.firstOrNull { it.id.equals(clean, ignoreCase = true) }
        return when {
            spec?.rawResId != null -> Uri.parse("android.resource://${context.packageName}/${spec.rawResId}")
            spec?.systemRingtoneType != null -> RingtoneManager.getDefaultUri(spec.systemRingtoneType)
            isAlarm -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
    }

    fun buildChannelSuffix(storedValue: String?): String {
        val clean = storedValue?.trim().orEmpty()
        if (clean.isEmpty() || clean.equals("None", ignoreCase = true)) return "silent"
        if (isCustomUri(clean)) {
            return "uri_${(clean.hashCode().toLong() and 0xffffffffL).toString(36)}"
        }
        return clean.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "default" }
    }
}

class SoundPreviewController(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null
    private var toneGenerator: ToneGenerator? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoStopRunnable: Runnable? = null

    fun play(
        toneValue: String,
        isAlarmStream: Boolean = false,
        onEnded: () -> Unit = {}
    ) {
        stop()
        val clean = toneValue.trim()
        if (clean.isEmpty() || clean.equals("None", ignoreCase = true)) {
            onEnded()
            return
        }

        val spec = SoundStudioLibrary.builtInTones.firstOrNull { it.id.equals(clean, ignoreCase = true) }

        try {
            when {
                spec?.rawResId != null -> {
                    val mp = MediaPlayer.create(context, spec.rawResId)
                    if (mp != null) {
                        mediaPlayer = mp
                        mp.setOnCompletionListener {
                            stop()
                            mainHandler.post { onEnded() }
                        }
                        mp.start()
                        scheduleAutoStop(6000L, onEnded)
                    } else {
                        onEnded()
                    }
                }
                spec?.synthToneType != null -> {
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                    toneGenerator = tg
                    tg.startTone(spec.synthToneType, 320)
                    scheduleAutoStop(420L, onEnded)
                }
                spec?.systemRingtoneType != null -> {
                    val uri = RingtoneManager.getDefaultUri(spec.systemRingtoneType)
                    playRingtoneUri(uri, isAlarmStream, onEnded)
                }
                SoundStudioLibrary.isCustomUri(clean) -> {
                    playRingtoneUri(Uri.parse(clean), isAlarmStream, onEnded)
                }
                else -> {
                    val uri = RingtoneManager.getDefaultUri(
                        if (isAlarmStream) RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION
                    )
                    playRingtoneUri(uri, isAlarmStream, onEnded)
                }
            }
        } catch (_: Exception) {
            stop()
            onEnded()
        }
    }

    private fun playRingtoneUri(uri: Uri?, isAlarmStream: Boolean, onEnded: () -> Unit) {
        if (uri == null) {
            onEnded()
            return
        }
        val ringtone = RingtoneManager.getRingtone(context, uri)
        if (ringtone == null) {
            onEnded()
            return
        }
        try {
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(if (isAlarmStream) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        } catch (_: Exception) {}
        activeRingtone = ringtone
        ringtone.play()
        // Auto-stop looping system ringtones after 5 seconds so preview never gets stuck
        scheduleAutoStop(5000L, onEnded)
    }

    private fun scheduleAutoStop(delayMs: Long, onEnded: () -> Unit) {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            stop()
            onEnded()
        }
        autoStopRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    fun stop() {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        autoStopRunnable = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null

        try {
            activeRingtone?.stop()
        } catch (_: Exception) {}
        activeRingtone = null

        try {
            toneGenerator?.release()
        } catch (_: Exception) {}
        toneGenerator = null
    }
}
