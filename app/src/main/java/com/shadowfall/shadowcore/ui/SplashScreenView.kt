package com.shadowfall.shadowcore.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.sin

/**
 * Animated studio splash screen. All artwork is drawn locally, so it works offline
 * and does not depend on a downloaded image or network request.
 */
class SplashScreenView(context: Context, private val onStart: (View) -> Unit) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val startNanos = System.nanoTime()
    private var started = false

    init {
        isClickable = true
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = (System.nanoTime() - startNanos) / 1_000_000_000f
        val pulse = 0.5f + 0.5f * sin(t * 2.0f)
        val scale = minOf(w / 960f, h / 540f)
        val ox = (w - 960f * scale) / 2f
        val oy = (h - 540f * scale) / 2f
        canvas.save()
        canvas.translate(ox, oy)
        canvas.scale(scale, scale)

        // Deep violet sky and a soft blood-moon halo.
        paint.shader = LinearGradient(0f, 0f, 0f, 540f,
            intArrayOf(Color.rgb(8, 5, 22), Color.rgb(28, 10, 48), Color.rgb(8, 5, 18)),
            null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 960f, 540f, paint)
        paint.shader = RadialGradient(480f, 142f, 220f,
            intArrayOf(Color.argb((90 + pulse * 55).toInt(), 180, 22, 52), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP)
        canvas.drawCircle(480f, 142f, 220f, paint)
        paint.shader = null
        paint.color = Color.rgb(154, 25, 55)
        canvas.drawCircle(480f, 142f, 83f + pulse * 2f, paint)
        paint.color = Color.rgb(245, 104, 119)
        canvas.drawCircle(480f, 142f, 76f, paint)

        // Distant gothic skyline.
        paint.color = Color.rgb(13, 8, 28)
        val skyline = Path().apply {
            moveTo(0f, 360f); lineTo(0f, 260f); lineTo(55f, 260f); lineTo(55f, 210f)
            lineTo(80f, 210f); lineTo(80f, 270f); lineTo(125f, 270f); lineTo(125f, 190f)
            lineTo(145f, 150f); lineTo(165f, 190f); lineTo(165f, 280f)
            lineTo(245f, 280f); lineTo(245f, 220f); lineTo(280f, 220f); lineTo(280f, 275f)
            lineTo(350f, 275f); lineTo(350f, 240f); lineTo(390f, 240f); lineTo(390f, 310f)
            lineTo(570f, 310f); lineTo(570f, 235f); lineTo(610f, 235f); lineTo(610f, 280f)
            lineTo(690f, 280f); lineTo(690f, 185f); lineTo(720f, 120f); lineTo(750f, 185f)
            lineTo(750f, 270f); lineTo(815f, 270f); lineTo(815f, 205f); lineTo(850f, 205f)
            lineTo(850f, 265f); lineTo(960f, 265f); lineTo(960f, 540f); lineTo(0f, 540f); close()
        }
        canvas.drawPath(skyline, paint)
        paint.color = Color.rgb(104, 20, 54)
        for (x in intArrayOf(135, 255, 710, 830)) {
            canvas.drawRect(x.toFloat(), 250f, x + 5f, 265f, paint)
            canvas.drawRect(x + 13f, 250f, x + 18f, 265f, paint)
        }

        // Floating embers.
        for (i in 0 until 34) {
            val x = ((i * 83f + t * (12f + i % 5 * 5f)) % 960f)
            val y = 110f + ((i * 47f - t * (18f + i % 4 * 8f) + 540f) % 390f)
            paint.color = Color.argb((90 + pulse * 120).toInt().coerceIn(0, 210), 255, 65, 92)
            canvas.drawCircle(x, y, 1.1f + (i % 3) * 0.5f, paint)
        }

        // Crown emblem.
        val crown = Path().apply {
            moveTo(435f, 192f); lineTo(421f, 157f); lineTo(452f, 174f)
            lineTo(480f, 137f); lineTo(508f, 174f); lineTo(539f, 157f)
            lineTo(525f, 192f); close()
        }
        paint.color = Color.rgb(247, 185, 78)
        paint.setShadowLayer(18f, 0f, 0f, Color.rgb(255, 114, 40))
        canvas.drawPath(crown, paint)
        paint.clearShadowLayer()
        paint.color = Color.rgb(255, 224, 143)
        canvas.drawRect(435f, 192f, 525f, 202f, paint)

        // Main studio mark with layered metallic lettering and glow.
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
        paint.textSize = 68f
        paint.color = Color.rgb(70, 18, 54)
        paint.setShadowLayer(22f + pulse * 10f, 0f, 0f, Color.rgb(167, 42, 255))
        canvas.drawText("Mother Jandh", 480f, 270f, paint)
        paint.clearShadowLayer()
        paint.color = Color.rgb(255, 232, 198)
        paint.setShadowLayer(2f, 1f, 2f, Color.BLACK)
        canvas.drawText("Mother Jandh", 480f, 265f, paint)
        paint.clearShadowLayer()

        paint.textSize = 64f
        paint.typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD_ITALIC)
        paint.color = Color.rgb(110, 0, 24)
        paint.setShadowLayer(20f + pulse * 12f, 0f, 0f, Color.RED)
        canvas.drawText("Enjoy", 480f, 332f, paint)
        paint.clearShadowLayer()
        paint.color = Color.rgb(255, 65, 82)
        canvas.drawText("Enjoy", 480f, 327f, paint)

        // Animated underline and studio signature.
        paint.shader = LinearGradient(280f, 0f, 680f, 0f,
            intArrayOf(Color.TRANSPARENT, Color.rgb(180, 64, 255), Color.rgb(255, 70, 92), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP)
        canvas.drawRect(300f, 350f, 660f, 353f, paint)
        paint.shader = null
        paint.textSize = 17f
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        paint.color = Color.rgb(202, 169, 255)
        canvas.drawText("MOTHER JANDH ENJOY  •  GAME STUDIO", 480f, 390f, paint)
        paint.textSize = 12f
        paint.color = Color.rgb(170, 145, 205)
        canvas.drawText("ENGINE VERSION 1.0.0", 480f, 410f, paint)

        paint.textSize = 19f
        paint.color = Color.WHITE
        paint.alpha = (130 + pulse * 125).toInt().coerceIn(0, 255)
        canvas.drawText("TAP TO START", 480f, 462f, paint)
        paint.alpha = 255
        paint.textSize = 13f
        paint.color = Color.rgb(157, 125, 190)
        canvas.drawText("SHADOWFALL  •  POWERED BY MOTHER JANDH ENJOY", 480f, 510f, paint)

        canvas.restore()
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && !started) {
            started = true
            onStart(this)
            return true
        }
        return true
    }
}
