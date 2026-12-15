package com.shadowfall.shadowcore

import android.app.Activity
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import com.shadowfall.shadowcore.core.EngineSurfaceView
import com.shadowfall.shadowcore.levels.LevelDefinition
import com.shadowfall.shadowcore.ui.GameMenuView
import com.shadowfall.shadowcore.ui.GameSettings
import com.shadowfall.shadowcore.ui.SplashScreenView
import com.shadowfall.shadowcore.studio.StudioHomeView
import com.shadowfall.shadowcore.studio.ProjectWorkspaceView
import com.shadowfall.shadowcore.studio.StudioProject
import com.shadowfall.shadowcore.studio.SceneEditorView
import com.shadowfall.shadowcore.studio.AssetStudioView
import com.shadowfall.shadowcore.studio.AnimationStudioView
import com.shadowfall.shadowcore.studio.CharacterStudioView

class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private var engineView: EngineSurfaceView? = null
    private var menuView: GameMenuView? = null
    private var showingGame = false
    private var showingStudio = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        applyImmersiveMode()
        root = FrameLayout(this)
        val splash = SplashScreenView(this) { view ->
            view.animate().alpha(0f).setDuration(650L).withEndAction { showStudioHome() }.start()
        }
        root.addView(splash, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)
    }

    private fun applyImmersiveMode() {
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
                android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
    }

    private fun showStudioHome() {
        engineView?.onPause()
        engineView = null
        showingGame = false
        showingStudio = true
        setContentView(StudioHomeView(this) { project -> openProject(project) })
        applyImmersiveMode()
    }

    private fun openProject(project: StudioProject) {
        showingStudio = false
        val launchGame: (() -> Unit)? = if (project.id == "shadowfall") ({ showMenu() }) else null
        setContentView(ProjectWorkspaceView(
            this, project,
            onBack = { showStudioHome() },
            onLaunchShadowfall = launchGame,
            onOpenEditor = { openSceneEditor(project) },
            onOpenAssets = { openAssetStudio(project) },
            onOpenAnimations = { openAnimationStudio(project) },
            onOpenCharacters = { openCharacterStudio(project) }
        ))
        applyImmersiveMode()
    }

    private fun openSceneEditor(project: StudioProject) {
        setContentView(SceneEditorView(this, project, { openProject(project) }) { level -> startGame(level, GameSettings.load(this)) })
        applyImmersiveMode()
    }

    private fun openAnimationStudio(project: StudioProject) {
        setContentView(AnimationStudioView(this, project) { openProject(project) })
        applyImmersiveMode()
    }

    private fun openCharacterStudio(project: StudioProject) {
        setContentView(CharacterStudioView(this, project) { openProject(project) })
        applyImmersiveMode()
    }

    private fun openAssetStudio(project: StudioProject) {
        assetStudioView = AssetStudioView(this, project) { openProject(project) }
        setContentView(assetStudioView)
        applyImmersiveMode()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == AssetStudioView.REQUEST_IMPORT && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                runCatching { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                (window.decorView.rootView as? android.view.ViewGroup)?.let { }
                assetStudioView?.onAssetPicked(uri)
            }
        }
    }

    private var assetStudioView: AssetStudioView? = null

    private fun showMenu() {
        engineView?.onPause()
        engineView = null
        showingGame = false
        showingStudio = false
        menuView = GameMenuView(this) { level, settings -> startGame(level, settings) }
        setContentView(menuView)
        applyImmersiveMode()
    }

    private fun startGame(level: LevelDefinition, settings: GameSettings) {
        settings.save(this)
        engineView?.onPause()
        val view = EngineSurfaceView(this, level, settings)
        engineView = view
        showingGame = true
        setContentView(view)
        applyImmersiveMode()
        view.onResume()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (showingGame) showMenu() else if (!showingStudio) showStudioHome() else super.onBackPressed()
    }

    override fun onResume() {
        super.onResume()
        engineView?.onResume()
        applyImmersiveMode()
    }

    override fun onPause() {
        engineView?.onPause()
        super.onPause()
    }
}
