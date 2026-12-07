package com.example.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandPink
import com.example.ui.theme.BrandRose
import com.example.ui.theme.BrandViolet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Immutable UI payload representing a newly unlocked achievement or habit streak milestone.
 */
data class CelebrationEvent(
    val id: String,
    val title: String,
    val subtitle: String,
    val tier: String,
    val icon: ImageVector = Icons.Default.EmojiEvents,
    val accentColor: Color = BrandAmber,
    val badgeMedal: String? = null,
    val isStreakMilestone: Boolean = false
)

private enum class ConfettiShape { RECT, RIBBON, CIRCLE, DIAMOND }

private class ConfettiParticle(
    var x: Float,          // normalized 0f..1f horizontally
    var y: Float,          // normalized 0f..1f vertically
    var vx: Float,         // normalized units / sec
    var vy: Float,         // normalized units / sec
    var widthDp: Float,
    var heightDp: Float,
    var rotationDeg: Float,
    var rotationSpeed: Float,
    var tiltPhase: Float,
    var tiltSpeed: Float,
    var swayPhase: Float,
    var swayAmp: Float,
    var color: Color,
    var shape: ConfettiShape,
    var delaySec: Float
)

private data class TierVisualPalette(
    val primary: Color,
    val secondary: Color,
    val badgeBgColors: List<Color>,
    val starCount: Int,
    val confettiColors: List<Color>
)

private fun resolveTierPalette(event: CelebrationEvent): TierVisualPalette {
    val normalizedTier = event.tier.uppercase()
    return when {
        normalizedTier.contains("MYTHIC") -> TierVisualPalette(
            primary = Color(0xFFFF3B30),
            secondary = Color(0xFFFFD700),
            badgeBgColors = listOf(Color(0xFFFF4D42), Color(0xFF991B1B)),
            starCount = 3,
            confettiColors = listOf(
                Color(0xFFFF3B30), Color(0xFFFFD700), Color(0xFFFF9500),
                Color(0xFFFF2D55), Color(0xFFFFFFFF), BrandViolet
            )
        )
        normalizedTier.contains("LEGENDARY") || normalizedTier.contains("MASTER") -> TierVisualPalette(
            primary = Color(0xFFF59E0B),
            secondary = Color(0xFFFFD700),
            badgeBgColors = listOf(Color(0xFFFFD700), Color(0xFFD97706)),
            starCount = 3,
            confettiColors = listOf(
                Color(0xFFFFD700), Color(0xFFF59E0B), Color(0xFFF97316),
                Color(0xFFFEF08A), BrandRose, BrandCyan
            )
        )
        normalizedTier.contains("EPIC") || normalizedTier.contains("BUILDER") -> TierVisualPalette(
            primary = BrandViolet,
            secondary = BrandPink,
            badgeBgColors = listOf(Color(0xFFA855F7), Color(0xFF5B21B6)),
            starCount = 2,
            confettiColors = listOf(
                BrandViolet, BrandPink, Color(0xFFFFD700),
                BrandCyan, Color(0xFFC084FC), BrandGreen
            )
        )
        normalizedTier.contains("RARE") -> TierVisualPalette(
            primary = Color(0xFF0EA5E9),
            secondary = BrandCyan,
            badgeBgColors = listOf(Color(0xFF38BDF8), Color(0xFF0369A1)),
            starCount = 1,
            confettiColors = listOf(
                Color(0xFF38BDF8), BrandCyan, Color(0xFFFFD700),
                BrandViolet, BrandGreen, Color(0xFFFFFFFF)
            )
        )
        else -> TierVisualPalette(
            primary = BrandGreen,
            secondary = Color(0xFF34D399),
            badgeBgColors = listOf(Color(0xFF34D399), Color(0xFF047857)),
            starCount = if (event.isStreakMilestone) 1 else 0,
            confettiColors = listOf(
                BrandGreen, Color(0xFF34D399), Color(0xFFFFD700),
                BrandCyan, BrandOrange, BrandPink
            )
        )
    }
}

private fun triggerCelebrationHaptic(
    context: Context,
    hapticFallback: HapticFeedback,
    vibrationEnabled: Boolean
) {
    if (!vibrationEnabled) return
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Crisp double-beat celebratory pulse (silent — haptics only)
                val timings = longArrayOf(0L, 35L, 65L, 55L)
                val amplitudes = intArrayOf(0, 140, 0, 220)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0L, 35L, 65L, 55L), -1)
            }
            return
        }
    } catch (_: Exception) {
        // Fall through to Compose haptic feedback
    }

    try {
        hapticFallback.performHapticFeedback(HapticFeedbackType.LongPress)
    } catch (_: Exception) {
        // Ignore if device has no haptic motor
    }
}

private const val CELEBRATION_DURATION_MS = 3000
private const val QUEUE_TRANSITION_GAP_MS = 220L

/**
 * Full-screen edge-to-edge celebration overlay for newly unlocked achievements and streak milestones.
 * Plays physics-driven confetti, a tier-styled trophy popup card, and celebratory haptic vibration.
 * Auto-dismisses after 3 seconds or on tap anywhere, cleanly draining queued multi-unlocks.
 */
@Composable
fun AchievementCelebrationOverlay(
    queue: List<CelebrationEvent>,
    vibrationEnabled: Boolean,
    onDismissCurrent: () -> Unit
) {
    val currentEvent = queue.firstOrNull() ?: return
    val totalPending = queue.size

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val palette = remember(currentEvent.id) { resolveTierPalette(currentEvent) }

    // Keep track of whether we are currently animating out the active event so rapid taps never double-skip
    var isDismissing by remember(currentEvent.id) { mutableStateOf(false) }
    var inInterItemGap by remember(currentEvent.id) { mutableStateOf(false) }

    val cardScale = remember(currentEvent.id) { Animatable(0.76f) }
    val overlayAlpha = remember(currentEvent.id) { Animatable(0f) }
    val badgePopScale = remember(currentEvent.id) { Animatable(0.55f) }
    val countdownProgress = remember(currentEvent.id) { Animatable(1f) }

    fun dismissNow(fast: Boolean) {
        if (isDismissing) return
        isDismissing = true
        coroutineScope.launch {
            val exitDuration = if (fast) 150 else 220
            launch {
                cardScale.animateTo(
                    targetValue = 0.88f,
                    animationSpec = tween(durationMillis = exitDuration, easing = FastOutSlowInEasing)
                )
            }
            overlayAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = exitDuration, easing = FastOutSlowInEasing)
            )
            if (queue.size > 1) {
                inInterItemGap = true
                delay(QUEUE_TRANSITION_GAP_MS)
            }
            onDismissCurrent()
        }
    }

    LaunchedEffect(currentEvent.id) {
        isDismissing = false
        inInterItemGap = false
        triggerCelebrationHaptic(context, haptic, vibrationEnabled)

        // Bouncy card & badge entrance
        launch {
            overlayAlpha.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
        }
        launch {
            cardScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(80L)
            badgePopScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.45f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }

        // Smooth 3-second countdown bar
        countdownProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = CELEBRATION_DURATION_MS,
                easing = LinearEasing
            )
        )

        if (!isDismissing) {
            dismissNow(fast = false)
        }
    }

    Dialog(
        onDismissRequest = { dismissNow(fast = true) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        ConfigureEdgeToEdgeDialogWindow()

        // Clear system dialog dim so our Compose scrim animates cleanly without harsh flashes
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.setDimAmount(0f)
        }

        val interactionSource = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (inInterItemGap) 0f else overlayAlpha.value }
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    dismissNow(fast = true)
                }
                .semantics {
                    contentDescription = "Achievement unlocked: ${currentEvent.title}. Tap anywhere to continue."
                }
                .testTag("achievement_celebration_overlay"),
            contentAlignment = Alignment.Center
        ) {
            // Full-screen physics-driven confetti behind and around the popup card
            ConfettiCelebrationCanvas(
                eventId = currentEvent.id,
                colors = palette.confettiColors,
                modifier = Modifier.fillMaxSize()
            )

            // Centered trophy popup card kept safely inside status & navigation bar insets
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeTopStatusBarPadding()
                    .safeBottomActionBarPadding(extraBottom = APP_SAFE_BOTTOM_GAP, liftWithKeyboard = false)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                CelebrationTrophyCard(
                    event = currentEvent,
                    palette = palette,
                    totalPending = totalPending,
                    cardScale = cardScale.value,
                    badgePopScale = badgePopScale.value,
                    countdownProgress = countdownProgress.value,
                    onTap = { dismissNow(fast = true) }
                )
            }
        }
    }
}

@Composable
private fun CelebrationTrophyCard(
    event: CelebrationEvent,
    palette: TierVisualPalette,
    totalPending: Int,
    cardScale: Float,
    badgePopScale: Float,
    countdownProgress: Float,
    onTap: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "celebration_aura")
    val sunburstAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sunburst_rotation"
    )
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -1.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "badge_shimmer"
    )

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            palette.secondary,
            palette.primary,
            palette.secondary.copy(alpha = 0.7f)
        )
    )

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 18.dp),
        border = BorderStroke(2.dp, borderBrush),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 344.dp)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
            .testTag("achievement_celebration_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.primary.copy(alpha = 0.16f),
                                palette.secondary.copy(alpha = 0.05f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(top = 16.dp, start = 20.dp, end = 20.dp, bottom = 14.dp)
            ) {
                // Queue indicator pill when multiple achievements unlock together
                if (totalPending > 1) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.primary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("celebration_queue_pill")
                    ) {
                        Text(
                            text = "1 of $totalPending unlocked",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (totalPending > 1) 18.dp else 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Rotating Sunburst + Glowing Trophy Medallion
                    Box(
                        modifier = Modifier.size(132.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val outerR = size.minDimension / 2f
                            // Soft radial glow halo
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        palette.secondary.copy(alpha = 0.42f),
                                        palette.primary.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = outerR
                                ),
                                radius = outerR,
                                center = center
                            )
                            // Rotating festive sunburst rays
                            rotate(degrees = sunburstAngle, pivot = center) {
                                val rayCount = 12
                                for (i in 0 until rayCount) {
                                    val angleRad = (i * (360f / rayCount)) * (PI / 180.0)
                                    val spreadRad = 8.0 * (PI / 180.0)
                                    val rayPath = Path().apply {
                                        moveTo(center.x, center.y)
                                        lineTo(
                                            center.x + (outerR * 0.96f * cos(angleRad - spreadRad)).toFloat(),
                                            center.y + (outerR * 0.96f * sin(angleRad - spreadRad)).toFloat()
                                        )
                                        lineTo(
                                            center.x + (outerR * 0.96f * cos(angleRad + spreadRad)).toFloat(),
                                            center.y + (outerR * 0.96f * sin(angleRad + spreadRad)).toFloat()
                                        )
                                        close()
                                    }
                                    drawPath(
                                        path = rayPath,
                                        color = palette.secondary.copy(alpha = 0.22f)
                                    )
                                }
                            }
                        }

                        // Elevated Medallion Container with diagonal shimmer sheen
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .graphicsLayer {
                                    scaleX = badgePopScale
                                    scaleY = badgePopScale
                                }
                                .clip(RoundedCornerShape(24.dp))
                                .background(Brush.verticalGradient(palette.badgeBgColors))
                                .border(
                                    width = 2.5.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color.White.copy(alpha = 0.9f), palette.secondary)
                                    ),
                                    shape = RoundedCornerShape(24.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Shimmer sweep across medallion
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val startX = size.width * shimmerOffset
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.34f),
                                            Color.Transparent
                                        ),
                                        start = Offset(startX - size.width * 0.45f, 0f),
                                        end = Offset(startX + size.width * 0.25f, size.height)
                                    )
                                )
                            }

                            Icon(
                                imageVector = event.icon,
                                contentDescription = event.title,
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                        }

                        // Medal Pill Overlay for Streak Milestones
                        if (!event.badgeMedal.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 14.dp, bottom = 12.dp)
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.5.dp, palette.secondary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = event.badgeMedal, fontSize = 16.sp)
                            }
                        }
                    }

                    // Rarity Stars Row
                    if (palette.starCount > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                        ) {
                            repeat(palette.starCount) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFFC107),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    // Kicker Tier / Milestone Pill
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (event.isStreakMilestone) Icons.Default.LocalFireDepartment else Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (event.isStreakMilestone) {
                                    "STREAK MILESTONE UNLOCKED"
                                } else {
                                    "${event.tier.uppercase()} ACHIEVEMENT"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                color = palette.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Title
                    Text(
                        text = event.title,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("celebration_title")
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Subtitle / Description
                    Text(
                        text = event.subtitle,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Subtle Tap-to-Dismiss Hint
                    Text(
                        text = "Tap anywhere to continue",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f)
                    )
                }
            }

            // Smooth 3-second Auto-Dismiss Countdown Bar along card bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = countdownProgress.coerceIn(0f, 1f))
                        .height(5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.primary, palette.secondary)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun ConfettiCelebrationCanvas(
    eventId: String,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    val particles = remember(eventId) {
        val rng = Random(eventId.hashCode().toLong() xor System.nanoTime())
        val shapes = ConfettiShape.entries
        List(96) { index ->
            val mode = index % 3
            val startX: Float
            val startY: Float
            val vx: Float
            val vy: Float
            val delaySec: Float
            when (mode) {
                // Bottom-left upward festive cannon
                0 -> {
                    startX = 0.06f + rng.nextFloat() * 0.08f
                    startY = 0.88f + rng.nextFloat() * 0.08f
                    vx = 0.28f + rng.nextFloat() * 0.65f
                    vy = -(1.15f + rng.nextFloat() * 0.78f)
                    delaySec = rng.nextFloat() * 0.14f
                }
                // Bottom-right upward festive cannon
                1 -> {
                    startX = 0.86f + rng.nextFloat() * 0.08f
                    startY = 0.88f + rng.nextFloat() * 0.08f
                    vx = -(0.28f + rng.nextFloat() * 0.65f)
                    vy = -(1.15f + rng.nextFloat() * 0.78f)
                    delaySec = rng.nextFloat() * 0.14f
                }
                // Top celebratory shower burst
                else -> {
                    startX = 0.12f + rng.nextFloat() * 0.76f
                    startY = -0.05f - rng.nextFloat() * 0.12f
                    vx = (rng.nextFloat() - 0.5f) * 0.36f
                    vy = 0.18f + rng.nextFloat() * 0.42f
                    delaySec = 0.05f + rng.nextFloat() * 0.45f
                }
            }
            val shape = shapes[rng.nextInt(shapes.size)]
            val widthDp = when (shape) {
                ConfettiShape.RIBBON -> 5f + rng.nextFloat() * 4f
                ConfettiShape.RECT -> 7f + rng.nextFloat() * 5f
                ConfettiShape.CIRCLE -> 6f + rng.nextFloat() * 5f
                ConfettiShape.DIAMOND -> 8f + rng.nextFloat() * 5f
            }
            val heightDp = when (shape) {
                ConfettiShape.RIBBON -> 14f + rng.nextFloat() * 10f
                ConfettiShape.RECT -> 6f + rng.nextFloat() * 6f
                else -> widthDp
            }
            ConfettiParticle(
                x = startX,
                y = startY,
                vx = vx,
                vy = vy,
                widthDp = widthDp,
                heightDp = heightDp,
                rotationDeg = rng.nextFloat() * 360f,
                rotationSpeed = (rng.nextFloat() - 0.5f) * 420f,
                tiltPhase = rng.nextFloat() * (2f * PI.toFloat()),
                tiltSpeed = 4f + rng.nextFloat() * 6f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                swayAmp = 0.06f + rng.nextFloat() * 0.08f,
                color = colors[rng.nextInt(colors.size)],
                shape = shape,
                delaySec = delaySec
            )
        }
    }

    var frameTick by remember(eventId) { mutableLongStateOf(0L) }
    var elapsedSec by remember(eventId) { mutableStateOf(0f) }

    LaunchedEffect(eventId) {
        var lastNanos = 0L
        val startNanos = withFrameNanos { it }
        lastNanos = startNanos
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now
            val totalElapsed = (now - startNanos) / 1_000_000_000f
            elapsedSec = totalElapsed

            val gravity = 1.18f
            val airDrag = (1f - 0.85f * dt).coerceIn(0.85f, 1f)

            for (p in particles) {
                if (totalElapsed < p.delaySec) continue
                p.vy += gravity * dt
                p.vx *= airDrag
                p.vy *= (1f - 0.35f * dt).coerceIn(0.9f, 1f)
                p.swayPhase += 3.5f * dt
                p.x += (p.vx + sin(p.swayPhase) * p.swayAmp) * dt
                p.y += p.vy * dt
                p.rotationDeg = (p.rotationDeg + p.rotationSpeed * dt) % 360f
                p.tiltPhase += p.tiltSpeed * dt
            }
            frameTick = now
            if (totalElapsed > 3.6f) break
        }
    }

    Canvas(modifier = modifier) {
        // Read frameTick so Compose redraws smoothly each frame
        val _tick = frameTick
        val w = size.width
        val h = size.height
        val densityPx = density

        // Gentle fade out in the final 0.55s of the celebration
        val globalFade = if (elapsedSec > 2.45f) {
            (1f - ((elapsedSec - 2.45f) / 0.65f)).coerceIn(0f, 1f)
        } else {
            1f
        }

        for (p in particles) {
            if (elapsedSec < p.delaySec) continue
            if (p.y > 1.18f || p.x < -0.15f || p.x > 1.15f) continue

            val cx = p.x * w
            val cy = p.y * h
            val pw = p.widthDp * densityPx
            val ph = p.heightDp * densityPx
            val tiltFactor = (0.28f + 0.72f * kotlin.math.abs(cos(p.tiltPhase)))
            val particleColor = p.color.copy(alpha = 0.94f * globalFade)

            rotate(degrees = p.rotationDeg, pivot = Offset(cx, cy)) {
                when (p.shape) {
                    ConfettiShape.RECT, ConfettiShape.RIBBON -> {
                        val drawnW = pw * tiltFactor
                        drawRoundRect(
                            color = particleColor,
                            topLeft = Offset(cx - drawnW / 2f, cy - ph / 2f),
                            size = Size(drawnW, ph),
                            cornerRadius = CornerRadius(2f * densityPx, 2f * densityPx)
                        )
                    }
                    ConfettiShape.CIRCLE -> {
                        drawCircle(
                            color = particleColor,
                            radius = (pw / 2f) * tiltFactor,
                            center = Offset(cx, cy)
                        )
                    }
                    ConfettiShape.DIAMOND -> {
                        val halfW = (pw / 2f) * tiltFactor
                        val halfH = ph / 2f
                        val diamond = Path().apply {
                            moveTo(cx, cy - halfH)
                            lineTo(cx + halfW, cy)
                            lineTo(cx, cy + halfH)
                            lineTo(cx - halfW, cy)
                            close()
                        }
                        drawPath(path = diamond, color = particleColor)
                    }
                }
            }
        }
    }
}
