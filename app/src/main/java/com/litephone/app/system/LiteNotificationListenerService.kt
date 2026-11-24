package com.litephone.app.system

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.litephone.app.LitePhoneApplication
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.model.DigestNotificationItem

/**
 * Listens for device notifications to power inline Niagara home screen notification previews
 * under pinned apps and batch non-essential notifications into the Calm Notification Digest.
 */
class LiteNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        val current = runCatching { activeNotifications }.getOrNull() ?: return
        for (sbn in current) {
            processPostedNotification(sbn, allowAutoCancel = false)
        }
    }

    override fun onListenerDisconnected() {
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        processPostedNotification(sbn, allowAutoCancel = true)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        val app = applicationContext as? LitePhoneApplication ?: return
        app.container.notificationDigestRepository.removeNotification(key)
    }

    private fun processPostedNotification(
        sbn: StatusBarNotification,
        allowAutoCancel: Boolean,
    ) {
        val pkg = sbn.packageName?.takeIf { it.isNotBlank() } ?: return
        if (
            pkg == BlockingPolicyEngine.LITE_PHONE_PACKAGE ||
            pkg in IGNORED_SYSTEM_PACKAGES
        ) {
            return
        }

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            return
        }
        val category = notification.category
        if (category == Notification.CATEGORY_TRANSPORT ||
            category == Notification.CATEGORY_SERVICE ||
            category == Notification.CATEGORY_PROGRESS
        ) {
            return
        }

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()
            ?.trim()
            .orEmpty()
        val text = (
            extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras?.getCharSequence(Notification.EXTRA_TEXT)
            )
            ?.toString()
            ?.trim()
            .orEmpty()

        if (title.isEmpty() && text.isEmpty()) {
            return
        }

        val app = applicationContext as? LitePhoneApplication ?: return
        val state = app.container.focusRepository.state.value
        val appLabel = state.renamedApps[pkg]?.trim()?.takeIf { it.isNotEmpty() }
            ?: app.container.installedAppsRepository.getAppLabel(pkg)

        val isInlineEligible = pkg in state.pinnedPackages || pkg in state.allowedPackages
        if (!isInlineEligible && !state.notificationDigestEnabled) {
            return
        }

        val item = DigestNotificationItem(
            key = sbn.key,
            packageName = pkg,
            appLabel = appLabel,
            title = title.ifEmpty { appLabel },
            text = text,
            timestampEpochMs = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
            isOngoing = sbn.isOngoing,
        )

        app.container.notificationDigestRepository.upsertNotification(
            item = item,
            isInlineEligible = isInlineEligible,
            contentIntent = notification.contentIntent,
        )

        val shouldBatchCancel = allowAutoCancel &&
            !isInlineEligible &&
            !sbn.isOngoing &&
            notification.category != Notification.CATEGORY_CALL &&
            notification.category != Notification.CATEGORY_ALARM &&
            (state.autoDismissDigestNotifications || state.activeSession != null)

        if (shouldBatchCancel) {
            runCatching { cancelNotification(sbn.key) }
        }
    }

    companion object {
        @Volatile
        var activeInstance: LiteNotificationListenerService? = null
            private set

        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.samsung.android.incallui",
            "com.google.android.dialer",
        )
    }
}
