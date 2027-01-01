package id.tempelcepat

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Updater {
    private const val LATEST = "https://api.github.com/repos/FariNoveri/tempel-cepat/releases/latest"

    /** Jalankan di background thread. Mengembalikan pesan status. */
    @Synchronized
    fun check(context: Context): String = try {
        val release = JSONObject(open(LATEST).inputStream.bufferedReader().use { it.readText() })
        val latest = release.getString("tag_name").removePrefix("v").toLong()
        val current = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        when {
            latest <= current -> "Sudah versi terbaru"
            !context.packageManager.canRequestPackageInstalls() -> "Jalankan langkah 2 dulu"
            else -> {
                install(context, release.getJSONArray("assets").getJSONObject(0).getString("browser_download_url"))
                "Memasang versi $latest"
            }
        }
    } catch (e: Exception) {
        "Gagal cek update: ${e.message}"
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 30000
    }

    private fun install(context: Context, url: String) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("app.apk", 0, -1).use { output ->
                    open(url).inputStream.use { it.copyTo(output) }
                    session.fsync(output)
                }
                val result = PendingIntent.getBroadcast(
                    context, id, Intent(context, UpdateReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                )
                session.commit(result.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}
