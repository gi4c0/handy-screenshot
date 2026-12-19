package app.handyscreenshot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlin.concurrent.thread

/** Asks before downloading an update, then hands it to Android's installer. */
class UpdateActivity : ComponentActivity() {
    private var busy by mutableStateOf(false)
    private var progress by mutableFloatStateOf(0f)
    private var error by mutableStateOf<String?>(null)

    private val installResult = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION ->
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let(::startActivity)
                // Android closes the app to replace it, so success usually isn't seen here.
                PackageInstaller.STATUS_SUCCESS -> finish()
                else -> {
                    busy = false
                    if (status != PackageInstaller.STATUS_FAILURE_ABORTED) {
                        error = "Couldn't install: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: status}"
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val update = Update(
            intent.getIntExtra(CODE, 0),
            intent.getStringExtra(NAME).orEmpty(),
            intent.getStringExtra(URL).orEmpty(),
        )
        val filter = IntentFilter("$packageName.INSTALL_RESULT")
        ContextCompat.registerReceiver(this, installResult, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        enableEdgeToEdge()
        setContent {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Bg)
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Update to ${update.name}?", color = Fg, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Installing closes the editor. If you have a screenshot open, go back and save or share it first.",
                    color = Muted, fontSize = 16.sp,
                )
                error?.let { Text(it, color = Fg, fontSize = 15.sp) }
                if (busy) {
                    LinearProgressIndicator(
                        progress = { progress }, modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Raised,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { start(update) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                        ) { Text("Update") }
                        TextButton(onClick = ::finish) { Text("Not now", color = Muted) }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        unregisterReceiver(installResult)
        super.onDestroy()
    }

    private fun start(update: Update) {
        busy = true
        error = null
        progress = 0f
        val app = applicationContext
        thread {
            try {
                Updater.downloadAndInstall(app, update, "$packageName.INSTALL_RESULT") { progress = it }
            } catch (e: Exception) {
                runOnUiThread {
                    busy = false
                    error = "Couldn't download the update. Check your connection and try again."
                }
            }
        }
    }

    companion object {
        private const val CODE = "code"
        private const val NAME = "name"
        private const val URL = "url"

        fun intent(context: Context, update: Update) = Intent(context, UpdateActivity::class.java)
            .putExtra(CODE, update.code)
            .putExtra(NAME, update.name)
            .putExtra(URL, update.apkUrl)
    }
}
