package app.paper.launcher.platform

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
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
    private val ownPackage: String = appContext.packageName
    private val mainUser: UserHandle = Process.myUserHandle()

    fun mainUserSerial(): Long =
        runCatching { userManager.getSerialNumberForUser(mainUser) }.getOrDefault(0L)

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
                    .ifEmpty { pkg }
                val isSystem = appInfo != null &&
                    (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                val entry = AppEntry(
                    packageName = pkg,
                    activityName = activity,
                    label = label,
                    userSerial = serial,
                    isSystemApp = isSystem,
                    isWorkProfile = profile != mainUser,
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
        if (favorite.userSerial !in loadedProfiles) {
            return PackagePresence.UNKNOWN
        }
        return try {
            launcherApps.getApplicationInfo(favorite.packageName, 0, user)
            PackagePresence.INSTALLED
        } catch (_: PackageManager.NameNotFoundException) {
            PackagePresence.NOT_INSTALLED
        } catch (_: Throwable) {
            PackagePresence.UNKNOWN
        }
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
