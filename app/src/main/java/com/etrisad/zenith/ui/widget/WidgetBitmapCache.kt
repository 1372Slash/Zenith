package com.etrisad.zenith.ui.widget

import android.graphics.Bitmap
import android.util.LruCache

/**
 * Shared byte-bounded Bitmap cache for all Glance widgets.
 *
 * Replaces five separate unbounded item-count `LruCache(20)` caches (which could hold up to
 * 100 duplicated bitmaps) with a single 4 MB memory-budgeted cache.
 */
object WidgetBitmapCache {

    private const val MAX_SIZE_KB = 4 * 1024 // 4 MB total across all widgets

    private val cache = object : LruCache<String, Bitmap>(MAX_SIZE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    fun get(key: String): Bitmap? {
        val bmp = cache.get(key)
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun put(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            cache.put(key, bitmap)
        }
    }

    fun clear() {
        try {
            cache.evictAll()
        } catch (_: Exception) {
        }
    }
}
