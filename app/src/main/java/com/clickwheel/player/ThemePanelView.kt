package com.clickwheel.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import kotlin.math.ceil
import kotlin.math.max

/** The pop-out panel: a grid of color schemes plus two switches. */
class ThemePanelView(context: Context) : View(context) {

    interface Listener {
        fun onThemePicked(theme: IpodTheme)
        fun onSoundToggled(on: Boolean)
        fun onKeepAwakeToggled(on: Boolean)
        fun onPanelClose()
    }

    var listener: Listener? = null
    var selectedId: String = Themes.all[0].id
    var soundOn = true
    var keepAwake = false

    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val cols = 5
    private val rows = (Themes.all.size + cols - 1) / cols

    private class Geo(
        val pad: Float,
        val cell: Float,
        val headerH: Float,
        val gridTop: Float,
        val toggleTop: Float,
        val toggleH: Float,
        val total: Float,
    )

    init {
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = 18 * dp
        }
        elevation = 10 * dp
        isClickable = true
    }

    private fun geo(w: Float): Geo {
        val pad = w * 0.05f
        val cell = (w - 2 * pad) / cols
        val headerH = cell * 0.72f
        val gridTop = pad + headerH
        val toggleTop = gridTop + rows * cell + pad * 0.3f
        val toggleH = cell * 0.78f
        val total = toggleTop + toggleH * 2 + pad * 0.6f
        return Geo(pad, cell, headerH, gridTop, toggleTop, toggleH, total)
    }

    fun desiredHeight(width: Int): Int = if (width <= 0) 0 else ceil(geo(width.toFloat()).total).toInt()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        if (w <= 0f) return
        val g = geo(w)

        // Header: "Color  Classic white"   x
        val headerMid = g.pad + g.headerH * 0.45f
        text.textAlign = Paint.Align.LEFT
        text.typeface = Typeface.DEFAULT_BOLD
        text.textSize = g.cell * 0.25f
        text.color = DARK
        val baseline = headerMid - (text.descent() + text.ascent()) / 2
        canvas.drawText("Color", g.pad, baseline, text)
        val labelWidth = text.measureText("Color")
        text.typeface = Typeface.DEFAULT
        text.color = GREY
        canvas.drawText(Themes.byId(selectedId).name, g.pad + labelWidth + g.cell * 0.12f, baseline, text)

        val xr = g.cell * 0.12f
        val xcx = w - g.pad - xr
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(2f, dp * 2f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = GREY
        canvas.drawLine(xcx - xr, headerMid - xr, xcx + xr, headerMid + xr, paint)
        canvas.drawLine(xcx - xr, headerMid + xr, xcx + xr, headerMid - xr, paint)

        // Swatches: the body color with a little click wheel in the middle.
        Themes.all.forEachIndexed { i, t ->
            val cx = g.pad + g.cell * (i % cols + 0.5f)
            val cy = g.gridTop + g.cell * (i / cols + 0.5f)
            val r = g.cell * 0.34f
            paint.style = Paint.Style.FILL
            paint.color = t.body
            canvas.drawCircle(cx, cy, r, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1f, dp)
            paint.color = SWATCH_EDGE
            canvas.drawCircle(cx, cy, r, paint)
            paint.style = Paint.Style.FILL
            paint.color = t.wheel
            canvas.drawCircle(cx, cy, r * 0.52f, paint)
            paint.style = Paint.Style.STROKE
            paint.color = t.wheelEdge
            canvas.drawCircle(cx, cy, r * 0.52f, paint)
            paint.style = Paint.Style.FILL
            paint.color = t.center
            canvas.drawCircle(cx, cy, r * 0.19f, paint)
            if (t.id == selectedId) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(2f, dp * 2.2f)
                paint.color = DARK
                canvas.drawCircle(cx, cy, r + paint.strokeWidth * 1.6f, paint)
            }
        }

        drawToggle(canvas, g, 0, "Click sound", soundOn)
        drawToggle(canvas, g, 1, "Keep screen on", keepAwake)
    }

    private fun drawToggle(c: Canvas, g: Geo, index: Int, label: String, on: Boolean) {
        val top = g.toggleTop + index * g.toggleH
        val cy = top + g.toggleH / 2
        val w = width.toFloat()

        paint.style = Paint.Style.FILL
        paint.color = DIVIDER
        c.drawRect(g.pad, top, w - g.pad, top + max(1f, dp * 0.7f), paint)

        text.textAlign = Paint.Align.LEFT
        text.typeface = Typeface.DEFAULT
        text.textSize = g.cell * 0.22f
        text.color = DARK
        c.drawText(label, g.pad, cy - (text.descent() + text.ascent()) / 2, text)

        val th = g.toggleH * 0.42f
        val tw = th * 1.75f
        val right = w - g.pad
        rect.set(right - tw, cy - th / 2, right, cy + th / 2)
        paint.color = if (on) SWITCH_ON else SWITCH_OFF
        c.drawRoundRect(rect, th / 2, th / 2, paint)
        val knob = th / 2 - max(2f, dp * 2f)
        val kx = if (on) rect.right - th / 2 else rect.left + th / 2
        paint.color = Color.WHITE
        c.drawCircle(kx, cy, knob, paint)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked != MotionEvent.ACTION_UP) return true
        val w = width.toFloat()
        val g = geo(w)
        val x = e.x
        val y = e.y
        when {
            y < g.gridTop -> {
                if (x > w - g.pad - g.cell * 0.7f) listener?.onPanelClose()
            }
            y < g.gridTop + rows * g.cell -> {
                if (x >= g.pad) {
                    val col = ((x - g.pad) / g.cell).toInt()
                    val row = ((y - g.gridTop) / g.cell).toInt()
                    if (col in 0 until cols) {
                        Themes.all.getOrNull(row * cols + col)?.let {
                            selectedId = it.id
                            invalidate()
                            listener?.onThemePicked(it)
                        }
                    }
                }
            }
            y >= g.toggleTop && y < g.toggleTop + g.toggleH -> {
                soundOn = !soundOn
                invalidate()
                listener?.onSoundToggled(soundOn)
            }
            y >= g.toggleTop + g.toggleH && y < g.toggleTop + 2 * g.toggleH -> {
                keepAwake = !keepAwake
                invalidate()
                listener?.onKeepAwakeToggled(keepAwake)
            }
        }
        return true
    }

    private companion object {
        val DARK = 0xFF1C1C1E.toInt()
        val GREY = 0xFF8E8E93.toInt()
        val DIVIDER = 0x14000000
        val SWATCH_EDGE = 0x22000000
        val SWITCH_ON = 0xFF34C759.toInt()
        val SWITCH_OFF = 0xFFD1D1D6.toInt()
    }
}
