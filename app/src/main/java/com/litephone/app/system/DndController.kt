package com.litephone.app.system

import android.app.NotificationManager
import android.content.Context
import com.litephone.app.domain.model.DndSnapshot

/**
 * Safely toggles Do Not Disturb during focus sessions when notification policy access is granted,
 * preserving and restoring the user's prior interruption filter when Lite Phone applied it.
 */
class DndController(context: Context) {

    private val notificationManager: NotificationManager? =
        context.applicationContext.getSystemService(NotificationManager::class.java)

    fun isDndAccessGranted(): Boolean =
        notificationManager?.isNotificationPolicyAccessGranted == true

    fun applyFocusDndIfAllowed(): DndSnapshot? {
        val nm = notificationManager ?: return null
        if (!nm.isNotificationPolicyAccessGranted) {
            return null
        }
        val previousFilter = runCatching { nm.currentInterruptionFilter }
            .getOrDefault(NotificationManager.INTERRUPTION_FILTER_UNKNOWN)

        val alreadySuppressing = previousFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY ||
            previousFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS ||
            previousFilter == NotificationManager.INTERRUPTION_FILTER_NONE

        if (alreadySuppressing) {
            return DndSnapshot(
                previousFilter = previousFilter,
                appliedByLitePhone = false,
            )
        }

        val applied = runCatching {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            true
        }.getOrDefault(false)

        return if (applied) {
            DndSnapshot(
                previousFilter = previousFilter,
                appliedByLitePhone = true,
            )
        } else {
            null
        }
    }

    fun restoreDnd(snapshot: DndSnapshot?) {
        if (snapshot == null || !snapshot.appliedByLitePhone) {
            return
        }
        val nm = notificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) {
            return
        }
        val targetFilter = if (snapshot.previousFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
            NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            snapshot.previousFilter
        }
        runCatching {
            nm.setInterruptionFilter(targetFilter)
        }
    }
}
