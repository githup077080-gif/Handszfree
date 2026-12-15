package com.shadowfall.shadowcore.core

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.shadowfall.shadowcore.render.PixelCamera
import com.shadowfall.shadowcore.render.PixelSpriteBatch
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

class ShadowRenderer : GLSurfaceView.Renderer {
    private val virtualWidth = 320
    private val virtualHeight = 180
    private val camera = PixelCamera(virtualWidth, virtualHeight)
    private var batch: PixelSpriteBatch? = null
    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var elapsed = 0f
    private var lastFrameNanos = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glDisable(GLES30.GL_DITHER)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        batch?.release()
        batch = PixelSpriteBatch()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        configurePixelViewport()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        if (lastFrameNanos != 0L) {
            elapsed += ((now - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
        }
        lastFrameNanos = now

        GLES30.glClearColor(0.025f, 0.018f, 0.04f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        configurePixelViewport()

        val renderer = batch ?: return
        renderer.begin(virtualWidth, virtualHeight)
        drawDiagnosticScene(renderer)
        renderer.end()
    }

    private fun configurePixelViewport() {
        val scale = minOf(surfaceWidth / virtualWidth, surfaceHeight / virtualHeight).coerceAtLeast(1)
        val viewportWidth = (virtualWidth * scale).coerceAtMost(surfaceWidth)
        val viewportHeight = (virtualHeight * scale).coerceAtMost(surfaceHeight)
        val left = (surfaceWidth - viewportWidth) / 2
        val bottom = (surfaceHeight - viewportHeight) / 2
        GLES30.glViewport(left, bottom, viewportWidth, viewportHeight)
    }

    private fun drawDiagnosticScene(renderer: PixelSpriteBatch) {
        // Temporary engine test scene, not final SHADOWFALL level art.
        renderer.rect(0f, 0f, 320f, 180f, 0.035f, 0.025f, 0.065f)
        renderer.rect(0f, 116f, 320f, 64f, 0.075f, 0.045f, 0.11f)
        renderer.rect(0f, 150f, 320f, 30f, 0.11f, 0.055f, 0.14f)

        // Distant fortress silhouettes.
        renderer.rect(18f, 76f, 38f, 74f, 0.12f, 0.075f, 0.16f)
        renderer.rect(27f, 58f, 20f, 18f, 0.15f, 0.085f, 0.18f)
        renderer.rect(76f, 92f, 52f, 58f, 0.095f, 0.06f, 0.14f)
        renderer.rect(92f, 70f, 20f, 22f, 0.13f, 0.07f, 0.16f)
        renderer.rect(238f, 68f, 54f, 82f, 0.10f, 0.06f, 0.15f)
        renderer.rect(250f, 48f, 30f, 20f, 0.14f, 0.075f, 0.17f)

        // Ground and platforms.
        renderer.rect(0f, 148f, 320f, 32f, 0.16f, 0.095f, 0.12f)
        renderer.rect(0f, 148f, 320f, 4f, 0.38f, 0.19f, 0.18f)
        renderer.rect(58f, 118f, 48f, 6f, 0.32f, 0.16f, 0.19f)
        renderer.rect(176f, 103f, 42f, 6f, 0.32f, 0.16f, 0.19f)

        val glow = 0.55f + 0.35f * sin(elapsed * 2.2f)
        renderer.rect(194f, 82f, 8f, 15f, 0.45f, 0.12f + glow * 0.2f, 0.62f)
        renderer.rect(196f, 78f, 4f, 4f, 0.85f, 0.55f, 0.95f)

        val markerX = camera.worldToScreenX(160f)
        val markerY = camera.worldToScreenY(130f)
        renderer.rect(markerX - 3f, markerY - 5f, 6f, 10f, 0.88f, 0.72f, 0.62f)
        renderer.rect(markerX - 4f, markerY - 8f, 8f, 4f, 0.32f, 0.12f, 0.16f)
    }
}
