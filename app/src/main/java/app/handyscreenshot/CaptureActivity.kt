package app.handyscreenshot

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Started by One Hand Operation+ ("Open app") or the launcher icon.
 * Uses Theme.NoDisplay, so it never draws: the app you were in stays on screen
 * and the accessibility service captures it.
 */
class CaptureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val service = ShotService.instance
        if (service != null) {
            service.capture()
        } else {
            startActivity(Intent(this, SetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
        // NoDisplay activities must finish before onResume; also skip the exit animation.
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
