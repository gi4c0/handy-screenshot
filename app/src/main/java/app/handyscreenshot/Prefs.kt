package app.handyscreenshot

import android.content.Context

enum class CloseAction { Clipboard, Delete }
enum class SaveFormat(val ext: String, val mime: String) { Png("png", "image/png"), Jpg("jpg", "image/jpeg") }

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    var closeAction: CloseAction
        get() = CloseAction.valueOf(sp.getString("close", CloseAction.Clipboard.name)!!)
        set(v) = sp.edit().putString("close", v.name).apply()

    var format: SaveFormat
        get() = SaveFormat.valueOf(sp.getString("format", SaveFormat.Png.name)!!)
        set(v) = sp.edit().putString("format", v.name).apply()

    var startWithDraw: Boolean
        get() = sp.getBoolean("startDraw", false)
        set(v) = sp.edit().putBoolean("startDraw", v).apply()

    var lastUpdateCheck: Long
        get() = sp.getLong("updateCheck", 0)
        set(v) = sp.edit().putLong("updateCheck", v).apply()
}
