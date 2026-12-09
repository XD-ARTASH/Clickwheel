package com.clickwheel.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The small round button with three colored dots that opens the color panel. */
class ThemeButton(context: Context) : View(context) {

    var skin: IpodTheme = Themes.all[0]
        set(value) {
            field = value
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotColors = intArrayOf(0xFFE24B4A.toInt(), 0xFF378ADD.toInt(), 0xFFEF9F27.toInt())

    init {
        isClickable = true
        contentDescription = "Change colors"
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val edge = max(1f, resources.displayMetrics.density)
        val r = min(width, height) / 2f - edge
        if (r <= 0f) return
        val cx = width / 2f
        val cy = height / 2f

        paint.style = Paint.Style.FILL
        paint.color = skin.wheel
        canvas.drawCircle(cx, cy, r, paint)
        if (isPressed) {
            paint.color = 0x1F000000
            canvas.drawCircle(cx, cy, r, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = edge
        paint.color = skin.wheelEdge
        canvas.drawCircle(cx, cy, r, paint)

        paint.style = Paint.Style.FILL
        val dot = r * 0.2f
        val orbit = r * 0.34f
        for (i in dotColors.indices) {
            val a = Math.toRadians(-90.0 + i * 120.0)
            paint.color = dotColors[i]
            canvas.drawCircle(cx + orbit * cos(a).toFloat(), cy + orbit * sin(a).toFloat(), dot, paint)
        }
    }
}
