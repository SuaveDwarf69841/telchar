package com.telchar.codex.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A newer build waiting on GitHub. */
data class Release(val build: Long, val name: String, val notes: String, val apkUrl: String, val pageUrl: String)

/**
 * Looks for a newer Telchar on GitHub releases and installs it.
 * Every build of main is published as release v1.0.<build>, with Telchar.apk attached and the build
 * number as the app's versionCode, so "newer" is just a bigger number.
 */
object Updater {
    const val REPO = "SuaveDwarf69841/telchar"
    const val PAGE = "https://github.com/$REPO/releases/latest"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val PREFS = "updates"

    fun installedBuild(ctx: Context): Long {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    }

    fun installedName(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"

    /** The build number in a tag like v1.0.57 or build-57: the last run of digits. */
    fun buildOf(tag: String): Long? = Regex("(\\d+)(?!.*\\d)").find(tag)?.value?.toLongOrNull()

    private fun get(url: String, accept: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 20_000; instanceFollowRedirects = true
            setRequestProperty("Accept", accept); setRequestProperty("User-Agent", "Telchar-app")
        }

    /** Blocking: call off the main thread. Null when up to date, offline, or GitHub is unreachable. */
    fun check(ctx: Context, force: Boolean = false): Release? {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong("lastCheck", 0) < 3 * 60 * 60 * 1000L) return null
        return runCatching {
            val c = get(API, "application/vnd.github+json")
            if (c.responseCode != 200) return null
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            prefs.edit().putLong("lastCheck", now).apply()
            val tag = j.optString("tag_name"); val build = buildOf(tag) ?: return null
            if (build <= installedBuild(ctx)) return null
            if (!force && prefs.getLong("skipped", 0) >= build) return null
            val assets = j.optJSONArray("assets") ?: return null
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") } ?: return null
            Release(build, j.optString("name").ifBlank { tag }, j.optString("body").trim(), apk.getString("browser_download_url"), j.optString("html_url", PAGE))
        }.getOrNull()
    }

    fun skip(ctx: Context, r: Release) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("skipped", r.build).apply()

    /** Blocking download into the app's cache, reporting progress 0..1. */
    fun download(ctx: Context, r: Release, progress: (Float) -> Unit): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "Telchar-${r.build}.apk")
        val c = get(r.apkUrl, "application/octet-stream")
        if (c.responseCode !in 200..299) error("GitHub answered ${c.responseCode}")
        val total = c.contentLengthLong
        c.inputStream.use { input -> out.outputStream().use { o ->
            val buf = ByteArray(64 * 1024); var done = 0L
            while (true) { val n = input.read(buf); if (n < 0) break; o.write(buf, 0, n); done += n; if (total > 0) progress(done.toFloat() / total) }
        } }
        return out
    }

    /** Android asks once for permission to install apps from Telchar. */
    fun canInstall(ctx: Context) = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    fun askInstallPermission(ctx: Context) = ctx.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun install(ctx: Context, apk: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", apk)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openPage(ctx: Context, url: String = PAGE) = ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
