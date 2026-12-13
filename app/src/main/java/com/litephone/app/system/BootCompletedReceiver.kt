package com.litephone.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.litephone.app.LitePhoneApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Reconciles active focus session state, alarms, and foreground service after device reboot
 * or app package replacement.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val app = context.applicationContext as? LitePhoneApplication ?: return
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                app.container.focusRepository.isLoaded.first { it }
                app.container.sessionController.reconcileSessionState()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
