package app.handyscreenshot

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A release on GitHub that is newer than the installed app. */
data class Update(val code: Int, val name: String, val apkUrl: String)

/**
 * Finds, downloads and installs releases made by .github/workflows/release.yml.
 * They are tagged v0.1.N, where N is the APK's versionCode.
 * All functions here block, so call them off the main thread.
 */
object Updater {
    private const val LATEST = "https://api.github.com/repos/gi4c0/handy-screenshot/releases/latest"
    const val CHECK_INTERVAL_MS = 60 * 60 * 1000L

    /** The latest release if it is newer than the installed app, or null. */
    fun check(context: Context): Update? {
        val conn = open(LATEST)
        val json = try {
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
        val tag = json.getString("tag_name")
        val code = tag.substringAfterLast('.').toIntOrNull() ?: return null
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        if (code <= installed) return null
        val assets = json.getJSONArray("assets")
        val apk = (0 until assets.length()).map(assets::getJSONObject)
            .firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
        return Update(code, tag.removePrefix("v"), apk.getString("browser_download_url"))
    }

    /**
     * Streams the APK into an install session, then asks Android to install it. The result goes to
     * [action] as a broadcast. Android rejects an APK of another app or with another signing key.
     */
    fun downloadAndInstall(context: Context, update: Update, action: String, onProgress: (Float) -> Unit) {
        val installer = context.packageManager.packageInstaller
        // Left over from an update that was interrupted.
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                val conn = open(update.apkUrl)
                try {
                    val total = conn.contentLengthLong
                    conn.inputStream.use { input ->
                        session.openWrite("app.apk", 0, total).use { out ->
                            val buffer = ByteArray(64 * 1024)
                            var done = 0L
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                                done += n
                                if (total > 0) onProgress(done.toFloat() / total)
                            }
                            if (total > 0 && done != total) throw IOException("Download was cut off")
                            session.fsync(out)
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                // Mutable, because the installer adds the result to the intent.
                val result = PendingIntent.getBroadcast(
                    context, id, Intent(action).setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(result.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 30_000
        if (conn.responseCode != 200) {
            conn.disconnect()
            throw IOException("HTTP ${conn.responseCode}")
        }
        return conn
    }
}
