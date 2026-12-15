package com.shadowfall.shadowcore.render

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Small GPU-backed colored-quad batch. Texture atlas support is a later milestone. */
class PixelSpriteBatch(
    private val maxQuads: Int = 1024
) {
    private val floatsPerVertex = 6
    private val verticesPerQuad = 6
    private val strideBytes = floatsPerVertex * 4
    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(maxQuads * verticesPerQuad * strideBytes)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private val vbo = IntArray(1)
    private val program: Int
    private val resolutionLocation: Int
    private var quadCount = 0

    init {
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        resolutionLocation = GLES30.glGetUniformLocation(program, "uResolution")
        GLES30.glGenBuffers(1, vbo, 0)
    }

    fun begin(virtualWidth: Int, virtualHeight: Int) {
        quadCount = 0
        vertexBuffer.clear()
        GLES30.glUseProgram(program)
        GLES30.glUniform2f(resolutionLocation, virtualWidth.toFloat(), virtualHeight.toFloat())
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, strideBytes, 0)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, strideBytes, 2 * 4)
    }

    fun rect(x: Float, y: Float, width: Float, height: Float, r: Float, g: Float, b: Float, a: Float = 1f) {
        if (quadCount >= maxQuads) flush()
        val x0 = x
        val y0 = y
        val x1 = x + width
        val y1 = y + height
        putVertex(x0, y0, r, g, b, a)
        putVertex(x1, y0, r, g, b, a)
        putVertex(x1, y1, r, g, b, a)
        putVertex(x0, y0, r, g, b, a)
        putVertex(x1, y1, r, g, b, a)
        putVertex(x0, y1, r, g, b, a)
        quadCount++
    }

    fun end() {
        flush()
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glUseProgram(0)
    }

    fun release() {
        GLES30.glDeleteProgram(program)
        GLES30.glDeleteBuffers(1, vbo, 0)
    }

    private fun putVertex(x: Float, y: Float, r: Float, g: Float, b: Float, a: Float) {
        vertexBuffer.put(x).put(y).put(r).put(g).put(b).put(a)
    }

    private fun flush() {
        if (quadCount == 0) return
        vertexBuffer.flip()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            vertexBuffer.limit() * 4,
            vertexBuffer,
            GLES30.GL_DYNAMIC_DRAW
        )
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, quadCount * verticesPerQuad)
        vertexBuffer.clear()
        quadCount = 0
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertex = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fragment = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        val result = GLES30.glCreateProgram()
        check(result != 0) { "Unable to create OpenGL program" }
        GLES30.glAttachShader(result, vertex)
        GLES30.glAttachShader(result, fragment)
        GLES30.glLinkProgram(result)
        val status = IntArray(1)
        GLES30.glGetProgramiv(result, GLES30.GL_LINK_STATUS, status, 0)
        val log = GLES30.glGetProgramInfoLog(result)
        GLES30.glDeleteShader(vertex)
        GLES30.glDeleteShader(fragment)
        check(status[0] == GLES30.GL_TRUE) { "OpenGL link failed: $log" }
        return result
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        check(shader != 0) { "Unable to create OpenGL shader" }
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        val log = GLES30.glGetShaderInfoLog(shader)
        check(status[0] == GLES30.GL_TRUE) { "OpenGL shader compile failed: $log" }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 300 es
            layout(location = 0) in vec2 aPosition;
            layout(location = 1) in vec4 aColor;
            uniform vec2 uResolution;
            out vec4 vColor;
            void main() {
                vec2 clip = (aPosition / uResolution) * 2.0 - 1.0;
                gl_Position = vec4(clip.x, -clip.y, 0.0, 1.0);
                vColor = aColor;
            }
        """
        private const val FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;
            in vec4 vColor;
            out vec4 outColor;
            void main() {
                outColor = vColor;
            }
        """
    }
}
