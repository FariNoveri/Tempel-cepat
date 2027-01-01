package id.tempelcepat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {
    private val imagePermission =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private val ask =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        fun button(title: String, action: () -> Unit) = layout.addView(Button(this).apply {
            text = title
            setOnClickListener { action() }
        })

        button("1. Izinkan galeri & notifikasi") {
            val list = mutableListOf(imagePermission)
            if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
            ask.launch(list.toTypedArray())
        }
        button("2. Izinkan update otomatis") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName")
                )
            )
        }
        button("3. Nyalakan") {
            if (checkSelfPermission(imagePermission) == PackageManager.PERMISSION_GRANTED) {
                getSharedPreferences("app", MODE_PRIVATE).edit().putBoolean("on", true).apply()
                startForegroundService(Intent(this, ClipService::class.java))
            } else {
                Toast.makeText(this, "Jalankan langkah 1 dulu (pilih Izinkan semua)", Toast.LENGTH_LONG).show()
            }
        }
        button("Matikan") {
            getSharedPreferences("app", MODE_PRIVATE).edit().putBoolean("on", false).apply()
            stopService(Intent(this, ClipService::class.java))
        }
        button("Cek update sekarang") {
            Toast.makeText(this, "Mengecek...", Toast.LENGTH_SHORT).show()
            val app = applicationContext
            Thread {
                val message = Updater.check(app)
                runOnUiThread { Toast.makeText(app, message, Toast.LENGTH_LONG).show() }
            }.start()
        }
        setContentView(layout)
    }
}
