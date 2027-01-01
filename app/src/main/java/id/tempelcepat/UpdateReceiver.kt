package id.tempelcepat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Setelah update terpasang, nyalakan lagi kalau sebelumnya aktif.
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (context.getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean("on", false)) {
                context.startForegroundService(Intent(context, ClipService::class.java))
            }
            return
        }
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                val manager = context.getSystemService(NotificationManager::class.java)
                manager.createNotificationChannel(
                    NotificationChannel("update", "Update", NotificationManager.IMPORTANCE_DEFAULT)
                )
                val tap = PendingIntent.getActivity(
                    context, 0, confirm,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                manager.notify(
                    2, Notification.Builder(context, "update")
                        .setSmallIcon(android.R.drawable.stat_sys_download_done)
                        .setContentTitle("Update Tempel Cepat siap")
                        .setContentText("Ketuk untuk memasang")
                        .setContentIntent(tap)
                        .setAutoCancel(true)
                        .build()
                )
            }
            else -> Toast.makeText(context, "Update gagal dipasang", Toast.LENGTH_LONG).show()
        }
    }
}
