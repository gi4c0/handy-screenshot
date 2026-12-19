package app.handyscreenshot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class Tool { Pen, Line, Arrow, Text }

/** An annotation, in screenshot pixel coordinates. */
sealed interface Mark {
    val color: Int

    data class Free(val points: List<PointF>, override val color: Int, val width: Float) : Mark
    data class Straight(val a: PointF, val b: PointF, override val color: Int, val width: Float, val arrow: Boolean) : Mark
    data class Label(val at: PointF, val text: String, override val color: Int, val size: Float) : Mark
}

private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
}
private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    isFakeBoldText = true
}

/** Draws marks onto an Android canvas. Used for the on-screen preview and the exported image alike. */
fun Canvas.drawMarks(marks: List<Mark>) {
    for (m in marks) when (m) {
        is Mark.Free -> {
            if (m.points.isEmpty()) continue
            stroke.color = m.color
            stroke.strokeWidth = m.width
            val p = Path()
            p.moveTo(m.points[0].x, m.points[0].y)
            if (m.points.size == 1) p.lineTo(m.points[0].x + 0.1f, m.points[0].y)
            for (i in 1 until m.points.size) {
                // Smooth with midpoints so fast strokes don't look jagged.
                val prev = m.points[i - 1]
                val cur = m.points[i]
                p.quadTo(prev.x, prev.y, (prev.x + cur.x) / 2, (prev.y + cur.y) / 2)
            }
            p.lineTo(m.points.last().x, m.points.last().y)
            drawPath(p, stroke)
        }
        is Mark.Straight -> {
            stroke.color = m.color
            stroke.strokeWidth = m.width
            drawLine(m.a.x, m.a.y, m.b.x, m.b.y, stroke)
            if (m.arrow) {
                val angle = atan2(m.b.y - m.a.y, m.b.x - m.a.x)
                val len = m.width * 4.5f
                for (side in floatArrayOf(-0.5f, 0.5f)) {
                    val a = angle + Math.PI.toFloat() + side
                    drawLine(m.b.x, m.b.y, m.b.x + len * cos(a), m.b.y + len * sin(a), stroke)
                }
            }
        }
        is Mark.Label -> {
            textPaint.textSize = m.size
            textPaint.color = m.color
            // Thin dark/light halo keeps text readable on any background.
            textPaint.setShadowLayer(m.size * 0.12f, 0f, 0f, if (isLight(m.color)) 0xAA000000.toInt() else 0xAAFFFFFF.toInt())
            var y = m.at.y
            for (line in m.text.split('\n')) {
                drawText(line, m.at.x, y, textPaint)
                y += m.size * 1.2f
            }
        }
    }
}

private fun isLight(c: Int): Boolean {
    val r = (c shr 16) and 0xFF
    val g = (c shr 8) and 0xFF
    val b = c and 0xFF
    return (r * 299 + g * 587 + b * 114) / 1000 > 140
}

/** Crops the screenshot and burns the marks into it. */
fun renderFinal(src: Bitmap, crop: Rect, marks: List<Mark>): Bitmap {
    val out = Bitmap.createBitmap(crop.width(), crop.height(), Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.translate(-crop.left.toFloat(), -crop.top.toFloat())
    c.drawBitmap(src, 0f, 0f, null)
    c.drawMarks(marks)
    return out
}
