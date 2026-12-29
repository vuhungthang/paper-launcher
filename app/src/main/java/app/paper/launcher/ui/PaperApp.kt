package app.paper.launcher.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.core.view.WindowCompat
import app.paper.launcher.core.DateFormatting
import app.paper.launcher.core.HeaderFormatting
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.Motion
import app.paper.launcher.core.TimeScheduling
import app.paper.launcher.platform.AndroidDatePatternProvider
import java.time.ZonedDateTime
import java.util.TimeZone
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val FONT_PRELOAD_DELAY_MS = 300L

@Composable
fun PaperApp(vm: LauncherViewModel) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val look = remember(vm.style, dark) { PaperLooks.forLook(vm.style, dark) }
    val activity = context as? Activity
    val fontResolver = LocalFontFamilyResolver.current
    LaunchedEffect(fontResolver) {
        // Wait until the first home frame has been presented, then preload the four
        // handwriting families once, sequentially, on a dedicated low-priority thread
        // into the resolver cache that Blocking text resolution later reads.
        withFrameNanos { }
        delay(FONT_PRELOAD_DELAY_MS)
        val dispatcher = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "paper-font-preload").apply {
                priority = Thread.MIN_PRIORITY
                isDaemon = true
            }
        }.asCoroutineDispatcher()
        try {
            withContext(dispatcher) {
                for (style in LetteringStyle.entries) {
                    if (!LetteringPolicy.usesHandwrittenHeader(style)) continue
                    try {
                        fontResolver.preload(PaperFonts.lettering(style))
                    } catch (_: Throwable) {
                    }
                }
            }
        } finally {
            dispatcher.close()
        }
    }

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
    val lettering = remember(vm.letteringStyle, locale) {
        LetteringPolicy.resolve(vm.letteringStyle, locale)
    }
    val defaultHeader = LetteringPolicy.usesDefaultHeader(vm.clockStyle, vm.calendarStyle, lettering)
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var hourFormatTick by remember { mutableIntStateOf(0) }
    var timeRefreshTick by remember { mutableIntStateOf(0) }
    val is24Hour = if (defaultHeader) {
        false
    } else {
        remember(locale, hourFormatTick, vm.dateRefreshTick) {
            android.text.format.DateFormat.is24HourFormat(context)
        }
    }
    val currentDate = now.toLocalDate()
    val currentZone = now.zone
    val homeNow = if (defaultHeader) remember(currentDate) { now } else now
    val fullSizeModifier = remember { Modifier.fillMaxSize() }
    val labels = remember(currentDate, locale) {
        DateFormatting.format(now, locale, AndroidDatePatternProvider)
    }
    val effectiveClock = remember(vm.clockStyle, locale) {
        HeaderFormatting.effectiveClock(vm.clockStyle, locale)
    }
    val homeVisible = vm.screen == LauncherScreen.HOME &&
        !vm.showOptions &&
        vm.picker == null
    val minuteActive = TimeScheduling.minuteTickActive(
        activityResumed = vm.activityResumed,
        homeVisible = homeVisible,
        clock = effectiveClock,
    )
    // Minute tick only while home is visible with a clock; otherwise a looping midnight
    // wait while resumed. Both wait until after the boundary and re-arm in a loop; nothing
    // is scheduled in the background and no wake lock is held.
    LaunchedEffect(
        minuteActive,
        vm.activityResumed,
        currentDate,
        currentZone,
        locale,
        vm.clockStyle,
        timeRefreshTick,
    ) {
        if (!vm.activityResumed) return@LaunchedEffect
        if (minuteActive) {
            now = ZonedDateTime.now()
            while (true) {
                val waitMs = TimeScheduling.millisUntilNextMinute(ZonedDateTime.now())
                delay(TimeScheduling.wakeDelayMs(waitMs))
                now = ZonedDateTime.now()
            }
        } else {
            while (true) {
                val waitMs = DateFormatting.millisUntilNextMidnight(ZonedDateTime.now())
                delay(TimeScheduling.wakeDelayMs(waitMs))
                now = ZonedDateTime.now()
            }
        }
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
                hourFormatTick++
                timeRefreshTick++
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
        val hourFormatObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                hourFormatTick++
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.TIME_12_24),
                false,
                hourFormatObserver,
            )
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { context.contentResolver.unregisterContentObserver(hourFormatObserver) }
        }
    }

    BackHandler(enabled = true) {
        when {
            vm.picker != null -> vm.closePicker()
            vm.settingsChapter != null -> vm.closeSettingsChapter()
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
                    LauncherScreen.HOME -> HomeScreen(
                        vm = vm,
                        look = look,
                        labels = labels,
                        lettering = lettering,
                        now = homeNow,
                        locale = locale,
                        is24Hour = is24Hour,
                        modifier = fullSizeModifier,
                    )
                    LauncherScreen.ALL_APPS -> AllAppsScreen(vm, look, labels, fullSizeModifier)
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
                OptionsOverlay(vm, look, insets, today = now.toLocalDate())
            }
        }
        vm.picker?.let { PickerOverlay(vm, look, insets) }
        vm.message?.let { text ->
            QuietMessage(text, look, Modifier.align(Alignment.BottomCenter))
        }
    }
}
