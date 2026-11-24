package com.litephone.app.data

import android.app.PendingIntent
import com.litephone.app.domain.model.DigestNotificationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates live inline app notifications for Niagara home screen rows and batched
 * non-essential notifications for the Calm Notification Digest.
 */
class NotificationDigestRepository {

    private val _inlineByPackage = MutableStateFlow<Map<String, List<DigestNotificationItem>>>(emptyMap())
    val inlineByPackage: StateFlow<Map<String, List<DigestNotificationItem>>> = _inlineByPackage.asStateFlow()

    private val _digestItems = MutableStateFlow<List<DigestNotificationItem>>(emptyList())
    val digestItems: StateFlow<List<DigestNotificationItem>> = _digestItems.asStateFlow()

    private val pendingIntents = ConcurrentHashMap<String, PendingIntent>()

    fun upsertNotification(
        item: DigestNotificationItem,
        isInlineEligible: Boolean,
        contentIntent: PendingIntent? = null,
    ) {
        if (item.title.isBlank() && item.text.isBlank()) return
        if (contentIntent != null) {
            pendingIntents[item.key] = contentIntent
        }

        if (isInlineEligible) {
            _inlineByPackage.update { current ->
                val existing = current[item.packageName].orEmpty()
                    .filterNot {
                        it.key == item.key ||
                            (it.title == item.title && it.text == item.text)
                    }
                val updatedList = (listOf(item) + existing).take(MAX_INLINE_PER_PACKAGE)
                current + (item.packageName to updatedList)
            }
            // Also ensure it is not duplicated in the non-essential digest
            _digestItems.update { list -> list.filterNot { it.key == item.key } }
        } else {
            _digestItems.update { current ->
                val filtered = current.filterNot {
                    it.key == item.key ||
                        (it.packageName == item.packageName && it.title == item.title && it.text == item.text)
                }
                (listOf(item) + filtered).take(MAX_DIGEST_ITEMS)
            }
        }
    }

    fun removeNotification(key: String) {
        pendingIntents.remove(key)
        _inlineByPackage.update { current ->
            val next = LinkedHashMap<String, List<DigestNotificationItem>>()
            for ((pkg, items) in current) {
                val remaining = items.filterNot { it.key == key }
                if (remaining.isNotEmpty()) {
                    next[pkg] = remaining
                }
            }
            next
        }
    }

    fun dismissInlineForPackage(packageName: String) {
        _inlineByPackage.update { current ->
            current[packageName]?.forEach { pendingIntents.remove(it.key) }
            current - packageName
        }
    }

    fun dismissDigestItem(key: String) {
        pendingIntents.remove(key)
        _digestItems.update { current -> current.filterNot { it.key == key } }
    }

    fun clearAllDigest() {
        _digestItems.value.forEach { pendingIntents.remove(it.key) }
        _digestItems.value = emptyList()
    }

    fun triggerNotificationIntent(key: String): Boolean {
        val intent = pendingIntents.remove(key) ?: return false
        return runCatching {
            intent.send()
            true
        }.getOrDefault(false)
    }

    private companion object {
        const val MAX_INLINE_PER_PACKAGE = 3
        const val MAX_DIGEST_ITEMS = 40
    }
}
