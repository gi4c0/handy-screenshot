package app.handyscreenshot

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.concurrent.thread

class EditorActivity : ComponentActivity() {

    private lateinit var prefs: Prefs
    private lateinit var state: EditorState
    private var done = false
    private var update by mutableStateOf<Update?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bitmap = ShotHolder.bitmap
        if (bitmap == null) {
            finishAndRemoveTask()
            return
        }
        prefs = Prefs(this)
        state = EditorState(bitmap, prefs.startWithDraw)
        cleanOldFiles()
        checkForUpdate()
        enableEdgeToEdge()
        setContent {
            EditorScreen(
                state = state,
                prefs = prefs,
                onClose = ::close,
                onSave = ::save,
                onShare = ::share,
                onUpdate = update?.let { { startActivity(UpdateActivity.intent(this, it)) } },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // A new screenshot arrived while the editor was still open.
        ShotHolder.bitmap?.let { state.reset(it, prefs.startWithDraw) }
        done = false
    }

    /** Failures are ignored: being offline must not get in the way of a screenshot. */
    private fun checkForUpdate() {
        val now = System.currentTimeMillis()
        if (now - prefs.lastUpdateCheck in 0 until Updater.CHECK_INTERVAL_MS) return
        val app = applicationContext
        thread {
            val found = runCatching { Updater.check(app) }.getOrElse { return@thread }
            // While an update is waiting, keep checking so the button shows every time.
            if (found == null) prefs.lastUpdateCheck = now
            runOnUiThread { update = found }
        }
    }

    private fun result(): Bitmap = renderFinal(state.bitmap, state.crop, state.marks.toList())

    /** ✕ or back: copy to clipboard or delete, as set in Settings. */
    fun close() {
        if (done) return
        val action = prefs.closeAction
        val out = if (action == CloseAction.Clipboard) result() else null
        leave()
        if (out == null) return
        val app = applicationContext
        thread {
            val file = writeOut(out, SaveFormat.Png)
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.files", file)
            mainExecutor.execute {
                val cm = app.getSystemService(ClipboardManager::class.java)
                cm.setPrimaryClip(ClipData.newUri(app.contentResolver, "Screenshot", uri))
            }
        }
    }

    fun save() {
        if (done) return
        val out = result()
        val format = prefs.format
        leave()
        val app = applicationContext
        thread {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "Screenshot_${stamp()}.${format.ext}")
                put(MediaStore.Images.Media.MIME_TYPE, format.mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Screenshots")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = app.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            val ok = uri != null && resolver.openOutputStream(uri)?.use { compress(out, format, it) } == true
            if (uri != null) {
                if (ok) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } else {
                    resolver.delete(uri, null, null)
                }
            }
            mainExecutor.execute {
                Toast.makeText(app, if (ok) "Saved to Pictures/Screenshots" else "Couldn't save", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun share() {
        if (done) return
        done = true
        val out = result()
        val format = prefs.format
        thread {
            val file = writeOut(out, format)
            val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
            runOnUiThread {
                val send = Intent(Intent.ACTION_SEND)
                    .setType(format.mime)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = ClipData.newRawUri(null, uri)
                // The share sheet gets its own task: finishAndRemoveTask() on the editor's
                // task would otherwise close the sheet along with the editor.
                startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                leave()
            }
        }
    }

    private fun leave() {
        done = true
        ShotHolder.bitmap = null
        finishAndRemoveTask()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun writeOut(bitmap: Bitmap, format: SaveFormat): File {
        val dir = File(cacheDir, "out").apply { mkdirs() }
        val file = File(dir, "Screenshot_${stamp()}.${format.ext}")
        file.outputStream().use { compress(bitmap, format, it) }
        return file
    }

    private fun compress(bitmap: Bitmap, format: SaveFormat, out: java.io.OutputStream): Boolean =
        when (format) {
            SaveFormat.Png -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            SaveFormat.Jpg -> bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

    /** Clipboard and share copies live in the cache; drop ones older than a day. */
    private fun cleanOldFiles() {
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        File(cacheDir, "out").listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
}
