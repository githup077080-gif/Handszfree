package com.shadowfall.shadowcore.core

import android.content.Context
import android.opengl.GLSurfaceView

class EngineSurfaceView(context: Context) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(3)
        setRenderer(ShadowRenderer())
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }
}
