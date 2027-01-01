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
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ServiceCompat
import kotlin.math.abs

class ClipService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var startedAt = 0L
    private var lastId = -1L
    private var bubble: View? = null

    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            // Tunggu sebentar sampai file screenshot selesai ditulis.
            handler.removeCallbacks(check)
            handler.postDelayed(check, 600)
        }
    }

    private val check = Runnable { copyLatestScreenshot() }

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
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (bubble == null) showBubble()
        return START_STICKY
    }

    override fun onDestroy() {
        contentResolver.unregisterContentObserver(observer)
        handler.removeCallbacks(check)
        bubble?.let { getSystemService(WindowManager::class.java).removeView(it) }
        bubble = null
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
                if (id == lastId || !label.contains("screenshot", ignoreCase = true)) return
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

    private fun showBubble() {
        if (!Settings.canDrawOverlays(this)) return
        val windows = getSystemService(WindowManager::class.java)
        val size = (52 * resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            y = size * 5
        }
        val view = TextView(this).apply {
            text = "📋"
            textSize = 22f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(220, 0, 103, 192))
            }
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > 12 || abs(dy) > 12) moved = true
                    if (moved) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        windows.updateViewLayout(v, params)
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) startActivity(panelIntent())
            }
            true
        }
        windows.addView(view, params)
        bubble = view
    }
}
