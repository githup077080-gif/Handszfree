package com.shadowfall.shadowcore.core

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class ShadowRenderer : GLSurfaceView.Renderer {
    private var width = 1
    private var height = 1
    private var lastFrameNanos = 0L
    private var elapsedSeconds = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.035f, 0.025f, 0.055f, 1f)
        GLES30.glDisable(GLES30.GL_DITHER)
        lastFrameNanos = System.nanoTime()
    }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        this.width = width.coerceAtLeast(1)
        this.height = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, this.width, this.height)
    }
    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        if (lastFrameNanos != 0L) elapsedSeconds += ((now - lastFrameNanos) / 1e9).toFloat().coerceIn(0f, 0.05f)
        lastFrameNanos = now
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Diagnostic pixel frame, intentionally temporary until the sprite batch milestone.
        val cell = (width.coerceAtMost(height) / 24).coerceAtLeast(2)
        val columns = (width / cell).coerceAtMost(64)
        val rows = (height / cell).coerceAtMost(64)
        val pulse = 0.5f + 0.5f * kotlin.math.sin(elapsedSeconds * 1.2f)
        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
        GLES30.glClearColor(0.20f, 0.07f, 0.27f + pulse * 0.08f, 1f)
        for (y in 0 until rows) for (x in 0 until columns) {
            if (x == 0 || y == 0 || x == columns - 1 || y == rows - 1) {
                GLES30.glScissor(x * cell, y * cell, cell, cell)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
            }
        }
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glClearColor(0.035f, 0.025f, 0.055f, 1f)
    }
}
