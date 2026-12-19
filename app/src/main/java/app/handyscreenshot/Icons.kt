package app.handyscreenshot

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The stroke icons from the design, as 24x24 vectors. */
object Icons {
    private fun icon(name: String, vararg paths: String, width: Float = 2f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            for (d in paths) addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    val Close = icon("close", "M6 6l12 12M18 6L6 18")
    val Undo = icon("undo", "M9 14L4 9l5-5", "M4 9h10a6 6 0 0 1 0 12h-3")
    // Gear from Lucide (ISC licence).
    val Settings = icon(
        "settings",
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6z",
        width = 1.8f,
    )
    val Draw = icon("draw", "M4 20l4-1L19 8l-3-3L5 16l-1 4z", "M14 7l3 3", width = 1.9f)
    val Share = icon(
        "share",
        "M18 2.5a2.5 2.5 0 1 1 0 5a2.5 2.5 0 1 1 0-5z",
        "M6 9.5a2.5 2.5 0 1 1 0 5a2.5 2.5 0 1 1 0-5z",
        "M18 16.5a2.5 2.5 0 1 1 0 5a2.5 2.5 0 1 1 0-5z",
        "M8.2 10.9l7.6-4.6M8.2 13.1l7.6 4.6",
        width = 1.9f,
    )
    val Save = icon("save", "M12 4v11M7 10l5 5 5-5M5 20h14")
    val Pen = icon("pen", "M3 17c3-6 5-6 7-2s4 4 6-1 3-6 5-6")
    val Line = icon("line", "M5 19L19 5")
    val Arrow = icon("arrow", "M5 19L19 5M10 5h9v9")
    val Text = icon("text", "M5 7V5h14v2M12 5v14M9 19h6")
    val Chevron = icon("chevron", "M9 6l6 6-6 6")
}
