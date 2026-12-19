package app.handyscreenshot

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class EditorState(bitmap: Bitmap, startWithDraw: Boolean) {
    var bitmap by mutableStateOf(bitmap)
        private set
    var crop by mutableStateOf(Rect(0, 0, bitmap.width, bitmap.height))
    val marks = mutableStateListOf<Mark>()
    var current by mutableStateOf<Mark?>(null)

    var tool by mutableStateOf(Tool.Arrow)
    var color by mutableIntStateOf(Palette[2].second) // red
    var toolsOpen by mutableStateOf(startWithDraw)
    var optionsOpen by mutableStateOf(false)

    /** Where a Text tap landed, while the text box is open. */
    var textAt by mutableStateOf<PointF?>(null)

    /** Text size in screenshot pixels for the pending text, so it looks 22sp at the current zoom. */
    var textSize by mutableFloatStateOf(48f)

    fun reset(newBitmap: Bitmap, startWithDraw: Boolean) {
        bitmap = newBitmap
        crop = Rect(0, 0, newBitmap.width, newBitmap.height)
        marks.clear()
        current = null
        textAt = null
        optionsOpen = false
        toolsOpen = startWithDraw
    }

    fun undo() {
        marks.removeLastOrNull()
    }
}
