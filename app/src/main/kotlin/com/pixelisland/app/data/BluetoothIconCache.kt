package com.pixelisland.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Lightweight memory + disk cache for real physical Bluetooth device photos captured
 * from Fast Pair and companion notifications.
 */
object BluetoothIconCache {

    private const val MAX_MEMORY_ENTRIES = 16
    private const val MAX_ICON_PX = 160
    private const val CACHE_DIR_NAME = "bt_icons"

    private val memoryCache = object : LinkedHashMap<String, Bitmap>(MAX_MEMORY_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > MAX_MEMORY_ENTRIES
        }
    }

    fun normalizeKey(deviceName: String): String {
        return deviceName
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(64)
    }

    @Synchronized
    fun saveDevicePhoto(context: Context, deviceName: String, source: Bitmap) {
        val key = normalizeKey(deviceName)
        if (key.length < 2) return

        val scaled = scaleDownIfNeeded(source, MAX_ICON_PX)
        memoryCache[key] = scaled

        try {
            val dir = File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
            val outFile = File(dir, "$key.png")
            FileOutputStream(outFile).use { stream ->
                scaled.compress(Bitmap.CompressFormat.PNG, 92, stream)
            }
        } catch (_: Exception) {
            // Disk write failure shouldn't affect runtime behavior.
        }
    }

    @Synchronized
    fun getDevicePhoto(context: Context, deviceName: String): Bitmap? {
        val targetKey = normalizeKey(deviceName)
        if (targetKey.length < 2) return null

        memoryCache[targetKey]?.let { return it }
        memoryCache.entries.firstOrNull { (k, _) ->
            k.contains(targetKey) || targetKey.contains(k)
        }?.value?.let { return it }

        return try {
            val dir = File(context.cacheDir, CACHE_DIR_NAME)
            if (!dir.exists()) return null
            val exactFile = File(dir, "$targetKey.png")
            val matchFile = if (exactFile.exists()) {
                exactFile
            } else {
                dir.listFiles()?.firstOrNull { file ->
                    val base = file.nameWithoutExtension
                    base.length >= 3 && (base.contains(targetKey) || targetKey.contains(base))
                }
            } ?: return null

            BitmapFactory.decodeFile(matchFile.absolutePath)?.also { decoded ->
                memoryCache[matchFile.nameWithoutExtension] = decoded
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxSizePx: Int): Bitmap {
        val maxDim = maxOf(bitmap.width, bitmap.height)
        if (maxDim <= maxSizePx || maxDim <= 0) return bitmap
        val ratio = maxSizePx.toFloat() / maxDim.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
