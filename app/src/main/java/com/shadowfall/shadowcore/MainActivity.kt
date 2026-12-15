package com.shadowfall.shadowcore

import android.app.Activity
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import com.shadowfall.shadowcore.core.EngineSurfaceView

class MainActivity : Activity() {
    private lateinit var engineView: EngineSurfaceView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        engineView = EngineSurfaceView(this)
        setContentView(engineView)
    }
    override fun onResume() { super.onResume(); if (::engineView.isInitialized) engineView.onResume() }
    override fun onPause() { if (::engineView.isInitialized) engineView.onPause(); super.onPause() }
}
