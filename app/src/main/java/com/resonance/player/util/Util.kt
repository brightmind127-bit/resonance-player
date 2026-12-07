package com.resonance.player.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

fun formatTime(ms: Long): String {
    if (ms < 0) return "0:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatDurationWords(ms: Long): String {
    val totalMin = ms / 60000
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m.coerceAtLeast(if (ms > 0) 1 else 0)}m"
    }
}

fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(Locale.US, "%.2f GB", bytes / 1e9)
    bytes >= 1_000_000 -> String.format(Locale.US, "%.1f MB", bytes / 1e6)
    bytes >= 1_000 -> String.format(Locale.US, "%.0f KB", bytes / 1e3)
    else -> "$bytes B"
}

fun formatSpeed(speed: Float): String {
    val s = String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
    return "${s}x"
}

/** Loads embedded cover art for any audio uri, with an in-memory cache. */
object Artwork {
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8 / 1024).toInt().coerceAtMost(48 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val missing = java.util.Collections.synchronizedSet(HashSet<String>())

    /** Bumped whenever a cover changes so on-screen images reload. */
    val version = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun invalidate(uris: List<String>) {
        val set = uris.toSet()
        cache.snapshot().keys.filter { it.substringBeforeLast('@') in set }.forEach { cache.remove(it) }
        missing.removeAll(set)
        version.value = version.value + 1
    }

    fun cached(uri: String, size: Int): Bitmap? = cache.get("$uri@$size")
    fun isMissing(uri: String): Boolean = uri in missing

    suspend fun load(context: Context, uri: String, size: Int = 512): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$uri@$size"
        cache.get(key)?.let { return@withContext it }
        if (uri in missing) return@withContext null
        val bmp = loadUncached(context, Uri.parse(uri), size)
        if (bmp != null) cache.put(key, bmp) else missing.add(uri)
        bmp
    }

    fun loadBlocking(context: Context, uri: String, size: Int): Bitmap? {
        val key = "$uri@$size"
        cache.get(key)?.let { return it }
        if (uri in missing) return null
        val bmp = loadUncached(context, Uri.parse(uri), size)
        if (bmp != null) cache.put(key, bmp) else missing.add(uri)
        return bmp
    }

    private fun loadUncached(context: Context, uri: Uri, size: Int): Bitmap? {
        com.resonance.player.data.CoverStore.fileFor(uri.toString())?.let { f ->
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, opts)
                var sample = 1
                while (opts.outWidth / (sample * 2) >= size && opts.outHeight / (sample * 2) >= size) sample *= 2
                BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()?.let { return it }
        }
        if (uri.authority == "media" && Build.VERSION.SDK_INT >= 29) {
            runCatching { return context.contentResolver.loadThumbnail(uri, Size(size, size), null) }
        }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture ?: return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            var sample = 1
            while (opts.outWidth / (sample * 2) >= size && opts.outHeight / (sample * 2) >= size) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (t: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}

/** Reads title/artist/duration for a file picked through the system file picker. */
object FileMeta {
    data class Info(val title: String?, val artist: String?, val album: String?, val durationMs: Long)

    fun read(context: Context, uri: Uri): Info {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, uri)
            Info(
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
            )
        } catch (t: Throwable) {
            Info(null, null, null, 0)
        } finally {
            runCatching { r.release() }
        }
    }

    fun displayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0) ?: ""
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Audio"
    }
}
