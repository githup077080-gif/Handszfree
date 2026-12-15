package com.shadowfall.shadowcore.render

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils
import com.shadowfall.shadowcore.R
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** GPU texture renderer for authored pixel-art assets with nearest-neighbour sampling. */
class GameTextureRenderer(private val context: Context) {
    private val textures = IntArray(5)
    private val vbo = IntArray(1)
    private val vertices: FloatBuffer = ByteBuffer.allocateDirect(6 * 4 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var program = 0
    private var resolutionLocation = -1
    private var samplerLocation = -1

    fun create() {
        program = linkProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        resolutionLocation = GLES30.glGetUniformLocation(program, "uResolution")
        samplerLocation = GLES30.glGetUniformLocation(program, "uTexture")
        GLES30.glGenBuffers(1, vbo, 0)
        textures[0] = loadTexture(R.drawable.world1_castle_background)
        textures[1] = loadTexture(R.drawable.player_atlas)
        textures[2] = loadTexture(R.drawable.world1_platform_strip)
        textures[3] = loadTexture(R.drawable.world1_demon_boss)
        textures[4] = loadTexture(R.drawable.shadowfall_world1_atlas)
    }

    fun drawBackground() = draw(textures[0], 0f, 0f, 320f, 180f, 0f, 0f, 1f, 1f)

    fun drawPlayer(x: Float, y: Float, width: Float, height: Float,
                   column: Int, row: Int, flipX: Boolean) {
        drawCell(textures[1], x, y, width, height, column, row, flipX)
    }

    fun drawPlatform(x: Float, y: Float, width: Float, height: Float) {
        draw(textures[2], x, y, width, height, 0f, 0f, 1f, 1f)
    }

    /** 4x4 atlas: row 0 environment, row 1 traps, row 2 enemies, row 3 boss poses. */
    fun drawAtlasSprite(x: Float, y: Float, width: Float, height: Float,
                        column: Int, row: Int, flipX: Boolean = false) {
        drawCell(textures[4], x, y, width, height, column, row, flipX)
    }

    fun drawTrap(x: Float, y: Float, width: Float, height: Float, variant: Int, phase: Float) {
        val pulse = if (variant == 2) 0.92f + 0.08f * kotlin.math.sin(phase * 8f) else 1f
        drawAtlasSprite(x, y, width * pulse, height * pulse, variant, 1)
    }

    fun drawEnemy(x: Float, y: Float, width: Float, height: Float,
                  variant: Int, flipX: Boolean, frame: Int) {
        drawAtlasSprite(x, y + if (frame % 2 == 0) 0f else -1f,
            width, height, variant, 2, flipX)
    }

    fun drawBoss(x: Float, y: Float, width: Float, height: Float, pose: Int, flipX: Boolean = false) {
        drawAtlasSprite(x, y, width, height, pose, 3, flipX)
    }

    fun drawDemonBoss(x: Float, y: Float, width: Float, height: Float, flipX: Boolean = false) {
        draw(textures[3], x, y, width, height,
            if (flipX) 1f else 0f, 0f, if (flipX) 0f else 1f, 1f)
    }

    private fun drawCell(texture: Int, x: Float, y: Float, width: Float, height: Float,
                         column: Int, row: Int, flipX: Boolean) {
        val col = column.coerceIn(0, 3)
        val r = row.coerceIn(0, 3)
        val u0 = col / 4f
        val u1 = (col + 1) / 4f
        val v0 = r / 4f
        val v1 = (r + 1) / 4f
        draw(texture, x, y, width, height,
            if (flipX) u1 else u0, v0, if (flipX) u0 else u1, v1)
    }

    fun release() {
        if (program != 0) GLES30.glDeleteProgram(program)
        GLES30.glDeleteBuffers(1, vbo, 0)
        GLES30.glDeleteTextures(textures.size, textures, 0)
        program = 0
        textures.fill(0)
    }

    private fun loadTexture(resourceId: Int): Int {
        val bitmap = context.resources.openRawResource(resourceId).use {
            BitmapFactory.decodeStream(it)
        } ?: error("Unable to decode game texture: $resourceId")
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        bitmap.recycle()
        return id[0]
    }

    private fun draw(texture: Int, x: Float, y: Float, width: Float, height: Float,
                     u0: Float, v0: Float, u1: Float, v1: Float) {
        val data = floatArrayOf(
            x, y, u0, v0, x + width, y, u1, v0, x + width, y + height, u1, v1,
            x, y, u0, v0, x + width, y + height, u1, v1, x, y + height, u0, v1
        )
        vertices.clear()
        vertices.put(data).flip()
        GLES30.glUseProgram(program)
        GLES30.glUniform2f(resolutionLocation, 320f, 180f)
        GLES30.glUniform1i(samplerLocation, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, vertices, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        GLES30.glUseProgram(0)
    }

    private fun linkProgram(vertex: String, fragment: String): Int {
        fun compile(type: Int, source: String): Int {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, source)
            GLES30.glCompileShader(shader)
            val status = IntArray(1)
            GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
            check(status[0] == GLES30.GL_TRUE) { GLES30.glGetShaderInfoLog(shader) }
            return shader
        }
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertex)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragment)
        val linked = GLES30.glCreateProgram()
        GLES30.glAttachShader(linked, vs)
        GLES30.glAttachShader(linked, fs)
        GLES30.glLinkProgram(linked)
        val status = IntArray(1)
        GLES30.glGetProgramiv(linked, GLES30.GL_LINK_STATUS, status, 0)
        val log = GLES30.glGetProgramInfoLog(linked)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        check(status[0] == GLES30.GL_TRUE) { "Texture shader link failed: $log" }
        return linked
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 300 es
            layout(location=0) in vec2 aPosition;
            layout(location=1) in vec2 aUv;
            uniform vec2 uResolution;
            out vec2 vUv;
            void main() {
                vec2 clip = (aPosition / uResolution) * 2.0 - 1.0;
                gl_Position = vec4(clip.x, -clip.y, 0.0, 1.0);
                vUv = aUv;
            }
        """
        private const val FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;
            in vec2 vUv;
            uniform sampler2D uTexture;
            out vec4 outColor;
            void main() { outColor = texture(uTexture, vUv); }
        """
    }
}
