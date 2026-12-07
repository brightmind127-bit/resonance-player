package com.resonance.player.update

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.resonance.player.R
import com.resonance.player.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Checks GitHub Releases for a newer build, notifies, and downloads + installs it. */
object Updater {
    private const val REPO = "brightmind127-bit/resonance-player"
    private const val CHANNEL = "ripple_updates"
    private const val NOTIFICATION_ID = 7341
    private const val APK_NAME = "Ripple-update.apk"

    data class Release(
        val versionCode: Long, val versionName: String, val title: String,
        val notes: String, val apkUrl: String, val pageUrl: String,
        /** When the release was published (epoch ms), 0 if unknown. */
        val publishedAt: Long = 0,
        /** Download size of the APK in bytes, 0 if unknown. */
        val sizeBytes: Long = 0,
    ) {
        /** e.g. "7 Dec 2026 · 6:44 PM", in the phone's time zone and language. */
        fun releasedText(): String? = publishedAt.takeIf { it > 0 }?.let {
            val z = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
            z.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a"))
        }
        fun sizeText(): String? = sizeBytes.takeIf { it > 0 }?.let { formatBytes(it) }
    }

    fun formatBytes(b: Long): String = when {
        b >= 1_000_000 -> String.format(java.util.Locale.US, "%.1f MB", b / 1_000_000.0)
        b >= 1_000 -> "${b / 1_000} KB"
        else -> "$b B"
    }

    sealed interface DownloadState {
        data class Running(val progress: Float) : DownloadState
        data class Ready(val file: File) : DownloadState
        data class Failed(val reason: String) : DownloadState
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _available = MutableStateFlow<Release?>(null)
    val available: StateFlow<Release?> = _available.asStateFlow()
    /** The newest published release, even if it's the one already installed. */
    private val _latest = MutableStateFlow<Release?>(null)
    val latest: StateFlow<Release?> = _latest.asStateFlow()
    private val _download = MutableStateFlow<DownloadState?>(null)
    val download: StateFlow<DownloadState?> = _download.asStateFlow()
    /** Version the user closed the popup for during this app session. */
    val closedThisSession = MutableStateFlow<Long?>(null)
    private var downloadJob: Job? = null

    private fun sp(ctx: Context) = ctx.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun currentVersionCode(ctx: Context): Long = runCatching {
        PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
    }.getOrDefault(0)

    fun currentVersionName(ctx: Context): String = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    fun autoCheckEnabled(ctx: Context) = sp(ctx).getBoolean("auto", true)
    fun setAutoCheck(ctx: Context, on: Boolean) = sp(ctx).edit().putBoolean("auto", on).apply()

    fun skippedVersion(ctx: Context) = sp(ctx).getLong("skipped", -1)

    /** "Never show this update again" — only this version; newer ones will still appear. */
    fun skip(ctx: Context, r: Release) {
        sp(ctx).edit().putLong("skipped", r.versionCode).apply()
        NotificationManagerCompat.from(ctx).cancel(NOTIFICATION_ID)
    }

    fun shouldShowPopup(ctx: Context, r: Release?, closed: Long?): Boolean =
        r != null && r.versionCode > currentVersionCode(ctx) && r.versionCode != skippedVersion(ctx) && closed != r.versionCode

    /**
     * Fetches the latest release. Automatic checks are throttled; [force] always asks GitHub.
     * Returns the release if it is newer than the installed version.
     */
    suspend fun check(ctx: Context, force: Boolean = false, notify: Boolean = true, minIntervalMs: Long = 2 * 60_000L): Release? {
        val app = ctx.applicationContext
        if (!force && !autoCheckEnabled(app)) return null
        val now = System.currentTimeMillis()
        val last = sp(app).getLong("last_check", 0)
        if (!force && now - last < minIntervalMs) return _available.value
        val release = withContext(Dispatchers.IO) { fetchLatest() } ?: return null
        sp(app).edit().putLong("last_check", now).apply()
        _latest.value = release
        val newer = release.takeIf { it.versionCode > currentVersionCode(app) }
        _available.value = newer
        if (newer != null && notify && newer.versionCode != skippedVersion(app) &&
            sp(app).getLong("notified", -1) != newer.versionCode
        ) {
            postNotification(app, newer)
            sp(app).edit().putLong("notified", newer.versionCode).apply()
        }
        return newer
    }

    private fun fetchLatest(): Release? = runCatching {
        val conn = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "Ripple-Android")
        conn.setRequestProperty("Cache-Control", "no-cache")
        conn.useCaches = false
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        try {
            if (conn.responseCode != 200) return null
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val tag = json.optString("tag_name")
            val code = tag.substringAfterLast('.').filter { it.isDigit() }.toLongOrNull() ?: return null
            val assets = json.optJSONArray("assets")
            var apk = ""
            var size = 0L
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) {
                    apk = a.optString("browser_download_url"); size = a.optLong("size", 0); break
                }
            }
            val published = runCatching { java.time.Instant.parse(json.optString("published_at")).toEpochMilli() }.getOrDefault(0L)
            Release(
                versionCode = code,
                versionName = tag.removePrefix("v"),
                title = json.optString("name").ifBlank { tag },
                notes = cleanNotes(json.optString("body")),
                apkUrl = apk,
                pageUrl = json.optString("html_url"),
                publishedAt = published,
                sizeBytes = size,
            )
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    /** Turns light Markdown into friendly plain text. */
    private fun cleanNotes(md: String): String = md.lines()
        .filterNot { it.startsWith("Co-Authored-By") || it.startsWith("Claude-Session") }
        .joinToString("\n") { line ->
            line.replace("**", "").replace(Regex("^#+\\s*"), "").replace(Regex("^\\s*[-*]\\s+"), "•  ")
        }.trim()

    private fun postNotification(ctx: Context, r: Release) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            ctx, 41, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_SHOW_UPDATE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val first = r.notes.lines().firstOrNull { it.isNotBlank() } ?: "Tap to see what's new"
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_ripple)
            .setContentTitle("Ripple ${r.versionName} is available")
            .setContentText(first)
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.notes.take(400)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, n) }
    }

    // ------------------------------------------------------------------ download & install

    fun canInstall(ctx: Context): Boolean = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) runCatching {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openReleasePage(ctx: Context, r: Release) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.apkUrl.ifBlank { r.pageUrl })).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun startDownload(ctx: Context, r: Release) {
        val app = ctx.applicationContext
        if (r.apkUrl.isBlank()) { openReleasePage(app, r); return }
        if (_download.value is DownloadState.Running) return
        val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: run { openReleasePage(app, r); return }
        val target = File(dir, APK_NAME)
        target.delete()
        val dm = app.getSystemService(DownloadManager::class.java)
        val id = runCatching {
            dm.enqueue(
                DownloadManager.Request(Uri.parse(r.apkUrl))
                    .setTitle("Ripple ${r.versionName}")
                    .setDescription("Downloading update")
                    .setMimeType("application/vnd.android.package-archive")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, APK_NAME)
            )
        }.getOrElse {
            _download.value = DownloadState.Failed("Couldn't start the download"); return
        }
        _download.value = DownloadState.Running(0f)
        downloadJob?.cancel()
        downloadJob = scope.launch {
            while (isActive) {
                delay(400)
                val state = withContext(Dispatchers.IO) {
                    runCatching {
                        dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                            if (!c.moveToFirst()) return@use DownloadState.Failed("Download was cancelled")
                            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                            when (status) {
                                DownloadManager.STATUS_SUCCESSFUL -> DownloadState.Ready(target)
                                DownloadManager.STATUS_FAILED -> DownloadState.Failed("Download failed. Check your connection.")
                                else -> DownloadState.Running(if (total > 0) done.toFloat() / total else 0f)
                            }
                        } ?: DownloadState.Failed("Download was cancelled")
                    }.getOrElse { DownloadState.Failed("Download failed") }
                }
                _download.value = state
                if (state is DownloadState.Ready) {
                    install(app, state.file)
                    break
                }
                if (state is DownloadState.Failed) break
            }
        }
    }

    /** Opens the system installer. If Ripple isn't allowed to install apps yet, opens that setting first. */
    fun install(ctx: Context, file: File) {
        if (!canInstall(ctx)) {
            openInstallPermission(ctx)
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { _download.value = DownloadState.Failed("Couldn't open the installer") }
    }

    fun resetDownload() {
        if (_download.value !is DownloadState.Running) _download.value = null
    }
}

/** Checks for updates in the background (about every 30 minutes, when online), even with the app closed. */
class UpdateWorker(context: Context, params: androidx.work.WorkerParameters) : androidx.work.CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { Updater.check(applicationContext, minIntervalMs = 10 * 60_000L) }
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = androidx.work.PeriodicWorkRequestBuilder<UpdateWorker>(30, java.util.concurrent.TimeUnit.MINUTES)
                .setConstraints(
                    androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build()
                )
                .build()
            androidx.work.WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "ripple_update_check", androidx.work.ExistingPeriodicWorkPolicy.KEEP, req,
            )
        }
    }
}
