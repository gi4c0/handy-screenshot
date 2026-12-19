package app.handyscreenshot

import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

@Composable
fun EditorScreen(
    state: EditorState,
    prefs: Prefs,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onUpdate: (() -> Unit)?,
) {
    var closeAction by remember { mutableStateOf(prefs.closeAction) }

    BackHandler {
        if (state.optionsOpen) state.optionsOpen = false else onClose()
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .safeDrawingPadding()
    ) {
        // Landscape: buttons move to a rail on the right. Cover screen: tools panel stacks in two rows.
        val rail = maxWidth > maxHeight
        val compact = min(maxWidth.value, maxHeight.value) < 600f

        if (rail) {
            Row(Modifier.fillMaxSize()) {
                Stage(state, closeAction, onClose, onUpdate, Modifier.weight(1f).fillMaxHeight())
                if (state.toolsOpen) {
                    ToolsPanel(state, Layout.Column, Modifier.align(Alignment.CenterVertically).padding(end = 4.dp))
                }
                ActionBar(state, vertical = true, compact = false, onSave = onSave, onShare = onShare)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Stage(state, closeAction, onClose, onUpdate, Modifier.weight(1f).fillMaxWidth())
                if (state.toolsOpen) {
                    ToolsPanel(
                        state,
                        if (compact) Layout.TwoRows else Layout.Row,
                        Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                ActionBar(state, vertical = false, compact = compact, onSave = onSave, onShare = onShare)
            }
        }

        if (state.optionsOpen) {
            SettingsSheet(prefs, closeAction, { closeAction = it; prefs.closeAction = it }) { state.optionsOpen = false }
        }
    }

    state.textAt?.let { at -> TextDialog(state, at) }
}

/* ---------- Screenshot, crop handles and drawing ---------- */

private class Fit(val scale: Float, val ox: Float, val oy: Float) {
    fun toImage(p: Offset) = PointF((p.x - ox) / scale, (p.y - oy) / scale)
    fun toScreen(x: Int, y: Int) = Offset(ox + x * scale, oy + y * scale)
}

/** Fits the screenshot inside the stage, leaving room on top for ✕ and undo. */
private fun fit(size: IntSize, imgW: Int, imgH: Int, d: Density): Fit = with(d) {
    val top = 64.dp.toPx()
    val side = 24.dp.toPx()
    val bottom = 16.dp.toPx()
    val w = size.width - 2 * side
    val h = size.height - top - bottom
    val s = min(w / imgW, h / imgH)
    Fit(s, side + (w - imgW * s) / 2, top + (h - imgH * s) / 2)
}

/** Which crop edges a handle moves: -1 = left/top, 1 = right/bottom, 0 = neither. */
private data class Handle(val hx: Int, val hy: Int)

private val handles = listOf(
    Handle(-1, -1), Handle(1, -1), Handle(-1, 1), Handle(1, 1),
    Handle(0, -1), Handle(0, 1), Handle(-1, 0), Handle(1, 0),
)

private fun handlePoint(h: Handle, c: Rect, f: Fit): Offset {
    val x = when (h.hx) { -1 -> c.left; 1 -> c.right; else -> (c.left + c.right) / 2 }
    val y = when (h.hy) { -1 -> c.top; 1 -> c.bottom; else -> (c.top + c.bottom) / 2 }
    return f.toScreen(x, y)
}

@Composable
private fun Stage(state: EditorState, closeAction: CloseAction, onClose: () -> Unit, onUpdate: (() -> Unit)?, modifier: Modifier) {
    val bitmapPaint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(state.bitmap) { editGestures(state) }
        ) {
            val bmp = state.bitmap
            val f = fit(IntSize(size.width.toInt(), size.height.toInt()), bmp.width, bmp.height, this)
            val all = state.marks.toList() + listOfNotNull(state.current)
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                n.save()
                n.translate(f.ox, f.oy)
                n.scale(f.scale, f.scale)
                n.drawBitmap(bmp, 0f, 0f, bitmapPaint)
                n.drawMarks(all)
                n.restore()
            }
            drawCrop(state.crop, f, bmp.width, bmp.height)
        }

        RoundIconButton(Icons.Close, "Close. ${closeHint(closeAction)}", onClose, Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 10.dp))
        Text(
            closeHint(closeAction),
            color = Faint,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp),
        )
        if (state.toolsOpen && state.marks.isNotEmpty()) {
            RoundIconButton(Icons.Undo, "Undo", state::undo, Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 10.dp))
        } else if (onUpdate != null) {
            TextButton(onUpdate, Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 8.dp)) {
                Text("Update", color = Accent, fontSize = 14.sp)
            }
        }
    }
}

private fun closeHint(a: CloseAction) = if (a == CloseAction.Clipboard) "Close = copy to clipboard" else "Close = delete"

private fun DrawScope.drawCrop(c: Rect, f: Fit, w: Int, h: Int) {
    val dim = Color.Black.copy(alpha = 0.55f)
    val img = f.toScreen(0, 0)
    val imgEnd = f.toScreen(w, h)
    val tl = f.toScreen(c.left, c.top)
    val br = f.toScreen(c.right, c.bottom)
    // Darken what will be cut off.
    drawRect(dim, img, Size(imgEnd.x - img.x, tl.y - img.y))
    drawRect(dim, Offset(img.x, br.y), Size(imgEnd.x - img.x, imgEnd.y - br.y))
    drawRect(dim, Offset(img.x, tl.y), Size(tl.x - img.x, br.y - tl.y))
    drawRect(dim, Offset(br.x, tl.y), Size(imgEnd.x - br.x, br.y - tl.y))
    drawRect(Color.White.copy(alpha = 0.7f), tl, Size(br.x - tl.x, br.y - tl.y), style = Stroke(1.dp.toPx()))

    val t = 4.dp.toPx()
    val len = 22.dp.toPx()
    val bar = 14.dp.toPx()
    for (hd in handles) {
        val p = handlePoint(hd, c, f)
        if (hd.hx != 0 && hd.hy != 0) {
            // Corner bracket pointing inwards.
            val dx = -hd.hx * len
            val dy = -hd.hy * len
            drawLine(Color.White, p, Offset(p.x + dx, p.y), t)
            drawLine(Color.White, p, Offset(p.x, p.y + dy), t)
        } else if (hd.hx == 0) {
            drawLine(Color.White, Offset(p.x - bar, p.y), Offset(p.x + bar, p.y), t)
        } else {
            drawLine(Color.White, Offset(p.x, p.y - bar), Offset(p.x, p.y + bar), t)
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.editGestures(state: EditorState) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val bmp = state.bitmap
        val f = fit(size, bmp.width, bmp.height, this)
        val hitRadius = 32.dp.toPx()
        val handle = handles
            .map { it to (handlePoint(it, state.crop, f) - down.position).getDistance() }
            .filter { it.second < hitRadius }
            .minByOrNull { it.second }?.first

        val clamp = { p: PointF -> PointF(p.x.coerceIn(0f, bmp.width.toFloat()), p.y.coerceIn(0f, bmp.height.toFloat())) }
        val start = clamp(f.toImage(down.position))
        // Stroke width and text size look the same on screen whatever the zoom.
        val strokeW = 4.dp.toPx() / f.scale
        val textSize = 22.sp.toPx() / f.scale

        when {
            handle != null -> {
                down.consume()
                track(down.id) { pos ->
                    val p = clamp(f.toImage(pos))
                    val minSize = 48.dp.toPx() / f.scale
                    val c = Rect(state.crop)
                    when (handle.hx) {
                        -1 -> c.left = min(p.x, c.right - minSize).toInt()
                        1 -> c.right = max(p.x, c.left + minSize).toInt()
                    }
                    when (handle.hy) {
                        -1 -> c.top = min(p.y, c.bottom - minSize).toInt()
                        1 -> c.bottom = max(p.y, c.top + minSize).toInt()
                    }
                    state.crop = c
                }
            }
            !state.toolsOpen -> Unit
            state.tool == Tool.Text -> {
                var moved = false
                track(down.id) { pos -> if ((pos - down.position).getDistance() > viewConfiguration.touchSlop) moved = true }
                if (!moved) {
                    state.textSize = textSize
                    state.textAt = PointF(start.x, start.y + textSize / 2)
                }
                state.current = null
            }
            state.tool == Tool.Pen -> {
                down.consume()
                val points = mutableListOf(start)
                state.current = Mark.Free(points.toList(), state.color, strokeW)
                track(down.id) { pos ->
                    points += clamp(f.toImage(pos))
                    state.current = Mark.Free(points.toList(), state.color, strokeW)
                }
                state.current?.let { state.marks += it }
                state.current = null
            }
            else -> {
                down.consume()
                val arrow = state.tool == Tool.Arrow
                var end = start
                track(down.id) { pos ->
                    end = clamp(f.toImage(pos))
                    state.current = Mark.Straight(start, end, state.color, strokeW, arrow)
                }
                if (hypot(end.x - start.x, end.y - start.y) * f.scale > 8.dp.toPx()) {
                    state.marks += Mark.Straight(start, end, state.color, strokeW, arrow)
                }
                state.current = null
            }
        }
    }
}

/** Follows one finger until it lifts, calling [onMove] with each new position. */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.track(
    id: androidx.compose.ui.input.pointer.PointerId,
    onMove: (Offset) -> Unit,
) {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == id } ?: return
        if (!change.pressed) return
        if (change.position != change.previousPosition) {
            onMove(change.position)
            change.consume()
        }
    }
}

/* ---------- Draw panel ---------- */

private enum class Layout { Row, TwoRows, Column }

@Composable
private fun ToolsPanel(state: EditorState, layout: Layout, modifier: Modifier) {
    val tools = @Composable {
        ToolButton(Icons.Pen, "Pen", state.tool == Tool.Pen) { state.tool = Tool.Pen }
        ToolButton(Icons.Line, "Straight line", state.tool == Tool.Line) { state.tool = Tool.Line }
        ToolButton(Icons.Arrow, "Arrow", state.tool == Tool.Arrow) { state.tool = Tool.Arrow }
        ToolButton(Icons.Text, "Text", state.tool == Tool.Text) { state.tool = Tool.Text }
    }
    val swatch = @Composable { entry: Pair<String, Int> ->
        Swatch(entry.first, Color(entry.second), state.color == entry.second) { state.color = entry.second }
    }
    val gap = Arrangement.spacedBy(4.dp)
    Box(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Panel)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        when (layout) {
            Layout.Row -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = gap) { tools() }
                Row(horizontalArrangement = gap) { Palette.forEach { swatch(it) } }
            }
            Layout.TwoRows -> Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = gap) { tools() }
                Row(horizontalArrangement = gap) { Palette.forEach { swatch(it) } }
            }
            Layout.Column -> Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(verticalArrangement = gap) { tools() }
                Column(verticalArrangement = gap) {
                    Palette.chunked(2).forEach { pair -> Row(horizontalArrangement = gap) { pair.forEach { swatch(it) } } }
                }
            }
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFF2E3440) else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label; this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (selected) Accent else Muted, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Swatch(name: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name; this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(if (selected) 32.dp else 26.dp)
                .then(if (selected) Modifier.border(2.dp, Color.White, CircleShape).padding(4.dp) else Modifier)
                .clip(CircleShape)
                .background(color)
                .then(if (!selected) Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape) else Modifier)
        )
    }
}

/* ---------- Settings · Draw · Share · Save ---------- */

@Composable
private fun ActionBar(state: EditorState, vertical: Boolean, compact: Boolean, onSave: () -> Unit, onShare: () -> Unit) {
    val buttons = @Composable {
        ActionButton(Icons.Settings, "Settings", state.optionsOpen) { state.optionsOpen = !state.optionsOpen }
        ActionButton(Icons.Draw, "Draw", state.toolsOpen) { state.toolsOpen = !state.toolsOpen }
        ActionButton(Icons.Share, "Share", false, onClick = onShare)
        ActionButton(Icons.Save, "Save", false, primary = true, onClick = onSave)
    }
    if (vertical) {
        Column(
            Modifier.fillMaxHeight().padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { buttons() }
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = if (compact) 12.dp else 24.dp, end = if (compact) 12.dp else 24.dp, top = 8.dp, bottom = if (compact) 16.dp else 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) { buttons() }
    }
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, active: Boolean, primary: Boolean = false, onClick: () -> Unit) {
    val bg = when {
        primary -> Accent
        active -> Raised
        else -> Color.Transparent
    }
    val fg = when {
        primary -> Bg
        active -> Accent
        else -> Muted
    }
    Column(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = if (primary) 72.dp else 64.dp)
            .height(60.dp)
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Panel)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Fg, modifier = Modifier.size(20.dp))
    }
}

/* ---------- Settings sheet ---------- */

@Composable
private fun SettingsSheet(prefs: Prefs, closeAction: CloseAction, setCloseAction: (CloseAction) -> Unit, dismiss: () -> Unit) {
    var format by remember { mutableStateOf(prefs.format) }
    var ready by remember { mutableStateOf(prefs.startWithDraw) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close settings", onClick = dismiss)
        )
        Column(
            Modifier
                .padding(12.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Panel)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(CircleShape).background(Color(0xFF4A4F5A)))
            Text("Settings", color = Fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("When I close without saving", color = Color(0xFFB4B8C1), fontSize = 13.sp)
                Segmented(
                    listOf("Copy to clipboard", "Delete"),
                    if (closeAction == CloseAction.Clipboard) 0 else 1,
                    Modifier.fillMaxWidth(),
                ) { setCloseAction(if (it == 0) CloseAction.Clipboard else CloseAction.Delete) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Save as", color = Fg, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Segmented(listOf("PNG", "JPG"), format.ordinal, Modifier.width(150.dp)) {
                    format = SaveFormat.entries[it]
                    prefs.format = format
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("Save to", color = Fg, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("Pictures/Screenshots", color = Color(0xFFB4B8C1), fontSize = 14.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Open with Draw tools ready", color = Fg, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = ready,
                    onCheckedChange = { ready = it; prefs.startWithDraw = it },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Accent,
                        checkedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFF3A3F4A),
                        uncheckedThumbColor = Color.White,
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(Well).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) Color(0xFF3A3F4A) else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(i) }
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) Color.White else Color(0xFFB4B8C1), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/* ---------- Text tool ---------- */

@Composable
private fun TextDialog(state: EditorState, at: PointF) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val finish = {
        if (text.isNotBlank()) state.marks += Mark.Label(at, text.trimEnd(), state.color, state.textSize)
        state.textAt = null
    }
    AlertDialog(
        onDismissRequest = { state.textAt = null },
        containerColor = Panel,
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Type text", color = Faint) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Fg,
                    unfocusedTextColor = Fg,
                    focusedBorderColor = Accent,
                    cursorColor = Accent,
                ),
            )
        },
        confirmButton = { TextButton(onClick = finish) { Text("Add", color = Accent) } },
        dismissButton = { TextButton(onClick = { state.textAt = null }) { Text("Cancel", color = Muted) } },
    )
}
