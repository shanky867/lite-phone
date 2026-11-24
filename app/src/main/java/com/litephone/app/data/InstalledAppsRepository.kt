package com.litephone.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.content.ComponentName
import android.os.Build
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads launchable user applications, resolves human-readable app labels, and caches icons.
 */
class InstalledAppsRepository(context: Context) {

    private val appContext: Context = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager

    private val refreshMutex = Mutex()
    private val labelCache = ConcurrentHashMap<String, String>()
    private val iconCache = ConcurrentHashMap<String, Drawable>()

    private val _apps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val apps: StateFlow<List<InstalledAppInfo>> = _apps.asStateFlow()

    private val _allLauncherApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val allLauncherApps: StateFlow<List<InstalledAppInfo>> = _allLauncherApps.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /**
     * Queries launcher activities on [Dispatchers.IO], updating [allLauncherApps] (all launchable
     * apps except Lite Phone) and [apps] (also excluding guarded settings/installer packages).
     */
    suspend fun refreshApps() {
        refreshMutex.withLock {
            _isLoading.value = true
            try {
                val partitioned = withContext(Dispatchers.IO) {
                    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                    }
                    val resolveInfos = queryLauncherActivitiesCompat(launcherIntent)
                    val uniqueByComponent = LinkedHashMap<String, InstalledAppInfo>()

                    for (resolveInfo in resolveInfos) {
                        val packageName = resolveInfo.activityInfo?.packageName ?: continue
                        val activityName = resolveInfo.activityInfo?.name
                        // Hide the main Lite Phone launcher entry itself, but keep its bundled tool activities.
                        if (
                            packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE &&
                            (activityName == null || activityName == "com.litephone.app.MainActivity")
                        ) {
                            continue
                        }
                        val componentKey = if (activityName != null) {
                            "$packageName/$activityName"
                        } else {
                            packageName
                        }
                        if (uniqueByComponent.containsKey(componentKey)) {
                            continue
                        }
                        val rawLabel: CharSequence? = resolveInfo.loadLabel(packageManager)
                        val resolvedLabel = rawLabel
                            ?.toString()
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?: resolveApplicationLabel(packageName)

                        val isSystemApp = (
                            (resolveInfo.activityInfo?.applicationInfo?.flags ?: 0) and
                                ApplicationInfo.FLAG_SYSTEM
                            ) != 0
                        labelCache[packageName] = resolvedLabel
                        uniqueByComponent[componentKey] = InstalledAppInfo(
                            packageName = packageName,
                            label = resolvedLabel,
                            isSystemApp = isSystemApp,
                            activityName = activityName,
                        )
                    }

                    iconCache.keys.retainAll(uniqueByComponent.keys.map { it.substringBefore('/') })
                    partitionLauncherApps(uniqueByComponent.values)
                }
                _allLauncherApps.value = partitioned.allLauncherApps
                _apps.value = partitioned.allowlistApps
            } finally {
                _isLoading.value = false
            }
        }
    }

    /** Loads and caches the application icon for [packageName]/[activityName] on [Dispatchers.IO]. */
    suspend fun loadAppIcon(packageName: String, activityName: String? = null): Drawable? {
        val cacheKey = activityName ?: packageName
        iconCache[cacheKey]?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache[cacheKey]?.let { return@withContext it }
            val loaded = try {
                if (activityName != null) {
                    packageManager.getActivityIcon(ComponentName(packageName, activityName))
                } else {
                    packageManager.getApplicationIcon(packageName)
                }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            } catch (_: Exception) {
                null
            }
            if (loaded != null) {
                iconCache.putIfAbsent(cacheKey, loaded)
            }
            loaded
        }
    }

    /** Returns the cached or PackageManager label for [packageName], falling back to [packageName]. */
    fun getAppLabel(packageName: String): String {
        labelCache[packageName]?.let { return it }
        val resolved = resolveApplicationLabel(packageName)
        if (resolved != packageName) {
            labelCache.putIfAbsent(packageName, resolved)
        }
        return resolved
    }

    /** Returns a launch intent for [packageName]/[activityName] configured to start in a new task, or null. */
    fun getLaunchIntent(packageName: String, activityName: String? = null): Intent? {
        return try {
            val baseIntent = if (activityName != null) {
                Intent().apply {
                    setComponent(ComponentName(packageName, activityName))
                    action = Intent.ACTION_MAIN
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
            } else {
                packageManager.getLaunchIntentForPackage(packageName)
            }
            baseIntent?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveApplicationLabel(packageName: String): String {
        return try {
            val appInfo = getApplicationInfoCompat(packageName)
            packageManager.getApplicationLabel(appInfo)
                .toString()
                .trim()
                .ifEmpty { packageName }
        } catch (_: Exception) {
            packageName
        }
    }

    private fun queryLauncherActivitiesCompat(intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
    }

    private fun getApplicationInfoCompat(packageName: String): ApplicationInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
    }

    internal data class PartitionedLauncherApps(
        val allLauncherApps: List<InstalledAppInfo>,
        val allowlistApps: List<InstalledAppInfo>,
    )

    internal companion object {
        fun partitionLauncherApps(
            entries: Collection<InstalledAppInfo>,
        ): PartitionedLauncherApps {
            val uniqueByComponent = LinkedHashMap<String, InstalledAppInfo>()
            for (entry in entries) {
                if (
                    entry.packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE &&
                    (entry.activityName == null || entry.activityName == "com.litephone.app.MainActivity")
                ) {
                    continue
                }
                val componentKey = if (entry.activityName != null) {
                    "${entry.packageName}/${entry.activityName}"
                } else {
                    entry.packageName
                }
                if (uniqueByComponent.containsKey(componentKey)) {
                    continue
                }
                uniqueByComponent[componentKey] = entry
            }
            val sortedAll = uniqueByComponent.values.sortedWith(
                compareBy<InstalledAppInfo, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
                    .thenBy { it.packageName },
            )
            val allowlistOnly = sortedAll.filterNot { info ->
                BlockingPolicyEngine.isGuardedPackage(info.packageName)
            }
            return PartitionedLauncherApps(
                allLauncherApps = sortedAll,
                allowlistApps = allowlistOnly,
            )
        }
    }
}
