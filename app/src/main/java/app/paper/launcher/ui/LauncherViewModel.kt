package app.paper.launcher.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.paper.launcher.core.AllAppsGrouping
import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.AppFreshnessPolicy
import app.paper.launcher.core.AppListGrouping
import app.paper.launcher.core.AppLoadInput
import app.paper.launcher.core.AppLoadReducer
import app.paper.launcher.core.AppLoadRetryPolicy
import app.paper.launcher.core.AppLoadState
import app.paper.launcher.core.AppRefreshPolicy
import app.paper.launcher.core.AppSearch
import app.paper.launcher.core.CalendarStyle
import app.paper.launcher.core.ClockStyle
import app.paper.launcher.core.DefaultFavorites
import app.paper.launcher.core.DefaultLauncherFallbackTarget
import app.paper.launcher.core.DefaultLauncherPolicy
import app.paper.launcher.core.DefaultLauncherState
import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoriteMerge
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.core.FavoritesDefaultsPolicy
import app.paper.launcher.core.FavoritesFeedback
import app.paper.launcher.core.FavoritesLoadOutcome
import app.paper.launcher.core.FavoritesLoadRetry
import app.paper.launcher.core.FavoritesReconciler
import app.paper.launcher.core.FavoritesRepository
import app.paper.launcher.core.HeaderTapGuard
import app.paper.launcher.core.HomeMode
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.MarginaliaOffsetPolicy
import app.paper.launcher.core.MarginaliaQuote
import app.paper.launcher.core.MarginaliaQuoteCodec
import app.paper.launcher.core.MarginaliaQuotes
import app.paper.launcher.core.MarginaliaSelection
import app.paper.launcher.core.Motion
import app.paper.launcher.core.OrderedQueryGate
import app.paper.launcher.core.PendingRoleRequestResult
import app.paper.launcher.core.PreferenceWriteBuffer
import app.paper.launcher.core.PreferenceWriteRetry
import app.paper.launcher.core.RefreshObservation
import app.paper.launcher.core.RefreshQueue
import app.paper.launcher.core.SettingsChapter
import app.paper.launcher.core.SettingsIntentPolicy
import app.paper.launcher.core.SettingsNavigationPolicy
import app.paper.launcher.core.StoredChoicePolicy
import app.paper.launcher.core.StyleSetting
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import app.paper.launcher.platform.FileFavoriteStorage
import app.paper.launcher.platform.LauncherAppsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LauncherScreen {
    HOME,
    ALL_APPS,
}

data class ScrollRequest(
    val letter: Char?,
    val top: Boolean,
    val nonce: Long,
)

data class ContextTarget(
    val entry: AppEntry,
)

sealed interface PickerRequest {
    data object Add : PickerRequest
    data class Replace(val key: AppKey) : PickerRequest
}

private data class StartupInfo(
    val style: StyleSetting,
    val clock: ClockStyle,
    val calendar: CalendarStyle,
    val lettering: LetteringStyle,
    val homeMode: HomeMode,
    val customQuotes: List<MarginaliaQuote>,
    val quoteOffset: Long,
    val mainUserSerial: Long,
    val animatorScale: Float,
    val chooseHomeSettingsHint: Boolean,
)

private data class LoadedOutcome(
    val state: AppLoadState,
    val observation: RefreshObservation,
    val query: String,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val app: Application = application
    private val repo = LauncherAppsRepository(application)
    private val favoritesRepo = FavoritesRepository(FileFavoriteStorage(application))
    private fun preferences(): SharedPreferences = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var style by mutableStateOf(StyleSetting.DEFAULT)
        private set
    var clockStyle by mutableStateOf(ClockStyle.DEFAULT)
        private set
    var calendarStyle by mutableStateOf(CalendarStyle.DEFAULT)
        private set
    var letteringStyle by mutableStateOf(LetteringStyle.DEFAULT)
        private set
    var homeMode by mutableStateOf(HomeMode.DEFAULT)
        private set
    var customQuotes by mutableStateOf<List<MarginaliaQuote>>(emptyList())
        private set
    var quoteOffset by mutableLongStateOf(0L)
        private set
    var activityResumed by mutableStateOf(false)
        private set
    var screen by mutableStateOf(LauncherScreen.HOME)
        private set
    var query by mutableStateOf("")
        private set
    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var appsLoaded by mutableStateOf(false)
        private set
    var favorites by mutableStateOf<List<Favorite>>(emptyList())
        private set
    var visibleFavorites by mutableStateOf<List<Favorite>>(emptyList())
        private set
    var initialized by mutableStateOf(false)
        private set
    var mainUserSerial by mutableLongStateOf(0L)
        private set
    var dateRefreshTick by mutableIntStateOf(0)
        private set
    var alphabetVisible by mutableStateOf(false)
        private set
    var scrubCancelSignal by mutableIntStateOf(0)
        private set
    var alphabetLetters by mutableStateOf(('A'..'Z').toList())
        private set
    var selectedLetter by mutableStateOf('A')
        private set
    var scrollRequest by mutableStateOf<ScrollRequest?>(null)
        private set
    var menuTarget by mutableStateOf<ContextTarget?>(null)
        private set
    var showOptions by mutableStateOf(false)
        private set
    var settingsChapter by mutableStateOf(SettingsNavigationPolicy.INITIAL_CHAPTER)
        private set
    var picker by mutableStateOf<PickerRequest?>(null)
        private set
    var pickerQuery by mutableStateOf("")
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var reduceMotion by mutableStateOf(false)
        private set
    var defaultLauncherState by mutableStateOf(DefaultLauncherState.UNKNOWN)
        private set
    var showChooseHomeSettings by mutableStateOf(false)
        private set
    var groupedApps by mutableStateOf(AppListGrouping.EMPTY)
        private set
    var pickerApps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var pickerHasCandidates by mutableStateOf(true)
        private set

    private var favoritesLoaded = false
    private var favoritesWriteBlocked = false
    private var favoritesStoreUnavailable = false
    private var favoritesReloadJob: Job? = null
    private val pendingMutations = ArrayDeque<(List<Favorite>) -> List<Favorite>>()
    private val saveQueue = ArrayDeque<FavoritesData>()
    private var saveJob: Job? = null
    private var suspendedAppKeys: Set<AppKey> = emptySet()
    private var appsByKey: Map<AppKey, AppEntry> = emptyMap()
    private var lastObservation: RefreshObservation? = null
    private val refreshQueue = RefreshQueue()
    private var refreshLoopJob: Job? = null
    private var resumeCheckJob: Job? = null
    private var roleRefreshJob: Job? = null
    private val roleQueryGate = OrderedQueryGate()
    private val pendingRoleRequestResult = PendingRoleRequestResult()
    private val settingsBuffer = PreferenceWriteBuffer()
    private var settingsWriteJob: Job? = null
    private var styleChosen = false
    private var clockChosen = false
    private var calendarChosen = false
    private var letteringChosen = false
    private var homeModeChosen = false
    private var customQuotesChosen = false
    private var quoteOffsetChosen = false
    private var settledCheckJob: Job? = null
    private var lastFullCheckElapsedRealtimeMs: Long? = null
    private var fullGrouping: AppListGrouping = AppListGrouping.EMPTY
    private val mainHandler = Handler(Looper.getMainLooper())

    private var messageJob: Job? = null
    private var scrollNonce = 0L
    private var lastHeaderTapNavigationUptimeMs: Long? = null
    private var callbackRegistered = false
    private var packageReceiver: BroadcastReceiver? = null
    private var profileReceiver: BroadcastReceiver? = null
    private var motionObserver: ContentObserver? = null

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle?) {
            refreshApps()
        }

        override fun onPackageRemoved(packageName: String, user: UserHandle?) {
            refreshApps()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle?) {
            refreshApps()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
            refreshApps()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
            refreshApps()
        }

        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) {
            refreshApps()
        }

        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) {
            refreshApps()
        }
    }

    init {
        viewModelScope.launch {
            loadFavoritesThenStart()
        }
        registerObservers()
    }

    private suspend fun loadFavoritesThenStart() {
        val outcome = withContext(Dispatchers.IO) {
            FavoritesLoadRetry.load { favoritesRepo.loadOutcome() }
        }
        when (outcome) {
            is FavoritesLoadOutcome.Loaded -> {
                favorites = outcome.data.favorites
                initialized = outcome.data.initialized
                favoritesWriteBlocked = !outcome.storageReadable
                favoritesStoreUnavailable = false
            }

            FavoritesLoadOutcome.Unreadable -> {
                favorites = emptyList()
                initialized = false
                favoritesWriteBlocked = true
                favoritesStoreUnavailable = true
            }
        }
        favoritesLoaded = true

        // Apply edits or removal signals that arrived before the saved list was read.
        var mutated = false
        while (pendingMutations.isNotEmpty()) {
            val transformed = pendingMutations.removeFirst()(favorites)
            if (transformed != favorites) {
                favorites = transformed
                mutated = true
                initialized = true
            }
        }
        refreshVisibleFromApps()
        if (mutated) {
            if (favoritesWriteBlocked || favoritesStoreUnavailable) {
                showStorageUnavailableWarning()
            } else {
                persistFavorites(favorites, initialized)
            }
        }

        val startup = withContext(Dispatchers.IO) {
            val prefs = preferences()
            val storedStyle = StyleSetting.fromStored(
                runCatching { prefs.getString(KEY_STYLE, null) }.getOrNull()
            )
            val storedClock = ClockStyle.fromStored(
                runCatching { prefs.getString(KEY_CLOCK, null) }.getOrNull()
            )
            val storedCalendar = CalendarStyle.fromStored(
                runCatching { prefs.getString(KEY_CALENDAR, null) }.getOrNull()
            )
            val storedLettering = LetteringStyle.fromStored(
                runCatching { prefs.getString(KEY_LETTERING, null) }.getOrNull()
            )
            val storedHomeMode = HomeMode.fromStored(
                runCatching { prefs.getString(KEY_HOME_MODE, null) }.getOrNull()
            )
            val storedCustomQuotes = runCatching {
                MarginaliaQuoteCodec.decode(prefs.getString(KEY_CUSTOM_QUOTES, null))
            }.getOrDefault(emptyList())
            // A wrong-type stored value (e.g. an Int under this key) makes getString
            // throw ClassCastException; that, like any bad value, safely means 0.
            val storedMarginaliaOffset = MarginaliaOffsetPolicy.parseStored(
                try {
                    prefs.getString(KEY_MARGINALIA_OFFSET, null)
                } catch (_: ClassCastException) {
                    null
                } catch (_: Throwable) {
                    null
                }
            )
            val serial = repo.mainUserSerial()
            val scale = runCatching {
                Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }.getOrDefault(1f)
            val chooseHint = runCatching { prefs.getBoolean(KEY_CHOOSE_HOME_SETTINGS, false) }.getOrDefault(false)
            StartupInfo(
                storedStyle, storedClock, storedCalendar, storedLettering,
                storedHomeMode, storedCustomQuotes, storedMarginaliaOffset, serial, scale, chooseHint,
            )
        }
        if (!styleChosen) {
            val resolved = StoredChoicePolicy.resolve(style, startup.style, styleChosen)
            if (style != resolved) style = resolved
        }
        if (!clockChosen) {
            val resolved = StoredChoicePolicy.resolve(clockStyle, startup.clock, clockChosen)
            if (clockStyle != resolved) clockStyle = resolved
        }
        if (!calendarChosen) {
            val resolved = StoredChoicePolicy.resolve(calendarStyle, startup.calendar, calendarChosen)
            if (calendarStyle != resolved) calendarStyle = resolved
        }
        if (!letteringChosen) {
            val resolved = StoredChoicePolicy.resolve(letteringStyle, startup.lettering, letteringChosen)
            if (letteringStyle != resolved) letteringStyle = resolved
        }
        if (!homeModeChosen) {
            val resolved = StoredChoicePolicy.resolve(homeMode, startup.homeMode, homeModeChosen)
            if (homeMode != resolved) homeMode = resolved
        }
        if (!customQuotesChosen) {
            val resolved = StoredChoicePolicy.resolve(customQuotes, startup.customQuotes, customQuotesChosen)
            if (customQuotes != resolved) customQuotes = resolved
        }
        if (!quoteOffsetChosen) {
            val resolved = StoredChoicePolicy.resolve(quoteOffset, startup.quoteOffset, quoteOffsetChosen)
            if (quoteOffset != resolved) quoteOffset = resolved
        }
        if (mainUserSerial != startup.mainUserSerial) mainUserSerial = startup.mainUserSerial
        val motionReduced = Motion.effectiveDuration(startup.animatorScale) == 0
        if (reduceMotion != motionReduced) reduceMotion = motionReduced
        if (showChooseHomeSettings != startup.chooseHomeSettingsHint) {
            showChooseHomeSettings = startup.chooseHomeSettingsHint
        }
        refreshRoleState()
        refreshApps()
    }

    private fun registerObservers() {
        runCatching {
            repo.registerCallback(launcherCallback)
            callbackRegistered = true
        }

        val pkgReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val received = intent ?: return
                val pkg = received.data?.schemeSpecificPart ?: return
                when (received.action) {
                    Intent.ACTION_PACKAGE_REMOVED -> {
                        val replacing = received.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                        val dataRemoved = received.getBooleanExtra(Intent.EXTRA_DATA_REMOVED, false)
                        if (!replacing && dataRemoved) {
                            handleFullRemoval(pkg, received)
                        }
                    }

                    Intent.ACTION_PACKAGE_FULLY_REMOVED -> {
                        handleFullRemoval(pkg, received)
                    }
                }
                refreshApps()
            }
        }
        packageReceiver = pkgReceiver
        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
            addDataScheme("package")
        }
        runCatching { app.registerReceiver(pkgReceiver, packageFilter) }

        val profiles = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refreshApps()
            }
        }
        profileReceiver = profiles
        val profileFilter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            if (Build.VERSION.SDK_INT >= 34) {
                addAction(Intent.ACTION_PROFILE_ADDED)
                addAction(Intent.ACTION_PROFILE_REMOVED)
            }
            if (Build.VERSION.SDK_INT >= 35) {
                addAction(Intent.ACTION_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            }
            addAction(Intent.ACTION_PACKAGES_SUSPENDED)
            addAction(Intent.ACTION_PACKAGES_UNSUSPENDED)
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE)
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        runCatching { app.registerReceiver(profiles, profileFilter) }

        val observer = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                refreshMotionScale()
            }
        }
        motionObserver = observer
        runCatching {
            app.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer,
            )
        }
    }

    private fun handleFullRemoval(pkg: String, intent: Intent) {
        // Package broadcasts carry the user id in the platform-only int extra
        // EXTRA_USER_HANDLE ("android.intent.extra.user_handle").
        val userId = runCatching { intent.getIntExtra(EXTRA_USER_HANDLE, -1) }.getOrDefault(-1)
        if (userId < 0) return
        updateFavorites { list ->
            FavoriteListOps.removeForFullRemoval(list, pkg, userId) { repo.serialForUserId(it) }
        }
    }

    fun onActivityResumed() {
        if (!activityResumed) activityResumed = true
        dateRefreshTick++
        // A configuration change cancels any in-flight scrub gesture; never leave the
        // alphabet stuck visible after rotation.
        if (alphabetVisible) {
            alphabetVisible = false
            scrubCancelSignal++
        }
        refreshRoleState()
        refreshAppsOnResume()
        refreshMotionScale()
        reloadFavoritesIfNeeded()
        retryPendingSettingsOnResume()
    }

    fun onActivityPaused() {
        if (activityResumed) activityResumed = false
        settledCheckJob?.cancel()
        settledCheckJob = null
        resumeCheckJob?.cancel()
        resumeCheckJob = null
    }

    private fun refreshRoleState() {
        queryDefaultLauncherState()
    }

    private fun queryDefaultLauncherState() {
        val ticket = roleQueryGate.issue()
        roleRefreshJob?.cancel()
        roleRefreshJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repo.queryDefaultLauncherState() }
            if (!roleQueryGate.accept(ticket)) return@launch
            applyDefaultLauncherState(result)
            handlePendingRoleRequestResult()
        }
    }

    private fun applyDefaultLauncherState(result: DefaultLauncherState) {
        val resolved = DefaultLauncherPolicy.applyQueryResult(defaultLauncherState, result)
        if (defaultLauncherState != resolved) defaultLauncherState = resolved
        if (result != DefaultLauncherState.UNKNOWN) {
            applyChooseHomeSettingsHint(
                DefaultLauncherPolicy.chooseHintAfterRoleObserved(
                    current = showChooseHomeSettings,
                    roleHeld = result == DefaultLauncherState.DEFAULT,
                ),
            )
        }
    }

    private fun handlePendingRoleRequestResult() {
        val resultCode = pendingRoleRequestResult.take() ?: return
        val stateAfterQuery = defaultLauncherState
        val roleHeld = stateAfterQuery == DefaultLauncherState.DEFAULT
        val outcome = DefaultLauncherPolicy.classifyRequestResult(resultCode, roleHeld)
        applyChooseHomeSettingsHint(
            DefaultLauncherPolicy.chooseHintAfterRoleResult(
                current = showChooseHomeSettings,
                roleHeld = roleHeld,
                outcome = outcome,
            ),
        )
        if (DefaultLauncherPolicy.needsSettingsFallback(outcome)) {
            openDefaultLauncherFallback()
        }
    }

    private fun refreshAppsOnResume() {
        if (!favoritesLoaded) return
        if (!appsLoaded) {
            if (refreshLoopJob?.isActive != true) requestAppsRefresh(0L)
            return
        }
        resumeCheckJob?.cancel()
        resumeCheckJob = viewModelScope.launch {
            val previous = lastObservation
            val current = withContext(Dispatchers.IO) {
                runCatching { readObservation(previous?.packageSequence) }.getOrNull()
            }
            if (!activityResumed) return@launch
            val signals = AppRefreshPolicy.diffObservation(previous, current)
            val active = refreshLoopJob?.isActive == true || refreshQueue.inFlight
            if (AppRefreshPolicy.shouldRefreshOnResume(
                    appsLoaded = appsLoaded,
                    refreshInFlight = active,
                    dirty = refreshQueue.hasPending(),
                    signals = signals,
                )
            ) {
                requestAppsRefresh(0L)
                return@launch
            }
            val hasOtherProfiles = AppFreshnessPolicy.hasOtherProfiles(current)
            if (AppFreshnessPolicy.shouldScheduleSettledFullCheck(
                    activityResumed = activityResumed,
                    changedPackagesReportedNoChange = signals.packagesChanged == false,
                    hasOtherProfiles = hasOtherProfiles,
                    nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                    lastFullCheckElapsedRealtimeMs = lastFullCheckElapsedRealtimeMs,
                )
            ) {
                scheduleSettledFullCheck(hasOtherProfiles)
            }
        }
    }

    private fun scheduleSettledFullCheck(hasOtherProfiles: Boolean) {
        settledCheckJob?.cancel()
        settledCheckJob = viewModelScope.launch {
            delay(AppFreshnessPolicy.SETTLED_DELAY_MS)
            if (!activityResumed) return@launch
            val now = SystemClock.elapsedRealtime()
            if (!AppFreshnessPolicy.shouldRunSettledFullCheck(
                    hasOtherProfiles = hasOtherProfiles,
                    nowElapsedRealtimeMs = now,
                    lastFullCheckElapsedRealtimeMs = lastFullCheckElapsedRealtimeMs,
                )
            ) {
                return@launch
            }
            lastFullCheckElapsedRealtimeMs = now
            requestAppsRefresh(0L)
        }
    }

    private fun readObservation(previousSequence: Int?): RefreshObservation {
        val locale = runCatching { repo.readLocaleTag() }.getOrElse { "" }
        val profiles = repo.readProfileStates()
        val probe = repo.readPackageChangeProbe(previousSequence)
        val sequence = when {
            !probe.trackingAvailable -> null
            probe.changed -> probe.sequenceNumber ?: previousSequence ?: 0
            else -> previousSequence ?: probe.sequenceNumber ?: 0
        }
        return RefreshObservation(
            localeTag = locale,
            profileStates = profiles,
            packageSequence = sequence,
            packageTrackingAvailable = probe.trackingAvailable,
        )
    }

    private fun reloadFavoritesIfNeeded() {
        if (!favoritesLoaded || (!favoritesStoreUnavailable && !favoritesWriteBlocked)) return
        if (favoritesReloadJob?.isActive == true) {
            return
        }
        favoritesReloadJob = viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                FavoritesLoadRetry.load { favoritesRepo.loadOutcome() }
            }
            if (outcome is FavoritesLoadOutcome.Loaded && outcome.storageReadable) {
                favoritesStoreUnavailable = false
                favoritesWriteBlocked = false
                if (favorites != outcome.data.favorites) favorites = outcome.data.favorites
                if (initialized != outcome.data.initialized) initialized = outcome.data.initialized
                refreshAfterFavoritesChanged()
                seedDefaultsIfNeeded()
            }
        }
    }

    private suspend fun seedDefaultsIfNeeded() {
        val readable = !favoritesWriteBlocked && !favoritesStoreUnavailable
        if (!FavoritesDefaultsPolicy.shouldCreateDefaults(initialized, readable, appsLoaded)) return
        val appsSnapshot = apps
        val favoritesSnapshot = favorites
        val mainSerial = mainUserSerial
        val defaults = withContext(Dispatchers.IO) {
            runCatching {
                val hints = runCatching { repo.resolveDefaultHints() }.getOrDefault(emptyMap())
                DefaultFavorites.pick(
                    apps = appsSnapshot,
                    mainUserSerial = mainSerial,
                    ownPackage = app.packageName,
                    preferredPackages = hints,
                )
            }.getOrNull()
        } ?: return
        val stillReadable = !favoritesWriteBlocked && !favoritesStoreUnavailable
        if (!FavoritesDefaultsPolicy.shouldCreateDefaults(initialized, stillReadable, appsLoaded)) return
        if (apps !== appsSnapshot || favorites != favoritesSnapshot) return
        if (favorites != defaults) favorites = defaults
        if (!initialized) initialized = true
        refreshAfterFavoritesChanged()
        persistFavorites(defaults, true)
    }

    private fun refreshMotionScale() {
        viewModelScope.launch {
            val scale = withContext(Dispatchers.IO) {
                runCatching {
                    Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
                }.getOrDefault(1f)
            }
            val reduced = Motion.effectiveDuration(scale) == 0
            if (reduceMotion != reduced) reduceMotion = reduced
        }
    }

    fun refreshApps() {
        requestAppsRefresh()
    }

    private fun requestAppsRefresh(debounceMs: Long = AppRefreshPolicy.RETRY_DEBOUNCE_MS) {
        refreshQueue.request()
        if (refreshLoopJob?.isActive == true) {
            return
        }
        refreshLoopJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            while (true) {
                if (!favoritesLoaded) return@launch
                val ticket = refreshQueue.begin() ?: return@launch
                var failedAttempts = 0
                var succeeded = false
                while (!succeeded) {
                    val ok = try {
                        loadAndApply()
                    } catch (t: Throwable) {
                        if (t is CancellationException) {
                            refreshQueue.release(ticket)
                            throw t
                        }
                        false
                    }
                    if (ok) {
                        succeeded = true
                    } else {
                        failedAttempts++
                        if (!AppLoadRetryPolicy.shouldRetryAfterFailure(
                                failedAttempts = failedAttempts,
                                activityResumed = activityResumed,
                            )
                        ) {
                            var slowRetries = 0
                            while (AppLoadRetryPolicy.shouldSlowRetryWhileUnloaded(
                                    activityResumed = activityResumed,
                                    appsLoaded = appsLoaded,
                                    slowRetries = slowRetries,
                                )
                            ) {
                                delay(AppLoadRetryPolicy.slowRetryDelayMs(slowRetries))
                                if (!activityResumed) break
                                slowRetries++
                                val slowOk = try {
                                    loadAndApply()
                                } catch (t: Throwable) {
                                    if (t is CancellationException) {
                                        refreshQueue.release(ticket)
                                        throw t
                                    }
                                    false
                                }
                                if (slowOk) {
                                    succeeded = true
                                    break
                                }
                            }
                            if (!succeeded) {
                                val waiting = refreshQueue.hasRequestsAfter(ticket)
                                refreshQueue.release(ticket)
                                if (waiting && activityResumed) continue
                                return@launch
                            }
                        } else {
                            delay(AppLoadRetryPolicy.retryDelayMs(failedAttempts))
                            if (!activityResumed) {
                                refreshQueue.release(ticket)
                                return@launch
                            }
                        }
                    }
                }
                val more = refreshQueue.complete(ticket)
                if (!more) break
            }
        }
    }

    private suspend fun loadAndApply(): Boolean {
        val favoritesSnapshot = favorites
        val initializedSnapshot = initialized
        val selectedSnapshot = selectedLetter
        val canAutoWriteSnapshot = !favoritesWriteBlocked && !favoritesStoreUnavailable
        val needHints = !initializedSnapshot && !favoritesWriteBlocked
        val querySnapshot = query
        val outcome = withContext(Dispatchers.IO) {
            try {
                val observation = readObservation(null)
                val loaded = repo.loadApps()
                val sorted = AppAlphabet.sortPrepared(loaded.apps)
                val suspendedByFavoriteCheck = HashSet<AppKey>()
                for (fav in favoritesSnapshot) {
                    if (repo.isFavoriteSuspended(fav, loaded.profiles)) {
                        suspendedByFavoriteCheck.add(fav.key)
                    }
                }
                val hints = if (needHints) repo.resolveDefaultHints() else emptyMap()
                val state = AppLoadReducer.reduce(
                    AppLoadInput(
                        sortedApps = sorted,
                        mainUserSerial = loaded.mainUserSerial,
                        suspendedByFavoriteCheck = suspendedByFavoriteCheck,
                        favorites = favoritesSnapshot,
                        initialized = initializedSnapshot,
                        canAutoWrite = canAutoWriteSnapshot,
                        ownPackage = app.packageName,
                        preferredPackages = hints,
                        selectedLetter = selectedSnapshot,
                        query = querySnapshot,
                    )
                )
                LoadedOutcome(state, observation, querySnapshot)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                null
            }
        } ?: return false
        applyLoaded(
            outcome = outcome,
            favoritesSnapshot = favoritesSnapshot,
            initializedSnapshot = initializedSnapshot,
            canAutoWriteSnapshot = canAutoWriteSnapshot,
        )
        return true
    }

    private fun applyLoaded(
        outcome: LoadedOutcome,
        favoritesSnapshot: List<Favorite>,
        initializedSnapshot: Boolean,
        canAutoWriteSnapshot: Boolean,
    ) {
        val state = outcome.state
        if (apps != state.apps) apps = state.apps
        appsByKey = state.appsByKey
        if (mainUserSerial != state.mainUserSerial) mainUserSerial = state.mainUserSerial
        if (!appsLoaded) appsLoaded = true
        if (alphabetLetters != state.alphabetLetters) alphabetLetters = state.alphabetLetters
        val resolvedSelected = AppLoadReducer.resolveSelectedLetter(selectedLetter, alphabetLetters)
        if (selectedLetter != resolvedSelected) selectedLetter = resolvedSelected
        if (suspendedAppKeys != state.suspendedKeys) suspendedAppKeys = state.suspendedKeys
        lastObservation = outcome.observation
        fullGrouping = state.fullGrouping
        lastFullCheckElapsedRealtimeMs = SystemClock.elapsedRealtime()

        val currentCanAutoWrite = !favoritesWriteBlocked && !favoritesStoreUnavailable
        val favoritesStable = favorites == favoritesSnapshot &&
            initialized == initializedSnapshot &&
            currentCanAutoWrite == canAutoWriteSnapshot
        if (favoritesStable) {
            if (favorites != state.favorites) favorites = state.favorites
            if (visibleFavorites != state.visibleFavorites) visibleFavorites = state.visibleFavorites
            if (initialized != state.initialized) initialized = state.initialized
            if (state.favoritesChanged) {
                persistFavorites(state.favorites, state.initialized)
            }
        } else {
            val currentFavorites = favorites
            val merged = FavoriteMerge.mergeByKey(currentFavorites, state.favorites)
            if (merged != currentFavorites) {
                favorites = merged
                if (!favoritesWriteBlocked && !favoritesStoreUnavailable) {
                    persistFavorites(merged, initialized)
                }
            }
            refreshVisibleFromApps()
        }
        recomputeGroupingSync(
            computedQuery = outcome.query,
            computedGrouping = state.grouping,
        )
        if (picker != null) recomputePickerSync()
    }

    private fun recomputeGroupingSync(
        computedQuery: String? = null,
        computedGrouping: AppListGrouping? = null,
    ) {
        val grouping = if (!appsLoaded) {
            AppListGrouping.EMPTY
        } else {
            AllAppsGrouping.resolve(
                apps = apps,
                query = query,
                fullGrouping = fullGrouping,
                computedQuery = computedQuery,
                computedGrouping = computedGrouping,
            )
        }
        if (groupedApps != grouping) groupedApps = grouping
    }

    private fun persistFavorites(list: List<Favorite>, initializedFlag: Boolean) {
        if (favoritesWriteBlocked || favoritesStoreUnavailable) return
        val data = FavoritesData(initializedFlag, list)
        saveQueue.addLast(data)
        if (saveJob?.isActive != true) {
            saveJob = viewModelScope.launch {
                while (saveQueue.isNotEmpty()) {
                    val next = saveQueue.removeFirst()
                    val saved = withContext(Dispatchers.IO) {
                        runCatching { favoritesRepo.save(next) }.getOrDefault(false)
                    }
                    if (!saved) {
                        showStorageUnavailableWarning()
                    }
                }
            }
        }
    }

    private fun updateFavorites(transform: (List<Favorite>) -> List<Favorite>): Boolean {
        if (!favoritesLoaded) {
            pendingMutations.addLast(transform)
            return false
        }
        val newList = transform(favorites)
        if (newList == favorites) return false
        favorites = newList
        if (!initialized) initialized = true
        refreshAfterFavoritesChanged()
        if (favoritesWriteBlocked || favoritesStoreUnavailable) {
            showStorageUnavailableWarning()
            return false
        }
        persistFavorites(newList, initialized)
        return true
    }

    private fun refreshAfterFavoritesChanged() {
        refreshVisibleFromApps()
        if (picker != null) recomputePickerSync()
    }

    private fun showStorageUnavailableWarning() {
        if (message != FavoritesFeedback.STORAGE_UNAVAILABLE) {
            showMessage(FavoritesFeedback.STORAGE_UNAVAILABLE)
        }
    }

    private fun refreshVisibleFromApps() {
        val visible = if (!appsLoaded) {
            favorites.take(FavoriteListOps.MAX_VISIBLE)
        } else {
            FavoritesReconciler.reconcile(
                favorites = favorites,
                apps = emptyList(),
                appsByKey = appsByKey,
                suspendedKeys = suspendedAppKeys,
            ).visible
        }
        if (visibleFavorites != visible) visibleFavorites = visible
    }

    fun isFavorite(key: AppKey): Boolean = favorites.any { it.key == key }

    fun isSystemStateKnown(entry: AppEntry): Boolean = appsByKey.containsKey(entry.key)

    fun canOfferUninstall(entry: AppEntry): Boolean = entry.canOfferUninstall(isSystemStateKnown(entry))

    fun updateStyle(newStyle: StyleSetting) {
        styleChosen = true
        if (style != newStyle) style = newStyle
        persistSetting(KEY_STYLE, newStyle.stored)
    }

    fun updateClockStyle(newStyle: ClockStyle) {
        clockChosen = true
        if (clockStyle != newStyle) clockStyle = newStyle
        persistSetting(KEY_CLOCK, newStyle.stored)
    }

    fun updateCalendarStyle(newStyle: CalendarStyle) {
        calendarChosen = true
        if (calendarStyle != newStyle) calendarStyle = newStyle
        persistSetting(KEY_CALENDAR, newStyle.stored)
    }

    fun updateLetteringStyle(newStyle: LetteringStyle) {
        letteringChosen = true
        if (letteringStyle != newStyle) letteringStyle = newStyle
        persistSetting(KEY_LETTERING, newStyle.stored)
    }

    /** Switching home mode never touches the saved favorites list. */
    fun updateHomeMode(newMode: HomeMode) {
        homeModeChosen = true
        if (homeMode != newMode) homeMode = newMode
        persistSetting(KEY_HOME_MODE, newMode.stored)
    }

    fun addCustomQuote(text: String, attribution: String?): Boolean =
        when (val outcome = MarginaliaQuotes.addQuote(customQuotes, text, attribution)) {
            is MarginaliaQuotes.AddOutcome.Added -> {
                customQuotesChosen = true
                customQuotes = outcome.quotes
                persistSetting(KEY_CUSTOM_QUOTES, MarginaliaQuoteCodec.encode(outcome.quotes))
                true
            }

            is MarginaliaQuotes.AddOutcome.Rejected -> {
                showMessage(outcome.error.message)
                false
            }
        }

    fun removeCustomQuote(index: Int) {
        if (index !in customQuotes.indices) return
        customQuotesChosen = true
        val newList = MarginaliaQuotes.removeAt(customQuotes, index)
        customQuotes = newList
        persistSetting(KEY_CUSTOM_QUOTES, MarginaliaQuoteCodec.encode(newList))
    }

    /** The quote the home screen shows for [date] (daily pick plus Next-quote offset). */
    fun marginaliaQuoteFor(date: java.time.LocalDate): MarginaliaQuote =
        MarginaliaSelection.forDate(date, customQuotes, offset = quoteOffset)

    /** Size of the pool the home quote is drawn from right now. */
    val activeMarginaliaPoolSize: Int
        get() = MarginaliaSelection.activePoolSize(customQuotes)

    /** False for a single-quote pool, where "Next quote" would go nowhere. */
    val canAdvanceMarginaliaQuote: Boolean
        get() = MarginaliaOffsetPolicy.canAdvance(activeMarginaliaPoolSize)

    /**
     * Advances the displayed quote by one within the active pool (custom quotes
     * when any exist, otherwise the built-ins), wrapping at the pool end. The new
     * offset is normalized into the pool, so it stays bounded after any number of
     * taps, and it is persisted as a String like every other setting.
     */
    fun nextMarginaliaQuote() {
        val poolSize = activeMarginaliaPoolSize
        if (!MarginaliaOffsetPolicy.canAdvance(poolSize)) return
        quoteOffsetChosen = true
        val nextOffset = MarginaliaOffsetPolicy.next(quoteOffset, poolSize)
        if (quoteOffset != nextOffset) quoteOffset = nextOffset
        persistSetting(KEY_MARGINALIA_OFFSET, nextOffset.toString())
    }

    private fun persistSetting(key: String, value: Any) {
        settingsBuffer.put(key, value)
        startSettingsWriterIfNeeded()
    }

    private fun startSettingsWriterIfNeeded() {
        if (!settingsBuffer.hasPending()) return
        if (settingsWriteJob?.isActive == true) {
            return
        }
        settingsWriteJob = viewModelScope.launch {
            drainSettingsWrites()
        }
    }

    private fun retryPendingSettingsOnResume() {
        val active = settingsWriteJob
        if (active?.isActive == true) {
            viewModelScope.launch {
                active.join()
                startSettingsWriterIfNeeded()
            }
        } else {
            startSettingsWriterIfNeeded()
        }
    }

    private suspend fun writeSettingsBatch(
        batch: Map<String, Any>,
        allowRetries: Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        val attempt = {
            val editor = preferences().edit()
            var valid = true
            for ((writeKey, stored) in batch) {
                when (stored) {
                    is String -> editor.putString(writeKey, stored)
                    is Boolean -> editor.putBoolean(writeKey, stored)
                    else -> valid = false
                }
            }
            valid && editor.commit()
        }
        if (allowRetries) {
            PreferenceWriteRetry.write(attempt = attempt)
        } else {
            runCatching(attempt).getOrDefault(false)
        }
    }

    private fun mergeNewerFirst(
        newer: Map<String, Any>,
        older: Map<String, Any>,
    ): Map<String, Any> {
        val merged = LinkedHashMap<String, Any>(newer)
        for ((key, value) in older) {
            if (!merged.containsKey(key)) merged[key] = value
        }
        return merged
    }

    private suspend fun drainSettingsWrites() {
        while (settingsBuffer.hasPending()) {
            val batch = settingsBuffer.takeBatch()
            if (batch.isEmpty()) continue
            val saved = try {
                writeSettingsBatch(batch, allowRetries = true)
            } catch (t: Throwable) {
                if (t is CancellationException) {
                    settingsBuffer.restoreAfterFailure(batch)
                    throw t
                }
                false
            }
            if (saved) continue
            var toAttempt = settingsBuffer.takeBatch()
            if (toAttempt.isEmpty()) {
                settingsBuffer.restoreAfterFailure(batch)
                return
            }
            var failedRemaining: Map<String, Any> = batch
            while (true) {
                val attemptSaved = try {
                    writeSettingsBatch(toAttempt, allowRetries = false)
                } catch (t: Throwable) {
                    if (t is CancellationException) {
                        settingsBuffer.restoreAfterFailure(
                            mergeNewerFirst(toAttempt, failedRemaining),
                        )
                        throw t
                    }
                    false
                }
                failedRemaining = if (attemptSaved) {
                    failedRemaining.filterKeys { key -> key !in toAttempt.keys }
                } else {
                    mergeNewerFirst(toAttempt, failedRemaining)
                }
                val next = settingsBuffer.takeBatch()
                if (next.isEmpty()) break
                toAttempt = next
            }
            if (failedRemaining.isNotEmpty()) {
                settingsBuffer.restoreAfterFailure(failedRemaining)
            }
            return
        }
    }

    fun goHome() {
        lastHeaderTapNavigationUptimeMs = null
        if (screen != LauncherScreen.HOME) screen = LauncherScreen.HOME
        if (query.isNotEmpty()) query = ""
        recomputeGroupingSync()
        if (alphabetVisible) {
            alphabetVisible = false
            scrubCancelSignal++
        }
        if (menuTarget != null) menuTarget = null
        if (showOptions) showOptions = false
        settingsChapter = SettingsNavigationPolicy.chapterOnClose()
        if (picker != null || pickerQuery.isNotEmpty()) closePicker()
        if (scrollRequest != null) scrollRequest = null
    }

    fun openAllApps() {
        lastHeaderTapNavigationUptimeMs = null
        if (query.isNotEmpty()) query = ""
        if (screen != LauncherScreen.ALL_APPS) screen = LauncherScreen.ALL_APPS
        if (alphabetVisible) alphabetVisible = false
        recomputeGroupingSync()
        scrollRequest = ScrollRequest(letter = null, top = true, nonce = ++scrollNonce)
    }

    fun openAllAppsFromHeaderTap(tapUptimeMs: Long = SystemClock.uptimeMillis()) {
        if (!HeaderTapGuard.allowTapNavigation(tapUptimeMs, lastHeaderTapNavigationUptimeMs)) return
        if (screen != LauncherScreen.HOME) return
        openAllApps()
        if (screen == LauncherScreen.ALL_APPS) {
            lastHeaderTapNavigationUptimeMs = tapUptimeMs
        }
    }

    fun returnHomeFromHeaderTap(tapUptimeMs: Long = SystemClock.uptimeMillis()): Boolean {
        if (screen != LauncherScreen.ALL_APPS) return false
        if (!HeaderTapGuard.allowTapNavigation(tapUptimeMs, lastHeaderTapNavigationUptimeMs)) return false
        goHome()
        if (screen == LauncherScreen.HOME) {
            lastHeaderTapNavigationUptimeMs = tapUptimeMs
            return true
        }
        return false
    }

    fun updateQuery(value: String) {
        if (query == value) return
        query = value
        recomputeGroupingSync()
    }

    fun beginAlphabet(letter: Char) {
        if (screen != LauncherScreen.ALL_APPS) {
            lastHeaderTapNavigationUptimeMs = null
            screen = LauncherScreen.ALL_APPS
            if (query.isNotEmpty()) query = ""
            recomputeGroupingSync()
        }
        if (!alphabetVisible) alphabetVisible = true
        if (selectedLetter != letter) selectedLetter = letter
        scrollRequest = ScrollRequest(letter = letter, top = false, nonce = ++scrollNonce)
    }

    fun selectLetter(letter: Char): Boolean {
        if (screen != LauncherScreen.ALL_APPS || !alphabetVisible) return false
        if (selectedLetter == letter) return false
        selectedLetter = letter
        scrollRequest = ScrollRequest(letter = letter, top = false, nonce = ++scrollNonce)
        return true
    }

    fun endAlphabet() {
        if (alphabetVisible) alphabetVisible = false
        if (screen != LauncherScreen.ALL_APPS && scrollRequest != null) scrollRequest = null
    }

    fun consumeScrollRequest(nonce: Long) {
        if (scrollRequest?.nonce == nonce) scrollRequest = null
    }

    fun openMenu(target: ContextTarget) {
        menuTarget = target
    }

    fun closeMenu() {
        menuTarget = null
    }

    fun openOptions() {
        settingsChapter = SettingsNavigationPolicy.INITIAL_CHAPTER
        showOptions = true
    }

    fun closeOptions() {
        if (showOptions) showOptions = false
        closePicker()
        settingsChapter = SettingsNavigationPolicy.chapterOnClose()
    }

    fun selectSettingsChapter(chapter: SettingsChapter) {
        if (!showOptions) return
        if (settingsChapter != chapter) settingsChapter = chapter
    }

    /**
     * Closes the active Settings chapter back to the Book Index cover (`null`).
     * The system Back chain calls this only when no picker is open (picker has
     * priority), and [SettingsNavigationPolicy] keeps the chapter if a picker
     * somehow is open, so dismissing it returns to the same chapter.
     */
    fun closeSettingsChapter() {
        if (picker != null) {
            closePicker()
            return
        }
        settingsChapter = SettingsNavigationPolicy.chapterAfterBack(
            chapter = settingsChapter,
            pickerOpen = false,
        )
    }

    fun openPicker(request: PickerRequest) {
        if (picker != request) picker = request
        if (pickerQuery.isNotEmpty()) pickerQuery = ""
        recomputePickerSync()
    }

    fun closePicker() {
        if (picker != null) picker = null
        if (pickerQuery.isNotEmpty()) pickerQuery = ""
    }

    fun updatePickerQuery(value: String) {
        if (pickerQuery == value) return
        pickerQuery = value
        recomputePickerSync()
    }

    private fun recomputePickerSync() {
        val request = picker ?: return
        val excludeFavorites = request is PickerRequest.Add
        val filtered = AppSearch.pickerCandidates(
            apps = apps,
            favorites = favorites,
            excludeFavorites = excludeFavorites,
            query = pickerQuery,
        )
        if (pickerApps != filtered) pickerApps = filtered
        val hasCandidates = if (!appsLoaded) {
            true
        } else {
            AppSearch.pickerHasCandidates(
                apps = apps,
                favorites = favorites,
                excludeFavorites = excludeFavorites,
            )
        }
        if (pickerHasCandidates != hasCandidates) pickerHasCandidates = hasCandidates
    }

    fun chooseForPicker(entry: AppEntry) {
        val request = picker ?: return
        if (!favoritesLoaded) {
            closePicker()
            return
        }
        val visibleKeys = visibleFavorites.map { it.key }.toSet()
        when (request) {
            PickerRequest.Add -> {
                if (isFavorite(entry.key)) {
                    showMessage("Already a favorite")
                    closePicker()
                    return
                }
                if (!FavoriteListOps.canAdd(favorites, visibleKeys)) {
                    showMessage("Favorites are full")
                    closePicker()
                    return
                }
                val newList = FavoriteListOps.add(favorites, entry, visibleKeys)
                updateFavorites { newList }
                closePicker()
            }

            is PickerRequest.Replace -> {
                val index = FavoriteListOps.resolveReplaceIndex(favorites, request.key)
                if (index == null) {
                    closePicker()
                    return
                }
                val current = favorites[index]
                val slotVisible = visibleFavorites.any { it.key == current.key }
                if (!slotVisible &&
                    visibleFavorites.size >= FavoriteListOps.MAX_VISIBLE &&
                    !isFavorite(entry.key)
                ) {
                    showMessage("Favorites are full")
                    closePicker()
                    return
                }
                val newList = FavoriteListOps.replace(favorites, index, entry)
                updateFavorites { newList }
                closePicker()
            }
        }
    }

    fun toggleFavoriteFor(entry: AppEntry) {
        menuTarget = null
        if (!favoritesLoaded) {
            updateFavorites { list ->
                if (FavoriteListOps.contains(list, entry.key)) {
                    FavoriteListOps.remove(list, entry.key)
                } else {
                    FavoriteListOps.add(list, entry, list.map { it.key }.toSet())
                }
            }
            return
        }
        val visibleKeys = visibleFavorites.map { it.key }.toSet()
        val result = FavoriteListOps.toggle(favorites, entry, visibleKeys)
        if (result.full) {
            showMessage("Favorites are full")
            return
        }
        val accepted = updateFavorites { result.favorites }
        FavoritesFeedback.toggleSuccess(
            added = result.added,
            acceptedForSaving = accepted,
        )?.let(::showMessage)
    }

    fun removeFavorite(key: AppKey) {
        updateFavorites { list -> FavoriteListOps.remove(list, key) }
    }

    fun moveFavorite(index: Int, delta: Int) {
        updateFavorites { list -> FavoriteListOps.move(list, index, index + delta) }
    }

    fun launch(entry: AppEntry) {
        menuTarget = null
        try {
            repo.startMainActivity(entry)
        } catch (_: Throwable) {
            showMessage("Couldn't open ${entry.displayLabel}")
            refreshApps()
        }
    }

    fun openAppInfo(entry: AppEntry) {
        menuTarget = null
        try {
            repo.startAppDetailsActivity(entry)
        } catch (_: Throwable) {
            showMessage("Couldn't open app info")
        }
    }

    fun uninstall(entry: AppEntry) {
        menuTarget = null
        if (!canOfferUninstall(entry)) return
        val user = repo.userHandleForSerial(entry.userSerial)
        if (user == null) {
            showMessage("Couldn't uninstall ${entry.displayLabel}")
            return
        }
        val intent = Intent(
            Intent.ACTION_DELETE,
            Uri.parse("package:${entry.packageName}"),
        )
            .putExtra(Intent.EXTRA_USER, user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (_: Throwable) {
            showMessage("Couldn't start the uninstaller")
        }
    }

    fun createHomeRoleRequestIntent(): Intent? = repo.createHomeRoleRequestIntent()

    fun onRoleRequestFinished(resultCode: Int) {
        pendingRoleRequestResult.store(resultCode)
        queryDefaultLauncherState()
    }

    private fun applyChooseHomeSettingsHint(value: Boolean, forcePersist: Boolean = false) {
        val changed = showChooseHomeSettings != value
        if (changed) showChooseHomeSettings = value
        if (changed || forcePersist) persistSetting(KEY_CHOOSE_HOME_SETTINGS, value)
    }

    fun onRoleUnavailable() {
        openDefaultLauncherFallback()
    }

    fun openHomeSettings() {
        openDefaultLauncherFallback()
    }

    fun openDefaultLauncherFallback() {
        for (target in DefaultLauncherPolicy.fallbackTargets()) {
            when (target) {
                DefaultLauncherFallbackTarget.HOME_SETTINGS -> {
                    if (tryStartSettings(Intent(Settings.ACTION_HOME_SETTINGS))) return
                }

                DefaultLauncherFallbackTarget.APP_DETAILS -> {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse(DefaultLauncherPolicy.appDetailsData(app.packageName)),
                    )
                    if (tryStartSettings(intent)) return
                }

                DefaultLauncherFallbackTarget.MESSAGE -> showMessage(DefaultLauncherPolicy.MESSAGE)
            }
        }
    }

    private fun tryStartSettings(intent: Intent): Boolean {
        val activity = runCatching {
            app.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
        }.getOrNull() ?: return false
        val appInfo = activity.applicationInfo ?: return false
        val isSystemApp = (appInfo.flags and
            (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
        val target = SettingsIntentPolicy.explicitTarget(
            packageName = activity.packageName,
            className = activity.name,
            isSystemApp = isSystemApp,
        ) ?: return false
        return try {
            val explicit = Intent(intent).setComponent(ComponentName(target.packageName, target.className))
            app.startActivity(explicit.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun showMessage(text: String) {
        message = text
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(2600)
            if (message == text) message = null
        }
    }

    override fun onCleared() {
        if (callbackRegistered) {
            repo.unregisterCallback(launcherCallback)
            callbackRegistered = false
        }
        packageReceiver?.let { runCatching { app.unregisterReceiver(it) } }
        profileReceiver?.let { runCatching { app.unregisterReceiver(it) } }
        motionObserver?.let { observer ->
            runCatching { app.contentResolver.unregisterContentObserver(observer) }
        }
        super.onCleared()
    }

    private companion object {
        const val PREFS_NAME = "paper"
        const val KEY_STYLE = "style"
        const val KEY_CLOCK = "clock"
        const val KEY_CALENDAR = "calendar"
        const val KEY_LETTERING = "lettering"
        const val KEY_HOME_MODE = "home_mode"
        const val KEY_CUSTOM_QUOTES = "custom_quotes"
        const val KEY_MARGINALIA_OFFSET = "marginalia_quote_offset"
        const val KEY_CHOOSE_HOME_SETTINGS = "choose_home_settings"
        const val EXTRA_USER_HANDLE = "android.intent.extra.user_handle"
    }
}
