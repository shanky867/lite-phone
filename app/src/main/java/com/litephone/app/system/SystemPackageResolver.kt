package com.litephone.app.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import com.litephone.app.domain.model.SystemEnvironmentPackages
import com.litephone.app.phone.DialerActivity

/**
 * Dynamically resolves environment system packages (launchers, dialers, IMEs, clock/alarm apps)
 * with a 60-second monotonic cache to keep AccessibilityService event evaluation fast.
 */
class SystemPackageResolver(context: Context) {

    private val appContext: Context = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    private val cacheLock = Any()

    @Volatile
    private var cachedPackages: SystemEnvironmentPackages? = null

    @Volatile
    private var cachedAtElapsedMs: Long = 0L

    fun getEnvironmentPackages(): SystemEnvironmentPackages {
        val nowElapsed = SystemClock.elapsedRealtime()
        val existing = cachedPackages
        if (existing != null && nowElapsed - cachedAtElapsedMs < CACHE_TTL_MS) {
            return existing
        }
        synchronized(cacheLock) {
            val rechecked = cachedPackages
            val currentElapsed = SystemClock.elapsedRealtime()
            if (rechecked != null && currentElapsed - cachedAtElapsedMs < CACHE_TTL_MS) {
                return rechecked
            }
            val resolved = resolveEnvironmentPackages()
            cachedPackages = resolved
            cachedAtElapsedMs = currentElapsed
            return resolved
        }
    }

    fun getDefaultDialerLaunchIntent(): Intent? {
        return Intent(appContext, DialerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun getDefaultDialerLabel(): String {
        val defaultPkg = getDefaultDialerPackageName()
        if (defaultPkg != null) {
            getApplicationLabelOrNull(defaultPkg)?.let { return it }
        }
        val dialIntent = Intent(Intent.ACTION_DIAL)
        val resolved = resolveActivityInfo(dialIntent)
        val resolvedLabel = resolved?.loadLabel(packageManager)?.toString()?.trim()
        if (!resolvedLabel.isNullOrEmpty()) {
            return resolvedLabel
        }
        return DEFAULT_DIALER_LABEL
    }

    fun getDefaultClockLaunchIntent(): Intent? {
        val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (resolveDefaultActivityPackage(alarmIntent) != null) {
            return alarmIntent
        }
        for (pkg in getEnvironmentPackages().clockPackages) {
            packageManager.getLaunchIntentForPackage(pkg)?.let { intent ->
                return intent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            }
        }
        return null
    }

    fun getDefaultCalendarLaunchIntent(): Intent? {
        val selectorIntent = Intent.makeMainSelectorActivity(
            Intent.ACTION_MAIN,
            Intent.CATEGORY_APP_CALENDAR,
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (resolveDefaultActivityPackage(selectorIntent) != null) {
            return selectorIntent
        }
        val calendarUriIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("content://com.android.calendar/time/"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (resolveDefaultActivityPackage(calendarUriIntent) != null) {
            calendarUriIntent
        } else {
            null
        }
    }

    private fun resolveEnvironmentPackages(): SystemEnvironmentPackages {
        val selfPackage = appContext.packageName

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homeLaunchers = buildSet {
            addAll(queryIntentPackages(homeIntent, PackageManager.MATCH_DEFAULT_ONLY))
            addAll(queryIntentPackages(homeIntent, PackageManager.MATCH_ALL))
            resolveDefaultActivityPackage(homeIntent)?.let { add(it) }
            remove(selfPackage)
        }

        val dialIntent = Intent(Intent.ACTION_DIAL)
        val dialers = buildSet {
            getDefaultDialerPackageName()?.let { add(it) }
            addAll(queryIntentPackages(dialIntent, PackageManager.MATCH_ALL))
            remove(selfPackage)
        }

        val imm = appContext.getSystemService(InputMethodManager::class.java)
        val imes = runCatching {
            imm?.enabledInputMethodList
                ?.mapNotNull { it.packageName?.takeIf(String::isNotBlank) }
                ?.toSet()
                .orEmpty()
        }.getOrDefault(emptySet())

        val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        val clocks = buildSet {
            addAll(queryIntentPackages(alarmIntent, PackageManager.MATCH_ALL))
            addAll(FALLBACK_CLOCK_PACKAGES)
            remove(selfPackage)
        }

        return SystemEnvironmentPackages(
            homeLauncherPackages = homeLaunchers,
            dialerPackages = dialers,
            imePackages = imes,
            clockPackages = clocks,
        )
    }

    private fun getDefaultDialerPackageName(): String? {
        val telecomManager = appContext.getSystemService(TelecomManager::class.java) ?: return null
        return runCatching { telecomManager.defaultDialerPackage }
            .getOrNull()
            ?.takeIf(String::isNotBlank)
    }

    private fun queryIntentPackages(intent: Intent, flags: Int): Set<String> {
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(flags.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(intent, flags)
            }
        }.getOrDefault(emptyList())

        return resolveInfos
            .mapNotNull { it.activityInfo?.packageName?.takeIf(String::isNotBlank) }
            .toSet()
    }

    private fun resolveDefaultActivityPackage(intent: Intent): String? =
        resolveActivityInfo(intent)?.activityInfo?.packageName?.takeIf(String::isNotBlank)

    private fun resolveActivityInfo(intent: Intent) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }.getOrNull()

    private fun getApplicationLabelOrNull(packageName: String): String? = runCatching {
        val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
        packageManager.getApplicationLabel(appInfo).toString().trim().takeIf(String::isNotEmpty)
    }.getOrNull()

    private companion object {
        const val CACHE_TTL_MS = 60_000L
        const val DEFAULT_DIALER_LABEL = "Phone"
        val FALLBACK_CLOCK_PACKAGES = setOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
        )
    }
}
