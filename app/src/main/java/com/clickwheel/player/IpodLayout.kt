package com.clickwheel.player

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import kotlin.math.max
import kotlin.math.min

/**
 * Places the screen, wheel and color button.
 * - Flip 7 cover screen (almost square): screen across the top, wheel bottom-right,
 *   leaving the bottom-left free for the cameras.
 * - Tall screen (phone opened): screen on top, wheel centered underneath.
 * - Landscape: screen on the left, wheel on the right.
 */
class IpodLayout(
    context: Context,
    private val lcd: View,
    private val wheel: View,
    private val button: View,
    private val scrim: View,
    private val panel: ThemePanelView,
) : ViewGroup(context) {

    private val lcdRect = Rect()
    private val wheelRect = Rect()
    private val buttonRect = Rect()
    private val panelRect = Rect()
    private val dp = resources.displayMetrics.density

    init {
        addView(lcd)
        addView(wheel)
        addView(button)
        addView(scrim)
        addView(panel)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        computeRects(w, h)
        measureExactly(lcd, lcdRect.width(), lcdRect.height())
        measureExactly(wheel, wheelRect.width(), wheelRect.height())
        measureExactly(button, buttonRect.width(), buttonRect.height())
        measureExactly(scrim, w, h)
        measureExactly(panel, panelRect.width(), panelRect.height())
    }

    private fun measureExactly(v: View, w: Int, h: Int) {
        v.measure(
            MeasureSpec.makeMeasureSpec(max(0, w), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(max(0, h), MeasureSpec.EXACTLY),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        place(lcd, lcdRect)
        place(wheel, wheelRect)
        place(button, buttonRect)
        scrim.layout(0, 0, r - l, b - t)
        place(panel, panelRect)
        panel.pivotX = buttonRect.exactCenterX() - panelRect.left
        panel.pivotY = buttonRect.exactCenterY() - panelRect.top
    }

    private fun place(v: View, r: Rect) = v.layout(r.left, r.top, r.right, r.bottom)

    private fun computeRects(w: Int, h: Int) {
        val left = paddingLeft
        val top = paddingTop
        val cw = max(1, w - paddingLeft - paddingRight)
        val ch = max(1, h - paddingTop - paddingBottom)
        val pad = (min(cw, ch) * 0.045f).toInt()
        val btn = max((min(cw, ch) * 0.085f).toInt(), (30 * dp).toInt())

        when {
            cw > ch * 1.15f -> {
                val lcdW = (cw * 0.56f).toInt()
                val lcdH = min(ch - 2 * pad, (lcdW * 0.62f).toInt())
                val lcdTop = top + (ch - lcdH) / 2
                lcdRect.set(left + pad, lcdTop, left + lcdW, lcdTop + lcdH)
                val areaL = lcdRect.right + pad
                val areaW = left + cw - pad - areaL
                val d = max(0, min(areaW, ch - 2 * pad))
                val cx = areaL + areaW / 2
                val cy = top + ch / 2
                wheelRect.set(cx - d / 2, cy - d / 2, cx + d / 2, cy + d / 2)
                buttonRect.set(left + cw - pad - btn, top + pad, left + cw - pad, top + pad + btn)
            }
            ch < cw * 1.35f -> {
                val lcdH = (ch * 0.40f).toInt()
                lcdRect.set(left + pad, top + pad, left + cw - pad, top + pad + lcdH)
                val avail = ch - lcdH - 3 * pad
                val d = max(0, min(avail, (cw * 0.54f).toInt()))
                val right = left + cw - (cw * 0.08f).toInt()
                val bottom = top + ch - pad
                wheelRect.set(right - d, bottom - d, right, bottom)
                val bLeft = left + pad + pad / 2
                val bTop = lcdRect.bottom + pad
                buttonRect.set(bLeft, bTop, bLeft + btn, bTop + btn)
            }
            else -> {
                val lcdH = min((cw * 0.66f).toInt(), (ch * 0.42f).toInt())
                lcdRect.set(left + pad, top + pad, left + cw - pad, top + pad + lcdH)
                val areaTop = lcdRect.bottom + pad
                val areaH = top + ch - pad - areaTop
                val d = max(0, min((cw * 0.78f).toInt(), (areaH * 0.92f).toInt()))
                val cx = left + cw / 2
                val cy = areaTop + areaH / 2
                wheelRect.set(cx - d / 2, cy - d / 2, cx + d / 2, cy + d / 2)
                buttonRect.set(left + pad, areaTop, left + pad + btn, areaTop + btn)
            }
        }

        val pw = max(0, min(cw - 2 * pad, (420 * dp).toInt()))
        val ph = panel.desiredHeight(pw)
        var pTop = min(buttonRect.top, top + ch - pad - ph)
        pTop = max(pTop, top + pad)
        var pLeft = buttonRect.left
        if (pLeft + pw > left + cw - pad) pLeft = left + cw - pad - pw
        pLeft = max(pLeft, left + pad)
        panelRect.set(pLeft, pTop, pLeft + pw, pTop + ph)
    }
}
