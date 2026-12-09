package com.clickwheel.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** The iPod Classic style screen: title bar, album art, song info and progress bar. */
class LcdView(context: Context) : View(context) {

    var title = ""
    var artist = ""
    var album = ""
    var source = ""
    var art: Bitmap? = null
    var positionMs = 0L
    var durationMs = 0L
    var playing = false
    var hasMedia = false
    var needsAccess = false
    var accent = 0xFF6F9BD1.toInt()
    var battery = -1

    /** 0..1 while the volume bar should show instead of the progress bar, otherwise negative. */
    var volumeLevel = -1f

    private val dp = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val frame = RectF()
    private val tmp = RectF()
    private val src = Rect()
    private val clip = Path()
    private val shape = Path()
    private var barShader: Shader? = null
    private var barShaderHeight = -1f

    init {
        contentDescription = "Now playing screen"
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val border = max(2f, h * 0.011f)
        val radius = h * 0.035f
        frame.set(border / 2, border / 2, w - border / 2, h - border / 2)

        fill.shader = null
        fill.color = LCD_BG
        canvas.drawRoundRect(frame, radius, radius, fill)

        canvas.save()
        clip.reset()
        clip.addRoundRect(frame, radius, radius, Path.Direction.CW)
        canvas.clipPath(clip)

        val barH = h * 0.14f
        drawTitleBar(canvas, w, barH)

        val pad = h * 0.055f
        when {
            needsAccess -> drawMessage(canvas, w, h, barH, "Welcome", "Press the center button", "to allow music access")
            !hasMedia -> drawMessage(canvas, w, h, barH, "Nothing playing", "Start music in any app", "and it will show up here")
            else -> drawNowPlaying(canvas, w, h, barH, pad)
        }
        canvas.restore()

        line.color = FRAME
        line.strokeWidth = border
        canvas.drawRoundRect(frame, radius, radius, line)
    }

    private fun drawTitleBar(c: Canvas, w: Float, barH: Float) {
        if (barShaderHeight != barH) {
            barShader = LinearGradient(0f, 0f, 0f, barH, BAR_TOP, BAR_BOTTOM, Shader.TileMode.CLAMP)
            barShaderHeight = barH
        }
        fill.shader = barShader
        c.drawRect(0f, 0f, w, barH, fill)
        fill.shader = null
        fill.color = BAR_LINE
        c.drawRect(0f, barH - max(1f, dp * 0.8f), w, barH, fill)

        text.typeface = Typeface.DEFAULT_BOLD
        text.textSize = barH * 0.55f
        text.color = TEXT_MAIN
        text.textAlign = Paint.Align.CENTER
        c.drawText("Now Playing", w / 2, baselineFor(barH / 2), text)
        text.textAlign = Paint.Align.LEFT

        if (hasMedia && !needsAccess) {
            val unit = barH * 0.22f
            val left = barH * 0.45f
            val mid = barH / 2
            fill.color = TEXT_MAIN
            if (playing) {
                shape.reset()
                shape.moveTo(left, mid - unit)
                shape.lineTo(left + unit * 1.6f, mid)
                shape.lineTo(left, mid + unit)
                shape.close()
                c.drawPath(shape, fill)
            } else {
                val bw = unit * 0.55f
                c.drawRect(left, mid - unit, left + bw, mid + unit, fill)
                c.drawRect(left + bw * 1.9f, mid - unit, left + bw * 2.9f, mid + unit, fill)
            }
        }
        if (battery >= 0) drawBattery(c, w, barH)
    }

    private fun drawBattery(c: Canvas, w: Float, barH: Float) {
        val bh = barH * 0.42f
        val bw = bh * 2.1f
        val nub = bh * 0.18f
        val right = w - barH * 0.45f
        val left = right - nub - bw
        val top = barH / 2 - bh / 2

        line.color = TEXT_MAIN
        line.strokeWidth = max(1f, bh * 0.1f)
        tmp.set(left, top, left + bw, top + bh)
        c.drawRoundRect(tmp, bh * 0.15f, bh * 0.15f, line)

        fill.color = TEXT_MAIN
        c.drawRect(left + bw, barH / 2 - bh * 0.22f, left + bw + nub, barH / 2 + bh * 0.22f, fill)

        val inset = line.strokeWidth * 1.4f
        val level = battery.coerceIn(0, 100) / 100f
        fill.color = if (battery <= 20) BATTERY_LOW else BATTERY_OK
        c.drawRect(left + inset, top + inset, left + inset + (bw - 2 * inset) * level, top + bh - inset, fill)
    }

    private fun drawMessage(c: Canvas, w: Float, h: Float, top: Float, head: String, l1: String, l2: String) {
        val mid = top + (h - top) / 2
        text.textAlign = Paint.Align.CENTER
        text.typeface = Typeface.DEFAULT_BOLD
        text.textSize = h * 0.09f
        text.color = TEXT_MAIN
        c.drawText(head, w / 2, mid - h * 0.06f, text)
        text.typeface = Typeface.DEFAULT
        text.textSize = h * 0.065f
        text.color = TEXT_SUB
        c.drawText(l1, w / 2, mid + h * 0.06f, text)
        c.drawText(l2, w / 2, mid + h * 0.145f, text)
        text.textAlign = Paint.Align.LEFT
    }

    private fun drawNowPlaying(c: Canvas, w: Float, h: Float, barH: Float, pad: Float) {
        val bottomRowH = h * 0.21f
        val top = barH + pad
        val bottom = h - bottomRowH - pad * 0.3f
        val artSize = max(0f, min(bottom - top, w * 0.36f))
        val artLeft = pad
        val artTop = top + (bottom - top - artSize) / 2
        tmp.set(artLeft, artTop, artLeft + artSize, artTop + artSize)
        drawArt(c, tmp)

        val tx = artLeft + artSize + pad * 0.9f
        val avail = w - tx - pad
        val titleSize = h * 0.085f
        val artistSize = h * 0.067f
        val albumSize = h * 0.06f
        val sourceSize = h * 0.052f
        val gap = h * 0.022f
        val block = titleSize + artistSize + albumSize + sourceSize + gap * 3.6f
        var y = artTop + (artSize - block) / 2

        y = drawTextLine(c, title.ifBlank { "Unknown song" }, tx, y, avail, titleSize, true, TEXT_MAIN) + gap
        y = drawTextLine(c, artist, tx, y, avail, artistSize, false, TEXT_MAIN2) + gap
        y = drawTextLine(c, album, tx, y, avail, albumSize, false, TEXT_SUB) + gap * 1.6f
        drawTextLine(c, source, tx, y, avail, sourceSize, false, TEXT_FAINT)

        drawBottomRow(c, w, h, bottomRowH, pad)
    }

    private fun drawTextLine(
        c: Canvas, s: String, x: Float, top: Float, avail: Float,
        size: Float, bold: Boolean, color: Int,
    ): Float {
        text.textSize = size
        text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        text.color = color
        text.textAlign = Paint.Align.LEFT
        if (s.isNotEmpty() && avail > 0f) {
            val shown = TextUtils.ellipsize(s, text, avail, TextUtils.TruncateAt.END).toString()
            c.drawText(shown, x, top - text.ascent(), text)
        }
        return top + size
    }

    private fun drawArt(c: Canvas, r: RectF) {
        if (r.width() <= 0f) return
        val corner = r.width() * 0.04f
        val b = art
        if (b != null && !b.isRecycled && b.width > 0 && b.height > 0) {
            val side = min(b.width, b.height)
            val sx = (b.width - side) / 2
            val sy = (b.height - side) / 2
            src.set(sx, sy, sx + side, sy + side)
            c.save()
            shape.reset()
            shape.addRoundRect(r, corner, corner, Path.Direction.CW)
            c.clipPath(shape)
            c.drawBitmap(b, src, r, bitmapPaint)
            c.restore()
        } else {
            fill.color = accent
            c.drawRoundRect(r, corner, corner, fill)
            text.textAlign = Paint.Align.CENTER
            text.typeface = Typeface.DEFAULT_BOLD
            text.textSize = r.height() * 0.45f
            text.color = NOTE_COLOR
            c.drawText("♫", r.centerX(), r.centerY() - (text.descent() + text.ascent()) / 2, text)
            text.textAlign = Paint.Align.LEFT
        }
        line.color = ART_EDGE
        line.strokeWidth = max(1f, dp * 0.6f)
        c.drawRoundRect(r, corner, corner, line)
    }

    private fun drawBottomRow(c: Canvas, w: Float, h: Float, rowH: Float, pad: Float) {
        val barTop = h - rowH
        val barH = h * 0.042f
        val left = pad
        val right = w - pad
        val vol = volumeLevel
        var barLeft = left

        if (vol >= 0f) {
            val s = barH * 1.3f
            val cy = barTop + barH / 2
            fill.color = TEXT_MAIN
            shape.reset()
            shape.moveTo(left, cy - s * 0.3f)
            shape.lineTo(left + s * 0.35f, cy - s * 0.3f)
            shape.lineTo(left + s * 0.8f, cy - s * 0.65f)
            shape.lineTo(left + s * 0.8f, cy + s * 0.65f)
            shape.lineTo(left + s * 0.35f, cy + s * 0.3f)
            shape.lineTo(left, cy + s * 0.3f)
            shape.close()
            c.drawPath(shape, fill)
            barLeft = left + s * 1.3f
        }

        tmp.set(barLeft, barTop, right, barTop + barH)
        val r = barH / 2
        fill.color = BAR_EMPTY
        c.drawRoundRect(tmp, r, r, fill)

        val fraction = when {
            vol >= 0f -> vol.coerceIn(0f, 1f)
            durationMs > 0 -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
            else -> 0f
        }
        if (fraction > 0f) {
            c.save()
            shape.reset()
            shape.addRoundRect(tmp, r, r, Path.Direction.CW)
            c.clipPath(shape)
            fill.color = accent
            c.drawRect(tmp.left, tmp.top, tmp.left + tmp.width() * fraction, tmp.bottom, fill)
            c.restore()
        }
        line.color = BAR_FRAME
        line.strokeWidth = max(1f, dp * 0.8f)
        c.drawRoundRect(tmp, r, r, line)

        text.typeface = Typeface.DEFAULT
        text.textSize = h * 0.058f
        text.color = TEXT_SUB
        val ty = barTop + barH + h * 0.02f - text.ascent()
        if (vol >= 0f) {
            text.textAlign = Paint.Align.CENTER
            c.drawText("Volume", w / 2, ty, text)
        } else {
            text.textAlign = Paint.Align.LEFT
            c.drawText(formatTime(positionMs), left, ty, text)
            if (durationMs > 0) {
                text.textAlign = Paint.Align.RIGHT
                c.drawText("-" + formatTime(max(0L, durationMs - positionMs)), right, ty, text)
            }
        }
        text.textAlign = Paint.Align.LEFT
    }

    private fun baselineFor(centerY: Float) = centerY - (text.descent() + text.ascent()) / 2

    private fun formatTime(ms: Long): String {
        val total = max(0L, ms) / 1000
        val hours = total / 3600
        val minutes = (total % 3600) / 60
        val seconds = total % 60
        return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        else String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    private companion object {
        val LCD_BG = 0xFFF7F8F9.toInt()
        val FRAME = 0xFF9A9C9F.toInt()
        val BAR_TOP = 0xFFFDFDFD.toInt()
        val BAR_BOTTOM = 0xFFD9DDE2.toInt()
        val BAR_LINE = 0xFFA9ADB2.toInt()
        val BAR_EMPTY = 0xFFFFFFFF.toInt()
        val BAR_FRAME = 0xFF8D9196.toInt()
        val TEXT_MAIN = 0xFF111111.toInt()
        val TEXT_MAIN2 = 0xFF444444.toInt()
        val TEXT_SUB = 0xFF666666.toInt()
        val TEXT_FAINT = 0xFF8A8A8A.toInt()
        val BATTERY_OK = 0xFF63B33E.toInt()
        val BATTERY_LOW = 0xFFE24B4A.toInt()
        val NOTE_COLOR = 0xCCFFFFFF.toInt()
        val ART_EDGE = 0x33000000
    }
}
