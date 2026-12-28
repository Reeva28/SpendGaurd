package com.spendguard.service

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log

/**
 * Notices new screenshots via MediaStore (needs photo access). Only reports images whose name or
 * folder says "screenshot", taken in the last 2 minutes. It never opens other photos.
 */
class ScreenshotWatcher(
    private val context: Context,
    private val onScreenshot: (uri: Uri, takenAtMs: Long) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val collection: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    private val startedAtSec = System.currentTimeMillis() / 1000
    private val seen = LinkedHashSet<Long>()
    private var registered = false

    private val check = Runnable { query() }
    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            // Screenshots arrive as several change events (pending -> finished); wait for them to settle.
            handler.removeCallbacks(check)
            handler.postDelayed(check, SETTLE_MS)
        }
    }

    fun start() {
        if (registered) return
        runCatching {
            context.contentResolver.registerContentObserver(collection, true, observer)
            registered = true
        }.onFailure { Log.w(TAG, "Could not watch screenshots", it) }
    }

    fun stop() {
        handler.removeCallbacks(check)
        if (registered) runCatching { context.contentResolver.unregisterContentObserver(observer) }
        registered = false
    }

    private fun query() {
        if (!Permissions.hasScreenshotAccess(context)) return
        val minAddedSec = maxOf(startedAtSec, System.currentTimeMillis() / 1000 - MAX_AGE_SEC)
        val q = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        @Suppress("DEPRECATION")
        val pathColumn = if (q) MediaStore.Images.Media.RELATIVE_PATH else MediaStore.Images.Media.DATA
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DISPLAY_NAME,
            pathColumn,
        )
        val selection = "${MediaStore.Images.Media.DATE_ADDED} >= ?" +
            if (q) " AND ${MediaStore.Images.Media.IS_PENDING} = 0" else ""
        val cursor = runCatching {
            context.contentResolver.query(
                collection, projection, selection, arrayOf(minAddedSec.toString()),
                "${MediaStore.Images.Media.DATE_ADDED} DESC",
            )
        }.getOrNull() ?: return
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                if (!seen.add(id)) continue
                if (seen.size > 200) seen.remove(seen.first())
                val name = c.getString(2).orEmpty()
                val path = c.getString(3).orEmpty()
                if (!isScreenshot(name, path)) continue
                onScreenshot(ContentUris.withAppendedId(collection, id), c.getLong(1) * 1000)
            }
        }
    }

    companion object {
        private const val TAG = "ScreenshotWatcher"
        private const val SETTLE_MS = 800L
        private const val MAX_AGE_SEC = 120L

        fun isScreenshot(name: String, path: String): Boolean =
            "$name $path".lowercase().let { it.contains("screenshot") || it.contains("screen_shot") || it.contains("screencapture") }
    }
}
