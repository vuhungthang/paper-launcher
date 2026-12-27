package app.paper.launcher.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.LauncherApps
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
import app.paper.launcher.core.AppListGrouping
import app.paper.launcher.core.AppLoadInput
import app.paper.launcher.core.AppLoadReducer
import app.paper.launcher.core.AppLoadState
import app.paper.launcher.core.AppRefreshPolicy
import app.paper.launcher.core.AppSearch
import app.paper.launcher.core.CalendarStyle
import app.paper.launcher.core.ClockStyle
import app.paper.launcher.core.DefaultFavorites
import app.paper.launcher.core.DefaultLauncherFallbackTarget
import app.paper.launcher.core.DefaultLauncherPolicy
import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.core.FavoritesDefaultsPolicy
import app.paper.launcher.core.FavoritesFeedback
import app.paper.launcher.core.FavoritesLoadOutcome
import app.paper.launcher.core.FavoritesLoadRetry
import app.paper.launcher.core.FavoritesReconciler
import app.paper.launcher.core.FavoritesRepository
import app.paper.launcher.core.HeaderTapGuard
import app.paper.launcher.core.Motion
import app.paper.launcher.core.RefreshObservation
import app.paper.launcher.core.RefreshQueue
import app.paper.launcher.core.StyleSetting
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import app.paper.launcher.platform.FileFavoriteStorage
import app.paper.launcher.platform.LauncherAppsRepository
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
    val mainUserSerial: Long,
    val animatorScale: Float,
    val roleHeld: Boolean,
)

private data class LoadedOutcome(
    val state: AppLoadState,
    val observation: RefreshObservation,
)

private data class PickerComputation(
    val apps: List<AppEntry>,
    val hasCandidates: Boolean,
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
    var picker by mutableStateOf<PickerRequest?>(null)
        private set
    var pickerQuery by mutableStateOf("")
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var reduceMotion by mutableStateOf(false)
        private set
    var isDefaultHome by mutableStateOf(false)
        private set
    var groupedApps by mutableStateOf(AppListGrouping.EMPTY)
        private set
    var pickerApps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var pickerAppsReady by mutableStateOf(false)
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
    private var roleResultJob: Job? = null
    private var visibleJob: Job? = null
    private var visibleGeneration = 0L
    private var groupingJob: Job? = null
    private var groupingGeneration = 0L
    private var fullGrouping: AppListGrouping = AppListGrouping.EMPTY
    private var fullGroupingApps: List<AppEntry>? = null
    private var pickerJob: Job? = null
    private var pickerGeneration = 0L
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
        visibleFavorites = favorites.take(FavoriteListOps.MAX_VISIBLE)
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
            val serial = repo.mainUserSerial()
            val scale = runCatching {
                Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }.getOrDefault(1f)
            val roleHeld = repo.isDefaultHome()
            StartupInfo(storedStyle, storedClock, storedCalendar, serial, scale, roleHeld)
        }
        if (style != startup.style) style = startup.style
        if (clockStyle != startup.clock) clockStyle = startup.clock
        if (calendarStyle != startup.calendar) calendarStyle = startup.calendar
        if (mainUserSerial != startup.mainUserSerial) mainUserSerial = startup.mainUserSerial
        val motionReduced = Motion.effectiveDuration(startup.animatorScale) == 0
        if (reduceMotion != motionReduced) reduceMotion = motionReduced
        if (isDefaultHome != startup.roleHeld) isDefaultHome = startup.roleHeld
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
        if (alphabetVisible) alphabetVisible = false
        refreshRoleState()
        refreshAppsOnResume()
        refreshMotionScale()
        reloadFavoritesIfNeeded()
    }

    fun onActivityPaused() {
        if (activityResumed) activityResumed = false
    }

    private fun refreshRoleState() {
        roleRefreshJob?.cancel()
        roleRefreshJob = viewModelScope.launch {
            val held = withContext(Dispatchers.IO) { repo.isDefaultHome() }
            if (isDefaultHome != held) isDefaultHome = held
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
            }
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
        if (favoritesReloadJob?.isActive == true) return
        favoritesReloadJob = viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                FavoritesLoadRetry.load { favoritesRepo.loadOutcome() }
            }
            if (outcome is FavoritesLoadOutcome.Loaded && outcome.storageReadable) {
                favoritesStoreUnavailable = false
                favoritesWriteBlocked = false
                if (favorites != outcome.data.favorites) favorites = outcome.data.favorites
                if (initialized != outcome.data.initialized) initialized = outcome.data.initialized
                recomputeVisible()
                seedDefaultsIfNeeded()
            }
        }
    }

    private suspend fun seedDefaultsIfNeeded() {
        val readable = !favoritesWriteBlocked && !favoritesStoreUnavailable
        if (!FavoritesDefaultsPolicy.shouldCreateDefaults(initialized, readable, appsLoaded)) return
        val appsSnapshot = apps
        val mapSnapshot = appsByKey
        val suspendedSnapshot = suspendedAppKeys
        val favoritesSnapshot = favorites
        val mainSerial = mainUserSerial
        val computed = withContext(Dispatchers.IO) {
            runCatching {
                val hints = runCatching { repo.resolveDefaultHints() }.getOrDefault(emptyMap())
                val defaults = DefaultFavorites.pick(
                    apps = appsSnapshot,
                    mainUserSerial = mainSerial,
                    ownPackage = app.packageName,
                    preferredPackages = hints,
                )
                val visible = FavoritesReconciler.reconcile(
                    favorites = defaults,
                    apps = emptyList(),
                    appsByKey = mapSnapshot,
                    suspendedKeys = suspendedSnapshot,
                ).visible
                defaults to visible
            }.getOrNull()
        } ?: return
        val stillReadable = !favoritesWriteBlocked && !favoritesStoreUnavailable
        if (!FavoritesDefaultsPolicy.shouldCreateDefaults(initialized, stillReadable, appsLoaded)) return
        if (apps !== appsSnapshot || favorites != favoritesSnapshot) return
        val defaults = computed.first
        val visible = computed.second
        if (favorites != defaults) favorites = defaults
        if (!initialized) initialized = true
        visibleJob?.cancel()
        visibleGeneration++
        if (visibleFavorites != visible) visibleFavorites = visible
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
        if (refreshLoopJob?.isActive == true) return
        refreshLoopJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            while (true) {
                if (!favoritesLoaded) return@launch
                val ticket = refreshQueue.begin() ?: return@launch
                val more = try {
                    loadAndApply()
                    refreshQueue.complete(ticket)
                } catch (t: Throwable) {
                    refreshQueue.complete(ticket)
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    true
                }
                if (!more && !refreshQueue.hasPending()) break
            }
        }
    }

    private suspend fun loadAndApply() {
        val favoritesSnapshot = favorites
        val initializedSnapshot = initialized
        val selectedSnapshot = selectedLetter
        val canAutoWriteSnapshot = !favoritesWriteBlocked && !favoritesStoreUnavailable
        val needHints = !initializedSnapshot && !favoritesWriteBlocked
        val querySnapshot = query
        val previousSequence = lastObservation?.packageSequence
        val outcome = withContext(Dispatchers.IO) {
            runCatching {
                val observation = readObservation(previousSequence)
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
                LoadedOutcome(state, observation)
            }.getOrNull()
        } ?: return
        applyLoaded(
            outcome = outcome,
            favoritesSnapshot = favoritesSnapshot,
            initializedSnapshot = initializedSnapshot,
            canAutoWriteSnapshot = canAutoWriteSnapshot,
            querySnapshot = querySnapshot,
        )
    }

    private fun applyLoaded(
        outcome: LoadedOutcome,
        favoritesSnapshot: List<Favorite>,
        initializedSnapshot: Boolean,
        canAutoWriteSnapshot: Boolean,
        querySnapshot: String,
    ) {
        val state = outcome.state
        if (apps != state.apps) apps = state.apps
        appsByKey = state.appsByKey
        if (mainUserSerial != state.mainUserSerial) mainUserSerial = state.mainUserSerial
        if (!appsLoaded) appsLoaded = true
        if (alphabetLetters != state.alphabetLetters) alphabetLetters = state.alphabetLetters
        if (selectedLetter != state.selectedLetter) selectedLetter = state.selectedLetter
        if (suspendedAppKeys != state.suspendedKeys) suspendedAppKeys = state.suspendedKeys
        lastObservation = outcome.observation
        fullGrouping = state.fullGrouping
        fullGroupingApps = apps

        val currentCanAutoWrite = !favoritesWriteBlocked && !favoritesStoreUnavailable
        val favoritesStable = favorites == favoritesSnapshot &&
            initialized == initializedSnapshot &&
            currentCanAutoWrite == canAutoWriteSnapshot
        if (favoritesStable) {
            visibleJob?.cancel()
            visibleGeneration++
            if (favorites != state.favorites) favorites = state.favorites
            if (visibleFavorites != state.visibleFavorites) visibleFavorites = state.visibleFavorites
            if (initialized != state.initialized) initialized = state.initialized
            if (state.favoritesChanged) {
                persistFavorites(state.favorites, state.initialized)
            }
        } else {
            recomputeVisible()
        }
        applyGrouping(state, querySnapshot)
        if (picker != null) recomputePicker()
    }

    private fun applyGrouping(state: AppLoadState, querySnapshot: String) {
        if (query == querySnapshot) {
            groupingJob?.cancel()
            if (groupedApps != state.grouping) groupedApps = state.grouping
        } else {
            recomputeGrouping()
        }
    }

    private fun recomputeGrouping() {
        val appsSnapshot = apps
        val querySnapshot = query
        val generation = ++groupingGeneration
        groupingJob?.cancel()
        if (!appsLoaded) return
        if (querySnapshot.isBlank() && fullGroupingApps === appsSnapshot) {
            if (groupedApps != fullGrouping) groupedApps = fullGrouping
            return
        }
        groupingJob = viewModelScope.launch {
            val grouping = withContext(Dispatchers.Default) {
                AllAppsGrouping.build(appsSnapshot, querySnapshot)
            }
            if (generation == groupingGeneration &&
                query == querySnapshot &&
                apps === appsSnapshot &&
                groupedApps != grouping
            ) {
                groupedApps = grouping
            }
        }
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
        recomputeVisible()
        if (picker != null) recomputePicker()
        if (favoritesWriteBlocked || favoritesStoreUnavailable) {
            showStorageUnavailableWarning()
            return false
        }
        persistFavorites(newList, initialized)
        return true
    }

    private fun showStorageUnavailableWarning() {
        if (message != FavoritesFeedback.STORAGE_UNAVAILABLE) {
            showMessage(FavoritesFeedback.STORAGE_UNAVAILABLE)
        }
    }

    private fun recomputeVisible() {
        val generation = ++visibleGeneration
        visibleJob?.cancel()
        val favSnapshot = favorites
        if (!appsLoaded) {
            val result = favSnapshot.take(FavoriteListOps.MAX_VISIBLE)
            if (visibleFavorites != result) visibleFavorites = result
            return
        }
        val mapSnapshot = appsByKey
        val suspendedSnapshot = suspendedAppKeys
        visibleJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                FavoritesReconciler.reconcile(
                    favorites = favSnapshot,
                    apps = emptyList(),
                    appsByKey = mapSnapshot,
                    suspendedKeys = suspendedSnapshot,
                ).visible
            }
            if (generation == visibleGeneration && visibleFavorites != result) {
                visibleFavorites = result
            }
        }
    }

    fun isFavorite(key: AppKey): Boolean = favorites.any { it.key == key }

    fun isSystemStateKnown(entry: AppEntry): Boolean = appsByKey.containsKey(entry.key)

    fun canOfferUninstall(entry: AppEntry): Boolean = entry.canOfferUninstall(isSystemStateKnown(entry))

    fun updateStyle(newStyle: StyleSetting) {
        if (style == newStyle) return
        style = newStyle
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { preferences().edit().putString(KEY_STYLE, newStyle.stored).commit() }
        }
    }

    fun updateClockStyle(newStyle: ClockStyle) {
        if (clockStyle == newStyle) return
        clockStyle = newStyle
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { preferences().edit().putString(KEY_CLOCK, newStyle.stored).commit() }
        }
    }

    fun updateCalendarStyle(newStyle: CalendarStyle) {
        if (calendarStyle == newStyle) return
        calendarStyle = newStyle
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { preferences().edit().putString(KEY_CALENDAR, newStyle.stored).commit() }
        }
    }

    fun goHome() {
        lastHeaderTapNavigationUptimeMs = null
        if (screen != LauncherScreen.HOME) screen = LauncherScreen.HOME
        if (query.isNotEmpty()) {
            query = ""
            recomputeGrouping()
        }
        if (alphabetVisible) alphabetVisible = false
        if (menuTarget != null) menuTarget = null
        if (showOptions) showOptions = false
        if (picker != null || pickerQuery.isNotEmpty() || pickerJob?.isActive == true) closePicker()
        if (scrollRequest != null) scrollRequest = null
    }

    fun openAllApps() {
        lastHeaderTapNavigationUptimeMs = null
        val hadQuery = query.isNotEmpty()
        if (hadQuery) query = ""
        if (screen != LauncherScreen.ALL_APPS) screen = LauncherScreen.ALL_APPS
        if (alphabetVisible) alphabetVisible = false
        scrollRequest = ScrollRequest(letter = null, top = true, nonce = ++scrollNonce)
        if (hadQuery) recomputeGrouping()
    }

    fun openAllAppsFromHeaderTap() {
        val now = SystemClock.uptimeMillis()
        if (!HeaderTapGuard.allowTapNavigation(now, lastHeaderTapNavigationUptimeMs)) return
        if (screen != LauncherScreen.HOME) return
        openAllApps()
        if (screen == LauncherScreen.ALL_APPS) {
            lastHeaderTapNavigationUptimeMs = SystemClock.uptimeMillis()
        }
    }

    fun returnHomeFromHeaderTap(): Boolean {
        if (screen != LauncherScreen.ALL_APPS) return false
        val now = SystemClock.uptimeMillis()
        if (!HeaderTapGuard.allowTapNavigation(now, lastHeaderTapNavigationUptimeMs)) return false
        goHome()
        if (screen == LauncherScreen.HOME) {
            lastHeaderTapNavigationUptimeMs = SystemClock.uptimeMillis()
            return true
        }
        return false
    }

    fun updateQuery(value: String) {
        if (query == value) return
        query = value
        recomputeGrouping()
    }

    fun beginAlphabet(letter: Char) {
        if (screen != LauncherScreen.ALL_APPS) {
            screen = LauncherScreen.ALL_APPS
            if (query.isNotEmpty()) {
                query = ""
                recomputeGrouping()
            }
        }
        if (!alphabetVisible) alphabetVisible = true
        if (selectedLetter != letter) selectedLetter = letter
        scrollRequest = ScrollRequest(letter = letter, top = false, nonce = ++scrollNonce)
    }

    fun selectLetter(letter: Char) {
        if (selectedLetter == letter) return
        selectedLetter = letter
        scrollRequest = ScrollRequest(letter = letter, top = false, nonce = ++scrollNonce)
    }

    fun endAlphabet() {
        alphabetVisible = false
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
        showOptions = true
    }

    fun closeOptions() {
        if (showOptions) showOptions = false
        closePicker()
    }

    fun openPicker(request: PickerRequest) {
        if (picker != request) picker = request
        if (pickerQuery.isNotEmpty()) pickerQuery = ""
        if (pickerAppsReady) pickerAppsReady = false
        recomputePicker()
    }

    fun closePicker() {
        if (picker != null) picker = null
        if (pickerQuery.isNotEmpty()) pickerQuery = ""
        cancelPickerWork()
    }

    fun updatePickerQuery(value: String) {
        if (pickerQuery == value) return
        pickerQuery = value
        recomputePicker()
    }

    private fun cancelPickerWork() {
        pickerGeneration++
        pickerJob?.cancel()
        if (pickerAppsReady) pickerAppsReady = false
    }

    private fun recomputePicker() {
        val request = picker
        val generation = ++pickerGeneration
        pickerJob?.cancel()
        if (request == null) return
        val appsSnapshot = apps
        val favoritesSnapshot = favorites
        val querySnapshot = pickerQuery
        pickerJob = viewModelScope.launch {
            val computation = withContext(Dispatchers.Default) {
                val candidates = if (request is PickerRequest.Add) {
                    val favoriteKeys = favoritesSnapshot.map { it.key }.toHashSet()
                    appsSnapshot.filter { it.key !in favoriteKeys }
                } else {
                    appsSnapshot
                }
                PickerComputation(
                    apps = AppSearch.filter(candidates, querySnapshot),
                    hasCandidates = candidates.isNotEmpty(),
                )
            }
            if (generation == pickerGeneration &&
                picker == request &&
                pickerQuery == querySnapshot
            ) {
                if (pickerApps != computation.apps) pickerApps = computation.apps
                if (pickerHasCandidates != computation.hasCandidates) {
                    pickerHasCandidates = computation.hasCandidates
                }
                if (!pickerAppsReady) pickerAppsReady = true
            }
        }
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

    fun onRoleRequestFinished(resultCode: Int, elapsedMs: Long) {
        roleResultJob?.cancel()
        roleResultJob = viewModelScope.launch {
            val held = withContext(Dispatchers.IO) { repo.isDefaultHome() }
            if (isDefaultHome != held) isDefaultHome = held
            val outcome = DefaultLauncherPolicy.classifyRequestResult(
                resultCode = resultCode,
                elapsedMs = elapsedMs,
                roleHeld = held,
            )
            if (DefaultLauncherPolicy.needsSettingsFallback(outcome)) {
                openDefaultLauncherFallback()
            }
        }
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

    private fun tryStartSettings(intent: Intent): Boolean = try {
        app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Throwable) {
        false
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
        const val EXTRA_USER_HANDLE = "android.intent.extra.user_handle"
    }
}
