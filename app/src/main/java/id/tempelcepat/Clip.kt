package id.tempelcepat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File

object Clip {
    /** Salin isi uri ke cache (supaya app lain boleh membacanya), lalu taruh di clipboard. */
    fun copy(context: Context, source: Uri): Boolean = try {
        val root = File(context.cacheDir, "clips")
        val dir = File(root, System.currentTimeMillis().toString()).apply { mkdirs() }
        val target = File(dir, nameOf(context, source).replace('/', '_'))
        context.contentResolver.openInputStream(source)!!.use { input ->
            target.outputStream().use { input.copyTo(it) }
        }
        val shared = FileProvider.getUriForFile(context, "${context.packageName}.files", target)
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newUri(context.contentResolver, target.name, shared))
        // Simpan 20 salinan terakhir saja.
        root.listFiles()?.sortedByDescending { it.name }?.drop(20)?.forEach { it.deleteRecursively() }
        true
    } catch (e: Exception) {
        false
    }

    fun nameOf(context: Context, uri: Uri): String = try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "file"
    } catch (e: Exception) {
        "file"
    }
}
