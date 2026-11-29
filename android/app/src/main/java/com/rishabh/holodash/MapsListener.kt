package com.rishabh.holodash

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The latest step from Google Maps, shared between the listener service and the app. */
object NavBus {
    const val MAPS = "com.google.android.apps.maps"

    data class Posted(val key: String, val step: MapsStep, val atMillis: Long)

    private val _step = MutableStateFlow<Posted?>(null)
    val step: StateFlow<Posted?> = _step

    fun post(key: String, step: MapsStep) {
        val cur = _step.value
        // Maps re-posts the same text when only the ETA changes; keep the old timestamp so the
        // distance estimate between updates doesn't jump back.
        if (cur != null && cur.key == key && cur.step == step) return
        _step.value = Posted(key, step, System.currentTimeMillis())
    }

    fun remove(key: String) {
        if (_step.value?.key == key) _step.value = null
    }

    fun clear() {
        _step.value = null
    }

    fun hasAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun component(context: Context) = ComponentName(context, MapsListener::class.java)
}

/**
 * Reads only Google Maps' turn-by-turn notification: the distance to the next turn and its instruction.
 * Every other notification is ignored and nothing is stored.
 */
class MapsListener : NotificationListenerService() {

    override fun onListenerConnected() {
        try {
            activeNotifications?.forEach(::handle)
        } catch (_: Exception) {
        }
    }

    override fun onListenerDisconnected() {
        NavBus.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (accepts(sbn)) NavBus.remove(sbn.key)
    }

    // Debug builds also accept notifications posted with `adb shell cmd notification post`, for testing without Maps.
    private fun accepts(sbn: StatusBarNotification) =
        sbn.packageName == NavBus.MAPS || (BuildConfig.DEBUG && sbn.packageName == "com.android.shell")

    private fun handle(sbn: StatusBarNotification) {
        if (!accepts(sbn)) return
        val n = sbn.notification
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val big = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        if (BuildConfig.DEBUG) {
            val sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
            Log.d(TAG, "pkg=${sbn.packageName} cat=${n.category} ongoing=${sbn.isOngoing} title=[$title] text=[$text] big=[$big] sub=[$sub]")
        }
        val navigationLike = n.category == Notification.CATEGORY_NAVIGATION || sbn.isOngoing || sbn.packageName != NavBus.MAPS
        if (!navigationLike) return
        val step = MapsParser.parse(title, text, big) ?: return
        NavBus.post(sbn.key, step)
    }

    companion object {
        const val TAG = "HoloDashMaps"
    }
}
