package com.clickwheel.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The click wheel. Tap the middle, MENU, skip back, skip forward or play/pause.
 * Spin a finger around the ring to change the volume (clockwise = louder).
 */
class ClickWheelView(context: Context) : View(context) {

    interface Listener {
        fun onMenu()
        fun onNext()
        fun onPrev()
        fun onPlayPause()
        fun onCenter()
        fun onTick(direction: Int)
    }

    private enum class Zone { NONE, CENTER, MENU, NEXT, PREV, PLAY }

    var listener: Listener? = null
    var skin: IpodTheme = Themes.all[0]
        set(value) {
            field = value
            invalidate()
        }

    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val oval = RectF()
    private var cx = 0f
    private var cy = 0f
    private var outerR = 0f
    private var innerR = 0f
    private var activeZone = Zone.NONE
    private var lastAngle = 0f
    private var accumulated = 0f
    private var scrolled = false

    init {
        contentDescription = "Click wheel"
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        cx = w / 2f
        cy = h / 2f
        outerR = min(w, h) / 2f - max(1f, dp)
        innerR = outerR * 0.37f
        oval.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
    }

    override fun onDraw(canvas: Canvas) {
        if (outerR <= 0f) return
        val edge = max(1f, dp)

        paint.style = Paint.Style.FILL
        paint.color = skin.wheel
        canvas.drawCircle(cx, cy, outerR, paint)

        val start = when (activeZone) {
            Zone.MENU -> -135f
            Zone.NEXT -> -45f
            Zone.PLAY -> 45f
            Zone.PREV -> 135f
            else -> Float.NaN
        }
        if (!start.isNaN() && !scrolled) {
            paint.color = PRESS_SHADE
            canvas.drawArc(oval, start, 90f, true, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = edge
        paint.color = skin.wheelEdge
        canvas.drawCircle(cx, cy, outerR - edge / 2, paint)

        paint.style = Paint.Style.FILL
        paint.color = skin.center
        canvas.drawCircle(cx, cy, innerR, paint)
        if (activeZone == Zone.CENTER) {
            paint.color = PRESS_SHADE
            canvas.drawCircle(cx, cy, innerR, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.color = skin.centerEdge
        canvas.drawCircle(cx, cy, innerR, paint)

        val labelR = innerR + (outerR - innerR) * 0.56f
        paint.style = Paint.Style.FILL
        paint.color = skin.label
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = outerR * 0.14f
        paint.textAlign = Paint.Align.CENTER
        paint.letterSpacing = 0.06f
        canvas.drawText("MENU", cx, cy - labelR - (paint.descent() + paint.ascent()) / 2, paint)

        val g = outerR * 0.075f
        drawPrev(canvas, cx - labelR, cy, g)
        drawNext(canvas, cx + labelR, cy, g)
        drawPlayPause(canvas, cx, cy + labelR, g)
    }

    private fun triangle(c: Canvas, x: Float, y: Float, g: Float, pointRight: Boolean) {
        path.reset()
        if (pointRight) {
            path.moveTo(x, y - g)
            path.lineTo(x + g, y)
            path.lineTo(x, y + g)
        } else {
            path.moveTo(x + g, y - g)
            path.lineTo(x, y)
            path.lineTo(x + g, y + g)
        }
        path.close()
        c.drawPath(path, paint)
    }

    private fun drawNext(c: Canvas, x: Float, y: Float, g: Float) {
        val left = x - g * 1.175f
        triangle(c, left, y, g, true)
        triangle(c, left + g, y, g, true)
        c.drawRect(left + 2.05f * g, y - g, left + 2.35f * g, y + g, paint)
    }

    private fun drawPrev(c: Canvas, x: Float, y: Float, g: Float) {
        val left = x - g * 1.175f
        c.drawRect(left, y - g, left + 0.3f * g, y + g, paint)
        triangle(c, left + 0.35f * g, y, g, false)
        triangle(c, left + 1.35f * g, y, g, false)
    }

    private fun drawPlayPause(c: Canvas, x: Float, y: Float, g: Float) {
        val left = x - g * 1.075f
        triangle(c, left, y, g, true)
        val b = left + 1.3f * g
        c.drawRect(b, y - g, b + 0.3f * g, y + g, paint)
        c.drawRect(b + 0.55f * g, y - g, b + 0.85f * g, y + g, paint)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val dx = e.x - cx
        val dy = e.y - cy
        val r = hypot(dx, dy)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (r > outerR) return false
                scrolled = false
                accumulated = 0f
                lastAngle = angleOf(dx, dy)
                activeZone = if (r <= innerR) Zone.CENTER else zoneFor(lastAngle)
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (activeZone == Zone.NONE || activeZone == Zone.CENTER) return true
                if (r < innerR * 0.6f) return true
                val a = angleOf(dx, dy)
                var d = a - lastAngle
                if (d > 180f) d -= 360f
                if (d < -180f) d += 360f
                lastAngle = a
                accumulated += d
                while (accumulated >= STEP_DEGREES) {
                    accumulated -= STEP_DEGREES
                    markScrolled()
                    listener?.onTick(1)
                }
                while (accumulated <= -STEP_DEGREES) {
                    accumulated += STEP_DEGREES
                    markScrolled()
                    listener?.onTick(-1)
                }
            }
            MotionEvent.ACTION_UP -> {
                val zone = activeZone
                activeZone = Zone.NONE
                invalidate()
                if (!scrolled) {
                    when (zone) {
                        Zone.CENTER -> listener?.onCenter()
                        Zone.MENU -> listener?.onMenu()
                        Zone.NEXT -> listener?.onNext()
                        Zone.PREV -> listener?.onPrev()
                        Zone.PLAY -> listener?.onPlayPause()
                        Zone.NONE -> Unit
                    }
                }
                scrolled = false
            }
            MotionEvent.ACTION_CANCEL -> {
                activeZone = Zone.NONE
                scrolled = false
                invalidate()
            }
        }
        return true
    }

    private fun markScrolled() {
        if (!scrolled) {
            scrolled = true
            invalidate()
        }
    }

    private fun angleOf(dx: Float, dy: Float): Float =
        Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()

    private fun zoneFor(a: Float): Zone = when {
        a >= -135f && a < -45f -> Zone.MENU
        a >= -45f && a < 45f -> Zone.NEXT
        a >= 45f && a < 135f -> Zone.PLAY
        else -> Zone.PREV
    }

    private companion object {
        const val STEP_DEGREES = 15f
        const val PRESS_SHADE = 0x1F000000
    }
}
