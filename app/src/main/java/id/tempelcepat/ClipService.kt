package id.tempelcepat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentUris
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.app.ServiceCompat

class ClipService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var startedAt = 0L
    private var lastId = -1L

    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            // Tunggu sebentar sampai file screenshot selesai ditulis.
            handler.removeCallbacks(check)
            handler.postDelayed(check, 600)
        }
    }

    private val check = Runnable { copyLatestScreenshot() }

    private val update: Runnable = object : Runnable {
        override fun run() {
            Thread { Updater.check(applicationContext) }.start()
            handler.postDelayed(this, 6 * 60 * 60 * 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startedAt = System.currentTimeMillis() / 1000
        val type = if (Build.VERSION.SDK_INT >= 34) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, 1, notification(), type)
        contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handler.removeCallbacks(update)
        handler.post(update)
        return START_STICKY
    }

    override fun onDestroy() {
        contentResolver.unregisterContentObserver(observer)
        handler.removeCallbacks(check)
        handler.removeCallbacks(update)
        super.onDestroy()
    }

    private fun panelIntent() =
        Intent(this, PanelActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("clip", "Tempel Cepat", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(this, 0, panelIntent(), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, "clip")
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentTitle("Tempel Cepat aktif")
            .setContentText("Ketuk untuk buka panel")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private fun copyLatestScreenshot() {
        val columns = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH
        )
        try {
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, columns,
                "${MediaStore.Images.Media.DATE_ADDED} >= ?", arrayOf(startedAt.toString()),
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { c ->
                if (!c.moveToFirst()) return
                val id = c.getLong(0)
                val label = "${c.getString(1)} ${c.getString(2)}"
                if (id <= lastId || !label.contains("screenshot", ignoreCase = true)) return
                lastId = id
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                Thread {
                    val ok = Clip.copy(this, uri)
                    handler.post {
                        val text = if (ok) "Screenshot tersalin, tinggal paste" else "Gagal menyalin"
                        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
                    }
                }.start()
            }
        } catch (e: SecurityException) {
            // Izin galeri dicabut.
        }
    }
}
