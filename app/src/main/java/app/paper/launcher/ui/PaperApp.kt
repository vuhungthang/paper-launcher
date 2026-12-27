package app.paper.launcher.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import app.paper.launcher.core.DateFormatting
import app.paper.launcher.core.Motion
import java.time.ZonedDateTime
import java.util.TimeZone
import kotlinx.coroutines.delay

@Composable
fun PaperApp(vm: LauncherViewModel) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val look = remember(vm.style, dark) { PaperLooks.forLook(vm.style, dark) }
    val activity = context as? Activity

    SideEffect {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
            window.isNavigationBarContrastEnforced = false
        }
    }

    val motionMs = if (vm.reduceMotion) 0 else Motion.DURATION_MS
    val insets = rememberInsets()

    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    // One-shot wake at the next local midnight; system time/date/zone/locale broadcasts
    // and resume refresh handle everything else. No constantly polling timer.
    val currentDate = now.toLocalDate()
    val currentZone = now.zone
    LaunchedEffect(currentDate, currentZone) {
        val nowZoned = ZonedDateTime.now()
        val waitMs = DateFormatting.millisUntilNextMidnight(nowZoned) + 50L
        if (waitMs > 0L) delay(waitMs)
        now = ZonedDateTime.now()
    }
    LaunchedEffect(vm.dateRefreshTick) {
        now = ZonedDateTime.now()
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_TIMEZONE_CHANGED) {
                    runCatching { TimeZone.setDefault(null) }
                }
                now = ZonedDateTime.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    val labels = remember(now, locale) { DateFormatting.format(now, locale) }

    BackHandler(enabled = true) {
        when {
            vm.picker != null -> vm.closePicker()
            vm.showOptions -> vm.closeOptions()
            vm.menuTarget != null -> vm.closeMenu()
            vm.screen != LauncherScreen.HOME || vm.query.isNotEmpty() -> vm.goHome()
            else -> Unit
        }
    }

    Box(Modifier.fillMaxSize().paperSurface(look)) {
        val overlayOpen = vm.menuTarget != null || vm.showOptions || vm.picker != null
        Box(Modifier.fillMaxSize().hideAccessibilityWhen(overlayOpen)) {
            Crossfade(
                targetState = vm.screen,
                animationSpec = tween(durationMillis = motionMs, easing = FastOutSlowInEasing),
                label = "screen",
            ) { screen ->
                when (screen) {
                    LauncherScreen.HOME -> HomeScreen(vm, look, labels, Modifier.fillMaxSize())
                    LauncherScreen.ALL_APPS -> AllAppsScreen(vm, look, labels, Modifier.fillMaxSize())
                }
            }
            EdgeAlphabetOverlay(vm, look, motionMs, Modifier.matchParentSize())
        }
        val hideMenu = vm.showOptions || vm.picker != null
        vm.menuTarget?.let {
            Box(Modifier.fillMaxSize().hideAccessibilityWhen(hideMenu)) {
                ContextMenuOverlay(vm, look, insets)
            }
        }
        if (vm.showOptions) {
            Box(Modifier.fillMaxSize().hideAccessibilityWhen(vm.picker != null)) {
                OptionsOverlay(vm, look, insets)
            }
        }
        vm.picker?.let { PickerOverlay(vm, look, insets) }
        vm.message?.let { text ->
            QuietMessage(text, look, Modifier.align(Alignment.BottomCenter))
        }
    }
}
