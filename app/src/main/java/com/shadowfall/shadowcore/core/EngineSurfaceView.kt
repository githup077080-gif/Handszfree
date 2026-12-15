package com.shadowfall.shadowcore.core

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import kotlin.math.max

class EngineSurfaceView(context: Context) : GLSurfaceView(context) {
    private val gameInput = GameInput()

    init {
        setEGLContextClientVersion(3)
        setRenderer(ShadowRenderer(gameInput))
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
        isFocusable = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        var left = false
        var right = false
        var jump = false
        var attack = false
        val skipIndex = if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_POINTER_UP) event.actionIndex else -1

        for (i in 0 until event.pointerCount) {
            if (i == skipIndex) continue
            val x = event.getX(i) / max(width.toFloat(), 1f) * 320f
            val y = event.getY(i) / max(height.toFloat(), 1f) * 180f
            if (y >= 126f) {
                when {
                    x in 8f..58f -> left = true
                    x in 62f..112f -> right = true
                    x in 180f..238f -> attack = true
                    x in 246f..316f -> jump = true
                }
            }
        }
        gameInput.set(GameInputSnapshot(left, right, jump, attack))
        return true
    }
}
