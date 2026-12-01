package com.rishabh.holodash

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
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
        if (BuildConfig.DEBUG) Thread {
            val dir = java.io.File(filesDir, "templates").apply { mkdirs() }
            for ((name, bmp) in ManeuverIcons.renderTemplates(this)) java.io.File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.start()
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
            // Every extra, to see where Maps keeps the distance (debug builds only).
            Log.d(TAG, "extras: " + ex.keySet().joinToString { k -> "$k=[${ex.get(k)?.toString()?.take(160)}]" } + " ticker=[${n.tickerText}]")
            dumpIcons(ex, "$title | $text")
        }
        val navigationLike = n.category == Notification.CATEGORY_NAVIGATION || sbn.isOngoing || sbn.packageName != NavBus.MAPS
        if (!navigationLike) return
        val chip = ex.getCharSequence("android.shortCriticalText")?.toString()
        val arrow = ManeuverIcons.classify(this, mapsIcon(ex))
        val step = MapsParser.parse(title, text, big, chip, arrow) ?: return
        NavBus.post(sbn.key, step)
    }

    /** Maps' turn arrow: the large icon (also the chip icon on One UI). */
    private fun mapsIcon(ex: android.os.Bundle): Icon? =
        listOf(Notification.EXTRA_LARGE_ICON, "android.ongoingActivityNoti.chipIcon").firstNotNullOfOrNull { k ->
            try { ex.getParcelable(k, Icon::class.java) } catch (_: Exception) { null }
        }

    /** Debug only: saves each new icon Maps sends (the turn arrow lives there) to files/icons, to see them. */
    private fun dumpIcons(ex: android.os.Bundle, label: String) {
        for (k in listOf(Notification.EXTRA_LARGE_ICON, "android.ongoingActivityNoti.chipIcon", "android.ongoingActivityNoti.nowbarIcon", "android.ongoingActivityNoti.secondIcon")) {
            val icon = try { ex.getParcelable(k, Icon::class.java) } catch (_: Exception) { null } ?: continue
            val d = icon.loadDrawable(this) ?: continue
            val w = d.intrinsicWidth.coerceIn(1, 512); val h = d.intrinsicHeight.coerceIn(1, 512)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, w, h); d.draw(Canvas(bmp))
            val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
            val hash = px.contentHashCode().toUInt().toString(16)
            val dir = java.io.File(filesDir, "icons").apply { mkdirs() }
            val f = java.io.File(dir, "${k.substringAfterLast('.')}-$hash.png")
            if (!f.exists()) {
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                java.io.File(dir, "index.txt").appendText("${f.name}\t$label\n")
                Log.d(TAG, "icon ${f.name} for [$label]")
            }
        }
    }

    companion object {
        const val TAG = "HoloDashMaps"
    }
}
