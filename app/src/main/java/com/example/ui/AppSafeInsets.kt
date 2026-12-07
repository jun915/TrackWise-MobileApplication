package com.example.ui

import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Standard comfortable clearance above Android system navigation bars
 * (3-button navigation, gesture pill, or tablet taskbar) and the on-screen keyboard.
 * 16dp exceeds 10 physical pixels on every Android screen density.
 */
val APP_SAFE_BOTTOM_GAP: Dp = 16.dp

@Immutable
data class SafeWindowInsetsState(
    val statusBarTop: Dp = 0.dp,
    val navBarBottom: Dp = 0.dp
)

val LocalSafeWindowInsets = compositionLocalOf { SafeWindowInsetsState() }

/**
 * Captures the authoritative system bar and gesture-bar insets from the host Activity
 * window and provides them down the entire Compose tree (including separate Dialog and
 * ModalBottomSheet windows where OEM Android builds often fail to propagate navigationBars insets).
 *
 * Performance note: Only tracks static system bar insets at the root via WindowInsets listener
 * (never global layout passes or IME animation frames) so scrolling, typing, and keyboard
 * animations never trigger root-level recompositions.
 */
@Composable
fun ProvideAppSafeWindowInsets(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val view = LocalView.current

    var observedStatusTop by remember { mutableStateOf(0.dp) }
    var observedNavBottom by remember { mutableStateOf(0.dp) }

    fun applyRootInsets(rootInsets: WindowInsetsCompat?) {
        if (rootInsets == null) return
        with(density) {
            val statusPx = rootInsets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val navPx = rootInsets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val tappablePx = rootInsets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom
            val gesturePx = rootInsets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom
            val sysBarsPx = rootInsets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom

            val topDp = statusPx.toDp()
            val navDp = maxOf(navPx, tappablePx, gesturePx, sysBarsPx).toDp()

            if (topDp > 0.dp && topDp != observedStatusTop) observedStatusTop = topDp
            if (navDp > 0.dp && navDp != observedNavBottom) observedNavBottom = navDp
        }
    }

    DisposableEffect(view, density) {
        applyRootInsets(ViewCompat.getRootWindowInsets(view))
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            applyRootInsets(insets)
            ViewCompat.onApplyWindowInsets(v, insets)
        }
        ViewCompat.requestApplyInsets(view)
        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(view, null)
        }
    }

    val composeStatusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val composeNavBottom = maxOf(
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        WindowInsets.tappableElement.asPaddingValues().calculateBottomPadding(),
        WindowInsets.mandatorySystemGestures.asPaddingValues().calculateBottomPadding(),
        WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
    )

    SideEffect {
        if (composeStatusTop > 0.dp && composeStatusTop != observedStatusTop) {
            observedStatusTop = composeStatusTop
        }
        if (composeNavBottom > 0.dp && composeNavBottom != observedNavBottom) {
            observedNavBottom = composeNavBottom
        }
    }

    val effectiveTop = maxOf(composeStatusTop, observedStatusTop)
    val effectiveNav = maxOf(composeNavBottom, observedNavBottom)
    val state = remember(effectiveTop, effectiveNav) {
        SafeWindowInsetsState(
            statusBarTop = effectiveTop,
            navBarBottom = effectiveNav
        )
    }

    CompositionLocalProvider(LocalSafeWindowInsets provides state) {
        content()
    }
}

/**
 * Configures a Compose Dialog's Android Window for true full-screen edge-to-edge layout
 * and keyboard resize reporting so docked bottom buttons align reliably above both
 * system navigation bars and the on-screen keyboard on every Android device/OEM.
 */
@Composable
fun ConfigureEdgeToEdgeDialogWindow() {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        @Suppress("DEPRECATION")
        window.statusBarColor = AndroidColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }
}

@Composable
fun rememberEffectiveStatusBarTop(): Dp {
    val hostInsets = LocalSafeWindowInsets.current
    val localTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    return maxOf(localTop, hostInsets.statusBarTop)
}

@Composable
fun rememberEffectiveNavBarBottom(): Dp {
    val hostInsets = LocalSafeWindowInsets.current
    val localNav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val localTappable = WindowInsets.tappableElement.asPaddingValues().calculateBottomPadding()
    val localGesture = WindowInsets.mandatorySystemGestures.asPaddingValues().calculateBottomPadding()
    val localSysBars = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
    return maxOf(localNav, localTappable, localGesture, localSysBars, hostInsets.navBarBottom)
}

@Composable
fun rememberEffectiveImeBottom(): Dp {
    return WindowInsets.ime.asPaddingValues().calculateBottomPadding()
}

@Composable
fun rememberSafeBottomPadding(
    extraBottom: Dp = APP_SAFE_BOTTOM_GAP,
    liftWithKeyboard: Boolean = true
): Dp {
    val navBottom = rememberEffectiveNavBarBottom()
    val imeBottom = if (liftWithKeyboard) rememberEffectiveImeBottom() else 0.dp
    return maxOf(navBottom, imeBottom) + extraBottom
}

/**
 * Applies top padding matching the effective status bar height plus optional extra spacing.
 */
@Composable
fun Modifier.safeTopStatusBarPadding(extraTop: Dp = 0.dp): Modifier {
    val topInset = rememberEffectiveStatusBarTop()
    return this.padding(top = topInset + extraTop)
}

/**
 * Applies guaranteed bottom clearance above the system navigation bar (3-button or gesture)
 * and optionally lifts smoothly above the on-screen keyboard when active.
 */
@Composable
fun Modifier.safeBottomActionBarPadding(
    extraBottom: Dp = APP_SAFE_BOTTOM_GAP,
    liftWithKeyboard: Boolean = true
): Modifier {
    val bottomInset = rememberSafeBottomPadding(
        extraBottom = extraBottom,
        liftWithKeyboard = liftWithKeyboard
    )
    return this.padding(bottom = bottomInset)
}

/**
 * Reusable bottom spacer ensuring scrollable lists, forms, and sheets can always scroll
 * their final interactive button comfortably above the system navigation bar or keyboard.
 */
@Composable
fun SafeBottomSpacer(
    extraBottom: Dp = APP_SAFE_BOTTOM_GAP,
    liftWithKeyboard: Boolean = true
) {
    val height = rememberSafeBottomPadding(
        extraBottom = extraBottom,
        liftWithKeyboard = liftWithKeyboard
    )
    Spacer(modifier = Modifier.height(height))
}
