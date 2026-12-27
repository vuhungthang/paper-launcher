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
import android.os.UserHandle
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.DefaultFavorites
import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.core.FavoritesReconciler
import app.paper.launcher.core.FavoritesRepository
import app.paper.launcher.core.Motion
import app.paper.launcher.core.StyleSetting
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import app.paper.launcher.platform.FileFavoriteStorage
import app.paper.launcher.platform.LauncherAppsRepository
import app.paper.launcher.platform.LoadedApps
import app.paper.launcher.platform.PackagePresence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    data class Replace(val index: Int) : PickerRequest
}

private data class LoadedStartup(
    val style: StyleSetting,
    val favorites: FavoritesData,
    val mainUserSerial: Long,
    val animatorScale: Float,
)

private data class LoadComputation(
    val result: LoadedApps,
    val installedKeys: Set<AppKey>,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val app: Application = application
    private val repo = LauncherAppsRepository(application)
    private val favoritesRepo = FavoritesRepository(FileFavoriteStorage(application))
    private fun preferences(): SharedPreferences = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var style by mutableStateOf(StyleSetting.DEFAULT)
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

    private val writeMutex = Mutex()
    private val updatingPackages = HashSet<String>()
    private val missingSince = HashMap<AppKey, Long>()
    private val seenInstalled = HashSet<AppKey>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var reloadJob: Job? = null
    private var messageJob: Job? = null
    private var scrollNonce = 0L
    private var callbackRegistered = false
    private var packageReceiver: BroadcastReceiver? = null
    private var profileReceiver: BroadcastReceiver? = null
    private var motionObserver: ContentObserver? = null

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle?) {
            updatingPackages.remove(packageName)
            refreshApps()
        }

        override fun onPackageRemoved(packageName: String, user: UserHandle?) {
            refreshApps()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle?) {
            refreshApps()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
            packageNames?.forEach { updatingPackages.remove(it) }
            refreshApps()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
            refreshApps()
        }
    }

    init {
        viewModelScope.launch {
            val startup = withContext(Dispatchers.IO) {
                val storedStyle = StyleSetting.fromStored(
                    runCatching { preferences().getString(KEY_STYLE, null) }.getOrNull()
                )
                val favData = favoritesRepo.load()
                val serial = repo.mainUserSerial()
                val scale = runCatching {
                    Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
                }.getOrDefault(1f)
                LoadedStartup(storedStyle, favData, serial, scale)
            }
            style = startup.style
            initialized = startup.favorites.initialized
            mainUserSerial = startup.mainUserSerial
            favorites = startup.favorites.favorites
            visibleFavorites = favorites
            reduceMotion = Motion.effectiveDuration(startup.animatorScale) == 0
            refreshApps()
        }
        registerObservers()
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
                        if (received.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                            updatingPackages.add(pkg)
                        }
                    }

                    Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REPLACED -> {
                        updatingPackages.remove(pkg)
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

    fun onActivityResumed() {
        dateRefreshTick++
        refreshApps()
        refreshMotionScale()
    }

    private fun refreshMotionScale() {
        viewModelScope.launch {
            val scale = withContext(Dispatchers.IO) {
                runCatching {
                    Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
                }.getOrDefault(1f)
            }
            reduceMotion = Motion.effectiveDuration(scale) == 0
        }
    }

    fun refreshApps() {
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            delay(60)
            loadAndApply()
        }
    }

    private suspend fun loadAndApply() {
        val favSnapshot = favorites
        val updatingSnapshot = updatingPackages.toSet()
        val computed = withContext(Dispatchers.IO) {
            runCatching {
                val res = repo.loadApps()
                val byKey = res.apps.associateBy { it.key }
                val installed = HashSet<AppKey>()
                for (fav in favSnapshot) {
                    if (fav.key in byKey) continue
                    when (repo.installedPresence(fav, res.profiles)) {
                        PackagePresence.INSTALLED, PackagePresence.UNKNOWN -> installed.add(fav.key)
                        PackagePresence.NOT_INSTALLED -> Unit
                    }
                }
                LoadComputation(res, installed)
            }.getOrNull()
        } ?: return
        applyLoaded(computed, favSnapshot, updatingSnapshot)
    }

    private fun applyLoaded(
        computed: LoadComputation,
        favSnapshot: List<Favorite>,
        updatingSnapshot: Set<String>,
    ) {
        val loadedApps = computed.result.apps
        apps = loadedApps
        mainUserSerial = computed.result.mainUserSerial
        val firstLoad = !appsLoaded
        appsLoaded = true
        alphabetLetters = AppAlphabet.stripLetters(loadedApps)
        if (selectedLetter !in alphabetLetters) {
            selectedLetter = alphabetLetters.firstOrNull() ?: 'A'
        }
        val appsByKey = loadedApps.associateBy { it.key }
        seenInstalled.addAll(appsByKey.keys)

        val before = favorites
        var stored = before
        var defaultsCreated = false
        if (!initialized && firstLoad) {
            stored = DefaultFavorites.pick(loadedApps, mainUserSerial, app.packageName)
            initialized = true
            defaultsCreated = true
        }

        val installedKeys = HashSet(computed.installedKeys)
        if (stored.map { it.key } != favSnapshot.map { it.key }) {
            for (fav in stored) {
                if (fav.key !in appsByKey && favSnapshot.none { it.key == fav.key }) {
                    installedKeys.add(fav.key)
                }
            }
        }
        val updatingKeys = HashSet<AppKey>()
        for (fav in stored) {
            if (fav.packageName in updatingPackages || fav.packageName in updatingSnapshot) {
                updatingKeys.add(fav.key)
            }
        }

        val reconciled = FavoritesReconciler.reconcile(stored, loadedApps, installedKeys, updatingKeys)
        val visibleKeys = reconciled.visible.map { it.key }.toHashSet()
        val hiddenKeys = reconciled.hidden.map { it.key }.toHashSet()

        val now = System.currentTimeMillis()
        val kept = ArrayList<Favorite>()
        var nextDeadline = Long.MAX_VALUE
        for (fav in stored) {
            when {
                fav.key in visibleKeys -> {
                    missingSince.remove(fav.key)
                    kept.add(fav)
                }

                fav.key in hiddenKeys -> {
                    missingSince.remove(fav.key)
                    kept.add(fav)
                }

                else -> {
                    val wasSeen = fav.key in seenInstalled
                    val grace = if (wasSeen) REMOVAL_GRACE_MS else FIRST_MISSING_GRACE_MS
                    val since = missingSince.getOrPut(fav.key) { now }
                    val deadline = since + grace
                    if (now < deadline) {
                        kept.add(fav)
                        if (deadline < nextDeadline) nextDeadline = deadline
                    } else {
                        missingSince.remove(fav.key)
                    }
                }
            }
        }

        val resolved = kept.map { fav ->
            val app = appsByKey[fav.key]
            if (app != null) {
                fav.copy(label = app.displayLabel, isSystemApp = app.isSystemApp)
            } else {
                fav
            }
        }
        val finalVisible = resolved.filter { it.key in appsByKey }

        favorites = resolved
        visibleFavorites = finalVisible
        if (kept != before || defaultsCreated) {
            persistFavorites(resolved, initialized)
        }
        if (nextDeadline != Long.MAX_VALUE) {
            val waitMs = (nextDeadline - System.currentTimeMillis()).coerceAtLeast(200L)
            viewModelScope.launch {
                delay(waitMs)
                refreshApps()
            }
        }
    }

    private fun persistFavorites(list: List<Favorite>, initializedFlag: Boolean) {
        val data = FavoritesData(initializedFlag, list)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                writeMutex.withLock {
                    runCatching { favoritesRepo.save(data) }
                }
            }
        }
    }

    private fun applyFavorites(newList: List<Favorite>) {
        if (newList == favorites) return
        favorites = newList
        refreshVisibleFromApps()
        persistFavorites(newList, initialized)
    }

    private fun refreshVisibleFromApps() {
        visibleFavorites = if (!appsLoaded) {
            favorites
        } else {
            val byKey = apps.associateBy { it.key }
            favorites.mapNotNull { fav ->
                byKey[fav.key]?.let { app ->
                    fav.copy(label = app.displayLabel, isSystemApp = app.isSystemApp)
                }
            }
        }
    }

    fun isFavorite(key: AppKey): Boolean = favorites.any { it.key == key }

    fun updateStyle(newStyle: StyleSetting) {
        if (style == newStyle) return
        style = newStyle
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { preferences().edit().putString(KEY_STYLE, newStyle.stored).commit() }
        }
    }

    fun goHome() {
        screen = LauncherScreen.HOME
        query = ""
        alphabetVisible = false
        menuTarget = null
        showOptions = false
        picker = null
        pickerQuery = ""
        scrollRequest = null
    }

    fun openAllApps() {
        query = ""
        screen = LauncherScreen.ALL_APPS
        alphabetVisible = false
        scrollRequest = ScrollRequest(letter = null, top = true, nonce = ++scrollNonce)
    }

    fun updateQuery(value: String) {
        query = value
    }

    fun beginAlphabet(letter: Char) {
        if (screen != LauncherScreen.ALL_APPS) {
            screen = LauncherScreen.ALL_APPS
            query = ""
        }
        alphabetVisible = true
        selectedLetter = letter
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
        showOptions = false
        picker = null
        pickerQuery = ""
    }

    fun openPicker(request: PickerRequest) {
        picker = request
        pickerQuery = ""
    }

    fun closePicker() {
        picker = null
        pickerQuery = ""
    }

    fun updatePickerQuery(value: String) {
        pickerQuery = value
    }

    fun chooseForPicker(entry: AppEntry) {
        when (val request = picker) {
            PickerRequest.Add -> {
                if (favorites.size >= FavoriteListOps.MAX) {
                    showMessage("Favorites are full")
                    return
                }
                if (isFavorite(entry.key)) {
                    showMessage("Already a favorite")
                    closePicker()
                    return
                }
                applyFavorites(FavoriteListOps.add(favorites, entry))
                closePicker()
            }

            is PickerRequest.Replace -> {
                applyFavorites(FavoriteListOps.replace(favorites, request.index, entry))
                closePicker()
            }

            null -> Unit
        }
    }

    fun toggleFavoriteFor(entry: AppEntry) {
        val result = FavoriteListOps.toggle(favorites, entry)
        if (result.full) {
            showMessage("Favorites are full")
            menuTarget = null
            return
        }
        applyFavorites(result.favorites)
        showMessage(if (result.added) "Added to favorites" else "Removed from favorites")
        menuTarget = null
    }

    fun removeFavorite(key: AppKey) {
        applyFavorites(FavoriteListOps.remove(favorites, key))
    }

    fun moveFavorite(index: Int, delta: Int) {
        applyFavorites(FavoriteListOps.move(favorites, index, index + delta))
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
        if (entry.isSystemApp || entry.isWorkProfile) return
        val intent = Intent(
            Intent.ACTION_DELETE,
            Uri.parse("package:${entry.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (_: Throwable) {
            showMessage("Couldn't start the uninstaller")
        }
    }

    fun openHomeSettings() {
        try {
            app.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            try {
                app.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) {
                showMessage("Couldn't open settings")
            }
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
        const val REMOVAL_GRACE_MS = 2_500L
        const val FIRST_MISSING_GRACE_MS = 15_000L
    }
}
