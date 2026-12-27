package app.paper.launcher.platform

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Telephony
import app.paper.launcher.core.DefaultFavorites
import app.paper.launcher.core.DefaultLauncherState
import app.paper.launcher.core.LabelSanitizer
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite

data class LoadedApps(
    val apps: List<AppEntry>,
    val profiles: Set<Long>,
    val mainUserSerial: Long,
)

data class PackageChangeProbe(
    val trackingAvailable: Boolean,
    val changed: Boolean,
    val sequenceNumber: Int?,
)

data class HomeRoleState(
    val available: Boolean,
    val held: Boolean,
)

class LauncherAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps: LauncherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = appContext.getSystemService(UserManager::class.java)
    private val roleManager: RoleManager? = appContext.getSystemService(RoleManager::class.java)
    private val ownPackage: String = appContext.packageName
    private val mainUser: UserHandle = Process.myUserHandle()

    fun mainUserSerial(): Long =
        runCatching { userManager.getSerialNumberForUser(mainUser) }.getOrDefault(0L)

    fun homeRoleState(): HomeRoleState {
        val manager = roleManager ?: return HomeRoleState(available = false, held = false)
        val available = runCatching { manager.isRoleAvailable(RoleManager.ROLE_HOME) }.getOrDefault(false)
        val held = runCatching { manager.isRoleHeld(RoleManager.ROLE_HOME) }.getOrDefault(false)
        return HomeRoleState(available = available, held = held)
    }

    fun isDefaultHome(): Boolean = homeRoleState().held

    fun queryDefaultLauncherState(): DefaultLauncherState {
        val manager = roleManager ?: return DefaultLauncherState.UNKNOWN
        return runCatching {
            val available = manager.isRoleAvailable(RoleManager.ROLE_HOME)
            val held = manager.isRoleHeld(RoleManager.ROLE_HOME)
            when {
                !available -> DefaultLauncherState.NOT_DEFAULT
                held -> DefaultLauncherState.DEFAULT
                else -> DefaultLauncherState.NOT_DEFAULT
            }
        }.getOrDefault(DefaultLauncherState.UNKNOWN)
    }

    fun createHomeRoleRequestIntent(): Intent? {
        val manager = roleManager ?: return null
        val state = homeRoleState()
        if (!state.available) return null
        return runCatching { manager.createRequestRoleIntent(RoleManager.ROLE_HOME) }.getOrNull()
    }

    fun readLocaleTag(): String = runCatching {
        appContext.resources.configuration.locales[0].toLanguageTag()
    }.getOrElse { java.util.Locale.getDefault().toLanguageTag() }

    fun readProfileStates(): List<String>? = runCatching {
        launcherApps.profiles.map { handle ->
            val serial = userManager.getSerialNumberForUser(handle)
            val quiet = runCatching { userManager.isQuietModeEnabled(handle) }.getOrDefault(false)
            "s:$serial:q:$quiet"
        }.sorted()
    }.getOrNull()

    fun readPackageChangeProbe(previousSequence: Int?): PackageChangeProbe {
        return try {
            val base = previousSequence ?: 0
            val changed = appContext.packageManager.getChangedPackages(base)
            if (previousSequence == null) {
                PackageChangeProbe(
                    trackingAvailable = true,
                    changed = false,
                    sequenceNumber = changed?.sequenceNumber ?: 0,
                )
            } else {
                val sequence = changed?.sequenceNumber
                val didChange = changed != null &&
                    (sequence != previousSequence || !changed.packageNames.isNullOrEmpty())
                PackageChangeProbe(
                    trackingAvailable = true,
                    changed = didChange,
                    sequenceNumber = if (didChange) sequence ?: previousSequence else previousSequence,
                )
            }
        } catch (_: Throwable) {
            PackageChangeProbe(
                trackingAvailable = false,
                changed = true,
                sequenceNumber = previousSequence,
            )
        }
    }

    fun userHandleForSerial(serial: Long): UserHandle? {
        if (serial < 0) return null
        return runCatching { userManager.getUserForSerialNumber(serial) }.getOrNull()
    }

    /**
     * Converts the int user id carried by package broadcasts (EXTRA_USER_HANDLE) to the
     * persistent user serial used as part of favorite identity.
     */
    fun serialForUserId(userId: Int): Long? {
        if (userId < 0) return null
        return runCatching {
            val handle = UserHandle.getUserHandleForUid(userId * 100_000)
            userManager.getSerialNumberForUser(handle)
        }.getOrNull()
    }

    fun loadApps(): LoadedApps {
        val mainSerial = mainUserSerial()
        val profiles: List<UserHandle> =
            runCatching { launcherApps.profiles }.getOrElse { listOf(mainUser) }
        val loadedProfiles = HashSet<Long>()
        val apps = LinkedHashMap<AppKey, AppEntry>()

        for (profile in profiles) {
            val serial = runCatching { userManager.getSerialNumberForUser(profile) }.getOrNull() ?: continue
            val activities: List<LauncherActivityInfo> =
                try {
                    launcherApps.getActivityList(null, profile)
                } catch (t: Throwable) {
                    if (profile == mainUser) throw t
                    continue
                }
            loadedProfiles.add(serial)
            for (info in activities) {
                val component = info.componentName ?: continue
                val pkg = component.packageName ?: continue
                if (pkg == ownPackage) continue
                val activity = component.className ?: continue
                val appInfo = runCatching { info.applicationInfo }.getOrNull()
                val label = runCatching { info.label?.toString() }
                    .getOrNull()
                    .orEmpty()
                    .let { LabelSanitizer.sanitize(it) }
                val isSystem = appInfo != null &&
                    (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                val isSuspended = appInfo != null &&
                    (appInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
                val entry = AppEntry(
                    packageName = pkg,
                    activityName = activity,
                    label = label,
                    userSerial = serial,
                    isSystemApp = isSystem,
                    isWorkProfile = profile != mainUser,
                    isSuspended = isSuspended,
                )
                apps.putIfAbsent(entry.key, entry)
            }
        }
        return LoadedApps(
            apps = apps.values.toList(),
            profiles = loadedProfiles,
            mainUserSerial = mainSerial,
        )
    }

    /**
     * Best-effort suspension check for a favorite in any profile: ApplicationInfo flags
     * via LauncherApps, the current-user PackageManager check for the main user, and the
     * suspended-package launcher extras (non-null when the suspender provided extras).
     */
    fun isFavoriteSuspended(favorite: Favorite, loadedProfiles: Set<Long>): Boolean {
        val user = userHandleForSerial(favorite.userSerial) ?: return false
        if (favorite.userSerial !in loadedProfiles) return false
        val info = runCatching {
            launcherApps.getApplicationInfo(favorite.packageName, 0, user)
        }.getOrNull()
        if (info != null && (info.flags and ApplicationInfo.FLAG_SUSPENDED) != 0) return true
        if (user == mainUser) {
            val suspended = runCatching {
                appContext.packageManager.isPackageSuspended(favorite.packageName)
            }.getOrDefault(false)
            if (suspended) return true
        }
        val extras = runCatching {
            launcherApps.getSuspendedPackageLauncherExtras(favorite.packageName, user)
        }.getOrNull()
        return extras != null
    }

    /**
     * Slot hints resolved against the device's current role/intent/category defaults for
     * the main user (e.g. default dialer/SMS, CATEGORY_APP_MAPS/MUSIC/MESSAGING, camera
     * and note intents). The static package/label hints in DefaultFavorites remain as a
     * fallback when the device does not expose a category or an OEM uses other packages.
     */
    fun resolveDefaultHints(): Map<String, List<String>> {
        val hints = LinkedHashMap<String, MutableList<String>>()
        fun add(slot: String, pkg: String?) {
            if (pkg.isNullOrBlank()) return
            val list = hints.getOrPut(slot) { ArrayList() }
            if (list.none { it.equals(pkg, ignoreCase = true) }) list.add(pkg)
        }

        fun addResolved(slot: String, intent: Intent) {
            val launcherResolved = runCatching {
                launcherApps.resolveActivity(intent, mainUser)?.componentName?.packageName
            }.getOrNull()
            add(slot, launcherResolved)
            val pmResolved = runCatching {
                appContext.packageManager
                    .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                    ?.activityInfo
                    ?.packageName
            }.getOrNull()
            add(slot, pmResolved)
        }

        // Phone: default dialer role via its dial intent (and call intent when the role exists).
        val dialerRoleAvailable = roleManager?.let {
            runCatching { it.isRoleAvailable(RoleManager.ROLE_DIALER) }.getOrDefault(false)
        } == true
        addResolved(DefaultFavorites.SLOT_PHONE, Intent(Intent.ACTION_DIAL))
        if (dialerRoleAvailable) {
            addResolved(DefaultFavorites.SLOT_PHONE, Intent(Intent.ACTION_CALL))
        }

        // Messages: default SMS role/package, then messaging category and smsto intent.
        add(
            DefaultFavorites.SLOT_MESSAGES,
            runCatching { Telephony.Sms.getDefaultSmsPackage(appContext) }.getOrNull(),
        )
        addResolved(
            DefaultFavorites.SLOT_MESSAGES,
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
        )
        addResolved(
            DefaultFavorites.SLOT_MESSAGES,
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
        )

        // Camera: still-image camera intent, then image capture.
        addResolved(DefaultFavorites.SLOT_CAMERA, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        addResolved(DefaultFavorites.SLOT_CAMERA, Intent(MediaStore.ACTION_IMAGE_CAPTURE))

        // Maps: maps category, then a geo: view.
        addResolved(
            DefaultFavorites.SLOT_MAPS,
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS),
        )
        addResolved(DefaultFavorites.SLOT_MAPS, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")))

        // Music: music category, then media play-from-search.
        addResolved(
            DefaultFavorites.SLOT_MUSIC,
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC),
        )
        addResolved(DefaultFavorites.SLOT_MUSIC, Intent("android.media.action.MEDIA_PLAY_FROM_SEARCH"))

        // Notes: create-note intent (API 34+ on devices that support it), then static hints.
        addResolved(DefaultFavorites.SLOT_NOTES, Intent("android.intent.action.CREATE_NOTE"))

        return hints
    }

    fun registerCallback(callback: LauncherApps.Callback) {
        launcherApps.registerCallback(callback)
    }

    fun unregisterCallback(callback: LauncherApps.Callback) {
        runCatching { launcherApps.unregisterCallback(callback) }
    }

    fun startMainActivity(entry: AppEntry) {
        val user = userHandleForSerial(entry.userSerial)
            ?: throw IllegalStateException("Profile unavailable")
        val component = ComponentName(entry.packageName, entry.activityName)
        launcherApps.startMainActivity(component, user, null, null)
    }

    fun startAppDetailsActivity(entry: AppEntry) {
        val user = userHandleForSerial(entry.userSerial)
            ?: throw IllegalStateException("Profile unavailable")
        val component = ComponentName(entry.packageName, entry.activityName)
        launcherApps.startAppDetailsActivity(component, user, null, null)
    }
}
