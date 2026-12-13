package com.litephone.app.system

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.litephone.app.domain.model.PermissionState

/**
 * Inspects required and optional system permissions and constructs system settings intents
 * for onboarding and readiness checks.
 */
class PermissionChecker(context: Context) {

    private val appContext: Context = context.applicationContext

    fun checkPermissions(): PermissionState {
        return PermissionState(
            accessibilityEnabled = isAccessibilityServiceEnabled(),
            dndAccessGranted = isDndAccessGranted(),
            notificationsGranted = isNotificationsGranted(),
            exactAlarmsGranted = isExactAlarmsGranted(),
            usageStatsGranted = isUsageStatsGranted(),
        )
    }

    fun createAccessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createAppDetailsSettingsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", appContext.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createDndSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createExactAlarmSettingsIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", appContext.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            createAppDetailsSettingsIntent()
        }

    fun createNotificationSettingsIntent(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createUsageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val targetPackage = appContext.packageName
        val targetClass = LitePhoneAccessibilityService::class.java.name
        val targetComponent = ComponentName(targetPackage, targetClass)
        val expectedFull = targetComponent.flattenToString()
        val expectedShort = targetComponent.flattenToShortString()

        val accessibilityManager = appContext.getSystemService(AccessibilityManager::class.java)
        val enabledViaManager = runCatching {
            accessibilityManager
                ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                ?.any { info ->
                    info.id == expectedFull ||
                        info.id == expectedShort ||
                        info.resolveInfo?.serviceInfo?.let { serviceInfo ->
                            serviceInfo.packageName == targetPackage &&
                                serviceInfo.name == targetClass
                        } == true
                } == true
        }.getOrDefault(false)

        if (enabledViaManager) {
            return true
        }

        val masterEnabled = runCatching {
            Settings.Secure.getInt(
                appContext.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0,
            ) == 1
        }.getOrDefault(false)
        if (!masterEnabled) {
            return false
        }

        val enabledList = runCatching {
            Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull() ?: return false

        return enabledList.split(':').any { entry ->
            val component = ComponentName.unflattenFromString(entry)
            component?.packageName == targetPackage && component.className == targetClass
        }
    }

    private fun isDndAccessGranted(): Boolean =
        appContext.getSystemService(NotificationManager::class.java)
            ?.isNotificationPolicyAccessGranted == true

    private fun isNotificationsGranted(): Boolean {
        val postNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val channelEnabled = appContext.getSystemService(NotificationManager::class.java)
            ?.areNotificationsEnabled() ?: true
        return postNotifGranted && channelEnabled
    }

    private fun isExactAlarmsGranted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true
        }
        return appContext.getSystemService(AlarmManager::class.java)
            ?.canScheduleExactAlarms() == true
    }

    private fun isUsageStatsGranted(): Boolean = runCatching {
        val appOps = appContext.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName,
            )
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)
}
