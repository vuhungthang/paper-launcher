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
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite

data class LoadedApps(
    val apps: List<AppEntry>,
    val profiles: Set<Long>,
    val mainUserSerial: Long,
)

enum class PackagePresence {
    INSTALLED,
    NOT_INSTALLED,
    UNKNOWN,
}

class LauncherAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps: LauncherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = appContext.getSystemService(UserManager::class.java)
    private val roleManager: RoleManager? = appContext.getSystemService(RoleManager::class.java)
    private val ownPackage: String = appContext.packageName
    private val mainUser: UserHandle = Process.myUserHandle()

    fun mainUserSerial(): Long =
        runCatching { userManager.getSerialNumberForUser(mainUser) }.getOrDefault(0L)

    fun userHandleForSerial(serial: Long): UserHandle? = userForSerial(serial)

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
                val label = runCatching { info.label?.toString()?.trim() }
                    .getOrNull()
                    .orEmpty()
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

    fun installedPresence(favorite: Favorite, loadedProfiles: Set<Long>): PackagePresence {
        val user = userForSerial(favorite.userSerial) ?: return PackagePresence.NOT_INSTALLED
        if (favorite.userSerial !in loadedProfiles) return PackagePresence.UNKNOWN
        if (!profileAvailable(user)) return PackagePresence.UNKNOWN
        return try {
            launcherApps.getApplicationInfo(favorite.packageName, 0, user)
            PackagePresence.INSTALLED
        } catch (_: PackageManager.NameNotFoundException) {
            PackagePresence.NOT_INSTALLED
        } catch (_: Throwable) {
            PackagePresence.UNKNOWN
        }
    }

    /**
     * Best-effort suspension check for a favorite in any profile: ApplicationInfo flags via
     * LauncherApps, the current-user PackageManager check for the main user, and the
     * suspended-package launcher extras (non-null when the suspender provided extras).
     */
    fun isFavoriteSuspended(favorite: Favorite, loadedProfiles: Set<Long>): Boolean {
        val user = userForSerial(favorite.userSerial) ?: return false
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
     * Packages that currently have any installer session (update/install in progress) in
     * this user or a managed profile, as (packageName, userSerial) pairs. Used to avoid
     * mistaking an update window for an uninstall.
     */
    fun activeInstallSessionKeys(): Set<Pair<String, Long>> {
        val result = HashSet<Pair<String, Long>>()
        runCatching {
            val sessions = launcherApps.allPackageInstallerSessions ?: return@runCatching
            for (session in sessions) {
                val pkg = runCatching { session.appPackageName }.getOrNull() ?: continue
                if (pkg.isBlank()) continue
                val user = runCatching { session.user }.getOrNull() ?: continue
                val serial = runCatching { userManager.getSerialNumberForUser(user) }.getOrNull() ?: continue
                result.add(pkg to serial)
            }
        }
        return result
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

    private fun profileAvailable(user: UserHandle): Boolean {
        val running = runCatching { userManager.isUserRunning(user) }.getOrElse { return false }
        if (!running) return false
        val unlocked = runCatching { userManager.isUserUnlocked(user) }.getOrElse { return false }
        if (!unlocked) return false
        if (user != mainUser) {
            val quiet = runCatching { userManager.isQuietModeEnabled(user) }.getOrElse { return false }
            if (quiet) return false
        }
        return true
    }

    private fun userForSerial(serial: Long): UserHandle? =
        runCatching { userManager.getUserForSerialNumber(serial) }.getOrNull()

    fun registerCallback(callback: LauncherApps.Callback) {
        launcherApps.registerCallback(callback)
    }

    fun unregisterCallback(callback: LauncherApps.Callback) {
        runCatching { launcherApps.unregisterCallback(callback) }
    }

    fun startMainActivity(entry: AppEntry) {
        val user = userForSerial(entry.userSerial)
            ?: throw IllegalStateException("Profile unavailable")
        val component = ComponentName(entry.packageName, entry.activityName)
        launcherApps.startMainActivity(component, user, null, null)
    }

    fun startAppDetailsActivity(entry: AppEntry) {
        val user = userForSerial(entry.userSerial)
            ?: throw IllegalStateException("Profile unavailable")
        val component = ComponentName(entry.packageName, entry.activityName)
        launcherApps.startAppDetailsActivity(component, user, null, null)
    }
}
