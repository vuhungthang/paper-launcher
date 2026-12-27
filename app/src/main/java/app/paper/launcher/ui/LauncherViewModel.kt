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
import app.paper.launcher.core.FavoritesDefaultsPolicy
import app.paper.launcher.core.FavoritesFeedback
import app.paper.launcher.core.FavoritesLoadOutcome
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
    val mainUserSerial: Long,
    val animatorScale: Float,
)

private data class LoadComputation(
    val result: LoadedApps,
    val suspendedKeys: Set<AppKey>,
    val preferredPackages: Map<String, List<String>>,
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

    private var favoritesLoaded = false
    private var favoritesWriteBlocked = false
    private var favoritesStoreUnavailable = false
    private var favoritesReloadJob: Job? = null
    private val pendingMutations = ArrayDeque<(List<Favorite>) -> List<Favorite>>()
    private val saveQueue = ArrayDeque<FavoritesData>()
    private var saveJob: Job? = null
    private var suspendedAppKeys: Set<AppKey> = emptySet()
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
            var result: FavoritesLoadOutcome? = null
            var attempt = 0
            while (attempt < 3 && result == null) {
                val current = runCatching { favoritesRepo.loadOutcome() }.getOrNull()
                if (current == null || current is FavoritesLoadOutcome.Unreadable) {
                    attempt++
                    if (attempt < 3) Thread.sleep(50L)
                } else {
                    result = current
                }
            }
            result ?: FavoritesLoadOutcome.Unreadable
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
        visibleFavorites = if (appsLoaded) {
            FavoritesReconciler.reconcile(favorites, apps, suspendedKeys = suspendedAppKeys).visible
        } else {
            favorites.take(FavoriteListOps.MAX_VISIBLE)
        }
        if (mutated) {
            if (favoritesWriteBlocked || favoritesStoreUnavailable) {
                showStorageUnavailableWarning()
            } else {
                persistFavorites(favorites, initialized)
            }
        }

        val startup = withContext(Dispatchers.IO) {
            val storedStyle = StyleSetting.fromStored(
                runCatching { preferences().getString(KEY_STYLE, null) }.getOrNull()
            )
            val serial = repo.mainUserSerial()
            val scale = runCatching {
                Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }.getOrDefault(1f)
            StartupInfo(storedStyle, serial, scale)
        }
        style = startup.style
        mainUserSerial = startup.mainUserSerial
        reduceMotion = Motion.effectiveDuration(startup.animatorScale) == 0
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
        dateRefreshTick++
        // A configuration change cancels any in-flight scrub gesture; never leave the
        // alphabet stuck visible after rotation.
        if (alphabetVisible) alphabetVisible = false
        refreshApps()
        refreshMotionScale()
        reloadFavoritesIfNeeded()
    }

    private fun reloadFavoritesIfNeeded() {
        if (!favoritesLoaded || (!favoritesStoreUnavailable && !favoritesWriteBlocked)) return
        if (favoritesReloadJob?.isActive == true) return
        favoritesReloadJob = viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { favoritesRepo.loadOutcome() }.getOrNull()
            }
            if (outcome is FavoritesLoadOutcome.Loaded && outcome.storageReadable) {
                favoritesStoreUnavailable = false
                favoritesWriteBlocked = false
                favorites = outcome.data.favorites
                initialized = outcome.data.initialized
                refreshVisibleFromApps()
                seedDefaultsIfNeeded()
            }
        }
    }

    private suspend fun seedDefaultsIfNeeded() {
        val readable = !favoritesWriteBlocked && !favoritesStoreUnavailable
        if (!FavoritesDefaultsPolicy.shouldCreateDefaults(initialized, readable, appsLoaded)) return
        val hints = withContext(Dispatchers.IO) {
            runCatching { repo.resolveDefaultHints() }.getOrDefault(emptyMap())
        }
        val stillReadable = !favoritesWriteBlocked && !favoritesStoreUnavailable
        if (!FavoritesDefaultsPolicy.shouldCreateDefaults(initialized, stillReadable, appsLoaded)) return
        val defaults = DefaultFavorites.pick(
            apps = apps,
            mainUserSerial = mainUserSerial,
            ownPackage = app.packageName,
            preferredPackages = hints,
        )
        favorites = defaults
        initialized = true
        refreshVisibleFromApps()
        persistFavorites(defaults, true)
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
            if (!favoritesLoaded) return@launch
            loadAndApply()
        }
    }

    private suspend fun loadAndApply() {
        val favSnapshot = favorites
        val needHints = !initialized && !favoritesWriteBlocked
        val computed = withContext(Dispatchers.IO) {
            runCatching {
                val loaded = repo.loadApps()
                val res = loaded.copy(apps = AppAlphabet.sortPrepared(loaded.apps))
                val suspended = HashSet<AppKey>()
                for (fav in favSnapshot) {
                    if (repo.isFavoriteSuspended(fav, res.profiles)) suspended.add(fav.key)
                }
                val hints = if (needHints) repo.resolveDefaultHints() else emptyMap()
                LoadComputation(res, suspended, hints)
            }.getOrNull()
        } ?: return
        runCatching { applyLoaded(computed) }
    }

    private fun applyLoaded(computed: LoadComputation) {
        val loadedApps = computed.result.apps
        apps = loadedApps
        mainUserSerial = computed.result.mainUserSerial
        appsLoaded = true
        alphabetLetters = AppAlphabet.stripLetters(loadedApps)
        if (selectedLetter !in alphabetLetters) {
            selectedLetter = alphabetLetters.firstOrNull() ?: 'A'
        }
        val appsByKey = loadedApps.associateBy { it.key }

        val before = favorites
        val canAutoWrite = !favoritesWriteBlocked && !favoritesStoreUnavailable
        var stored = before
        var defaultsCreated = false
        if (FavoritesDefaultsPolicy.shouldCreateDefaults(initialized, canAutoWrite, appsLoaded)) {
            stored = DefaultFavorites.pick(
                apps = loadedApps,
                mainUserSerial = mainUserSerial,
                ownPackage = app.packageName,
                preferredPackages = computed.preferredPackages,
            )
            initialized = true
            defaultsCreated = true
        }

        val suspendedKeys = HashSet(computed.suspendedKeys)
        for ((key, app) in appsByKey) {
            if (app.isSuspended) suspendedKeys.add(key)
        }
        suspendedAppKeys = suspendedKeys

        val reconciled = FavoritesReconciler.reconcile(
            favorites = stored,
            apps = loadedApps,
            suspendedKeys = suspendedKeys,
        )
        val visibleByKey = reconciled.visible.associateBy { it.key }
        val resolved = stored.map { fav -> visibleByKey[fav.key] ?: fav }
        val finalVisible = resolved.filter { it.key in visibleByKey }

        favorites = resolved
        visibleFavorites = finalVisible
        if (canAutoWrite && (resolved != before || defaultsCreated)) {
            persistFavorites(resolved, initialized)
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
        initialized = true
        refreshVisibleFromApps()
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

    private fun refreshVisibleFromApps() {
        visibleFavorites = if (!appsLoaded) {
            favorites.take(FavoriteListOps.MAX_VISIBLE)
        } else {
            FavoritesReconciler.reconcile(
                favorites = favorites,
                apps = apps,
                suspendedKeys = suspendedAppKeys,
            ).visible
        }
    }

    fun isFavorite(key: AppKey): Boolean = favorites.any { it.key == key }

    fun isSystemStateKnown(entry: AppEntry): Boolean = apps.any { it.key == entry.key }

    fun canOfferUninstall(entry: AppEntry): Boolean = entry.canOfferUninstall(isSystemStateKnown(entry))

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
        const val EXTRA_USER_HANDLE = "android.intent.extra.user_handle"
    }
}
