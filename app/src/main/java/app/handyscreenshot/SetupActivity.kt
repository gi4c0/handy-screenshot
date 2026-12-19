package app.handyscreenshot

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Shown when the capture service isn't on yet. */
class SetupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var enabled by remember { mutableStateOf(ShotService.instance != null) }
            LifecycleResumeEffect(Unit) {
                enabled = ShotService.instance != null
                onPauseOrDispose { }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Bg)
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Handy Screenshot", color = Fg, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                if (enabled) {
                    Text(
                        "All set. Open the app from your One Hand Operation+ gesture and it takes a screenshot straight away.",
                        color = Fg, fontSize = 16.sp
                    )
                } else {
                    Text("One-time setup, so opening the app can take a screenshot:", color = Fg, fontSize = 16.sp)
                    Step("1", "Open App info, tap ⋮ in the top corner, then Allow restricted settings. Android needs this for apps not installed from the Play Store.")
                    SetupButton("Open App info") {
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                        )
                    }
                    Step("2", "In Accessibility › Installed apps, turn on Handy Screenshot capture.")
                    SetupButton("Open Accessibility settings") {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                    Step("3", "In One Hand Operation+, set a gesture to Open app › Handy Screenshot.")
                }
            }
        }
    }
}

@Composable
private fun Step(n: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(n, color = Accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(text, color = Muted, fontSize = 15.sp)
    }
}

@Composable
private fun SetupButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)
    ) { Text(label) }
}
