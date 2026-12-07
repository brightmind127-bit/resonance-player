package com.resonance.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.resonance.player.util.Artwork
import com.resonance.player.widget.WidgetRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Custom cover photos chosen by the user. Each audio uri can point to an image file;
 * a book registers all its chapter uris to the same image, so every chapter shows it.
 */
object CoverStore {
    private lateinit var app: Context
    private val map = HashMap<String, String>() // audio uri -> image path

    fun init(context: Context) {
        app = context.applicationContext
        val sp = app.getSharedPreferences("covers", Context.MODE_PRIVATE)
        sp.all.forEach { (k, v) -> if (v is String) map[k] = v }
    }

    /** The custom cover file for an audio uri, if one was set and still exists. */
    fun fileFor(audioUri: String): File? = synchronized(map) { map[audioUri] }?.let { File(it) }?.takeIf { it.exists() }

    fun hasCover(audioUri: String?): Boolean = audioUri != null && fileFor(audioUri) != null

    /** Copies (and downsizes) the picked image, then links it to all [audioUris]. */
    suspend fun set(context: Context, audioUris: List<String>, image: Uri, name: String): Boolean = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val safe = name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(60)
        val out = File(dir, "${safe}_${System.currentTimeMillis()}.jpg")
        val ok = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(image)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 1000 && bounds.outHeight / (sample * 2) >= 1000) sample *= 2
            val bmp = context.contentResolver.openInputStream(image)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching false
            out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        }.getOrDefault(false)
        if (!ok) return@withContext false
        val old = HashSet<String>()
        val sp = context.getSharedPreferences("covers", Context.MODE_PRIVATE).edit()
        synchronized(map) {
            audioUris.forEach { u ->
                map[u]?.let { old += it }
                map[u] = out.absolutePath
                sp.putString(u, out.absolutePath)
            }
        }
        sp.apply()
        cleanup(old)
        Artwork.invalidate(audioUris)
        WidgetRenderer.updateAll(context)
        true
    }

    fun remove(context: Context, audioUris: List<String>) {
        val old = HashSet<String>()
        val sp = context.getSharedPreferences("covers", Context.MODE_PRIVATE).edit()
        synchronized(map) {
            audioUris.forEach { u -> map.remove(u)?.let { old += it }; sp.remove(u) }
        }
        sp.apply()
        cleanup(old)
        Artwork.invalidate(audioUris)
        WidgetRenderer.updateAll(context)
    }

    /** Deletes image files that no audio uri uses anymore. */
    private fun cleanup(paths: Set<String>) {
        val used = synchronized(map) { map.values.toSet() }
        paths.filter { it !in used }.forEach { runCatching { File(it).delete() } }
    }
}
