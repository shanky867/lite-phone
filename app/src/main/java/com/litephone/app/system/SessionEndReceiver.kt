package com.litephone.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.litephone.app.LitePhoneApplication
import com.litephone.app.domain.model.SessionOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives the scheduled session-end alarm and completes the focus session asynchronously.
 */
class SessionEndReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != null && action != SessionAlarmScheduler.ACTION_SESSION_END) {
            return
        }
        val app = context.applicationContext as? LitePhoneApplication ?: return
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                val repo = app.container.focusRepository
                val active = repo.state.value.activeSession ?: repo.readActiveSessionSnapshotSync()
                val now = System.currentTimeMillis()
                if (active != null && active.endEpochMs - now > STALE_ALARM_TOLERANCE_MS) {
                    // Session was extended after this alarm was scheduled; reconcile instead of ending early.
                    app.container.sessionController.reconcileSessionState()
                } else {
                    app.container.sessionController.finishSession(SessionOutcome.COMPLETED)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val STALE_ALARM_TOLERANCE_MS = 2_000L
        val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
