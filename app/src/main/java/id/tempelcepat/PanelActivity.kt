package id.tempelcepat

import android.content.ContentUris
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Size
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.util.concurrent.Executors

class PanelActivity : ComponentActivity() {
    private val worker = Executors.newFixedThreadPool(3)
    private lateinit var fileList: LinearLayout

    private val prefs by lazy { getSharedPreferences("pins", MODE_PRIVATE) }

    private val pickFiles =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            uris.forEach {
                contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            savePins(pins() + uris.map { it.toString() })
            showFiles()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density
        val pad = (12 * dp).toInt()

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(32, 32, 32))
            setPadding(pad, pad, pad, pad)
            isClickable = true
        }
        sheet.addView(label("Papan klip: ketuk untuk copy", 18f))
        sheet.addView(Button(this).apply {
            text = "+ Tambah file"
            setOnClickListener { pickFiles.launch(arrayOf("*/*")) }
        })

        fileList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sheet.addView(
            ScrollView(this).apply { addView(fileList) },
            LinearLayout.LayoutParams(-1, (110 * dp).toInt())
        )

        val images = recentImages()
        val grid = GridView(this).apply {
            numColumns = 3
            horizontalSpacing = (4 * dp).toInt()
            verticalSpacing = (4 * dp).toInt()
            adapter = ImageAdapter(images, (110 * dp).toInt())
            setOnItemClickListener { _, _, position, _ -> copyAndClose(images[position]) }
        }
        sheet.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            setBackgroundColor(Color.argb(90, 0, 0, 0))
            setOnClickListener { finish() }
        }
        val height = (resources.displayMetrics.heightPixels * 0.65).toInt()
        root.addView(sheet, LinearLayout.LayoutParams(-1, height))
        setContentView(root)
        showFiles()
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }

    private fun label(value: String, size: Float) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(Color.WHITE)
        val p = (8 * resources.displayMetrics.density).toInt()
        setPadding(p, p, p, p)
    }

    private fun pins(): Set<String> = prefs.getStringSet("uris", emptySet())!!.toSet()

    private fun savePins(value: Set<String>) = prefs.edit().putStringSet("uris", value).apply()

    private fun showFiles() {
        fileList.removeAllViews()
        pins().forEach { value ->
            val uri = Uri.parse(value)
            fileList.addView(label("📄 " + Clip.nameOf(this, uri), 15f).apply {
                setOnClickListener { copyAndClose(uri) }
                setOnLongClickListener {
                    savePins(pins() - value)
                    showFiles()
                    true
                }
            })
        }
    }

    private fun copyAndClose(uri: Uri) {
        val app = applicationContext
        val name = Clip.nameOf(app, uri)
        // Thread sendiri, tidak antre di belakang thumbnail.
        Thread {
            val ok = Clip.copy(app, uri)
            runOnUiThread {
                val text = if (ok) "Tersalin: $name" else "Gagal menyalin: $name"
                Toast.makeText(app, text, Toast.LENGTH_SHORT).show()
                finish()
            }
        }.start()
    }

    private fun recentImages(): List<Uri> {
        val result = mutableListOf<Uri>()
        try {
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID), null, null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { c ->
                while (result.size < 60 && c.moveToNext()) {
                    result += ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0)
                    )
                }
            }
        } catch (e: SecurityException) {
            Toast.makeText(this, "Izinkan akses galeri dulu", Toast.LENGTH_LONG).show()
        }
        return result
    }

    private inner class ImageAdapter(val items: List<Uri>, val side: Int) : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView as? ImageView ?: ImageView(this@PanelActivity).apply {
                layoutParams = AbsListView.LayoutParams(-1, side)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            val uri = items[position]
            view.tag = uri
            view.setImageDrawable(null)
            worker.execute {
                val bitmap = try {
                    contentResolver.loadThumbnail(uri, Size(side, side), null)
                } catch (e: Exception) {
                    null
                }
                view.post { if (view.tag == uri) view.setImageBitmap(bitmap) }
            }
            return view
        }
    }
}
