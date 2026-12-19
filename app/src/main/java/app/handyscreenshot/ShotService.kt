package app.handyscreenshot

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/**
 * Accessibility service whose only job is AccessibilityService.takeScreenshot (Android 11+).
 * Unlike MediaProjection, this needs no "Start recording?" prompt on each capture.
 */
class ShotService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    fun capture() {
        // Give the gesture overlay and app-launch transition time to leave the screen.
        handler.postDelayed({ takeNow() }, CAPTURE_DELAY_MS)
    }

    private fun takeNow() {
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                val buffer = result.hardwareBuffer
                val bitmap = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                    ?.copy(Bitmap.Config.ARGB_8888, false)
                buffer.close()
                if (bitmap == null) {
                    toast("Couldn't read the screenshot")
                    return
                }
                ShotHolder.bitmap = bitmap
                startActivity(
                    Intent(this@ShotService, EditorActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            }

            override fun onFailure(errorCode: Int) {
                // ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT is 3: Android allows one capture per second.
                toast(if (errorCode == 3) "Too fast, try again in a second" else "Screenshot failed ($errorCode)")
            }
        })
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    companion object {
        const val CAPTURE_DELAY_MS = 250L

        @Volatile
        var instance: ShotService? = null
            private set
    }
}

/** Hands the captured bitmap to the editor without a slow PNG round trip. */
object ShotHolder {
    @Volatile
    var bitmap: Bitmap? = null
}
