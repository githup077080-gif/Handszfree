package com.shadowfall.shadowcore.core

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.HapticFeedbackConstants
import com.shadowfall.shadowcore.levels.LevelDefinition
import com.shadowfall.shadowcore.ui.GameSettings
import kotlin.math.min

class EngineSurfaceView(context: Context, level: LevelDefinition, settings: GameSettings) : GLSurfaceView(context) {
    private val gameInput = GameInput()
    private val gameSettings = settings
    private lateinit var gameRenderer: ShadowRenderer

    init {
        setEGLContextClientVersion(3)
        gameRenderer = ShadowRenderer(gameInput, context.applicationContext, level, settings)
        setRenderer(gameRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
        isFocusable = true
    }

    override fun onPause() { if (::gameRenderer.isInitialized) gameRenderer.pauseAudio(); super.onPause() }
    override fun onResume() { super.onResume(); if (::gameRenderer.isInitialized) gameRenderer.resumeAudio() }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (gameSettings.vibration && event.actionMasked == MotionEvent.ACTION_DOWN) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        var left = false
        var right = false
        var jump = false
        var attack = false
        val scale = min(width / 320, height / 180).coerceAtLeast(1).toFloat()
        val viewportWidth = 320f * scale
        val viewportHeight = 180f * scale
        val offsetX = (width - viewportWidth) / 2f
        val offsetY = (height - viewportHeight) / 2f
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            val tapX = (event.x - offsetX) / scale
            val tapY = (event.y - offsetY) / scale
            if (tapX in 278f..320f && tapY in 0f..34f) {
                gameInput.set(GameInputSnapshot(pause = true))
                return true
            }
        }
        val skipIndex = if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_POINTER_UP) event.actionIndex else -1

        for (i in 0 until event.pointerCount) {
            if (i == skipIndex) continue
            val x = (event.getX(i) - offsetX) / scale
            val y = (event.getY(i) - offsetY) / scale
            if (x !in 0f..320f || y !in 0f..180f || y < 126f) continue
            when {
                x in 8f..58f -> left = true
                x in 62f..112f -> right = true
                x in 180f..238f -> attack = true
                x in 246f..316f -> jump = true
            }
        }
        gameInput.set(GameInputSnapshot(left, right, jump, attack))
        return true
    }
}
