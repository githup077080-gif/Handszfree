package com.shadowfall.shadowcore.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

data class StudioAnimationClip(
    val name: String, val assetUri: String, val frameWidth: Int, val frameHeight: Int,
    val fps: Int, val looping: Boolean, val frameCount: Int
)

object AnimationClipStore {
    private const val PREFS = "shadowforge_animation_clips"
    fun load(context: Context, projectId: String): List<StudioAnimationClip> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(projectId, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    add(StudioAnimationClip(item.getString("name"), item.getString("assetUri"),
                        item.getInt("frameWidth"), item.getInt("frameHeight"), item.getInt("fps"),
                        item.getBoolean("looping"), item.getInt("frameCount")))
                }
            }
        }.getOrDefault(emptyList())
    }
    fun save(context: Context, projectId: String, clips: List<StudioAnimationClip>) {
        val array = JSONArray()
        clips.forEach { clip -> array.put(JSONObject().apply {
            put("name", clip.name); put("assetUri", clip.assetUri)
            put("frameWidth", clip.frameWidth); put("frameHeight", clip.frameHeight)
            put("fps", clip.fps); put("looping", clip.looping); put("frameCount", clip.frameCount)
        }) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(projectId, array.toString()).apply()
    }
}

/** Sprite-sheet slicer and live preview. Animation definitions are stored per project. */
class AnimationStudioView(context: Context, private val project: StudioProject, private val onBack: () -> Unit) : ScrollView(context) {
    private val app = context
    private val imageAssets = AssetStore.load(context, project.id).filter { it.mimeType.startsWith("image/") }
    private val clips = AnimationClipStore.load(context, project.id).toMutableList()
    private val panel = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 30) }
    private val assetSpinner = Spinner(context)
    private val clipName = EditText(context).apply { setSingleLine(true); setText("idle"); hint = "Clip name" }
    private val frameWidth = EditText(context).apply { setText("32"); inputType = 2; hint = "Frame width (px)" }
    private val frameHeight = EditText(context).apply { setText("32"); inputType = 2; hint = "Frame height (px)" }
    private val fps = EditText(context).apply { setText("8"); inputType = 2; hint = "Frames per second" }
    private val looping = CheckBox(context).apply { text = "Loop animation"; isChecked = true; setTextColor(Color.WHITE) }
    private val status = TextView(context).apply { setTextColor(Color.rgb(255, 190, 112)); gravity = Gravity.CENTER }
    private val preview = SpritePreviewView(context)
    private var selectedAsset: StudioAsset? = null

    init {
        setBackgroundColor(Color.rgb(9, 6, 19)); addView(panel)
        panel.addView(label("ANIMATION STUDIO  •  ${project.name}", 21f, Color.rgb(231, 190, 255)))
        panel.addView(button("← BACK TO PROJECT") { onBack() })
        panel.addView(label("1. SELECT A SPRITE SHEET", 15f, Color.rgb(255, 190, 112)))
        if (imageAssets.isEmpty()) {
            panel.addView(label("Import a PNG or other image in Asset Library first.", 13f, Color.LTGRAY))
        } else {
            assetSpinner.adapter = ArrayAdapter(app, android.R.layout.simple_spinner_dropdown_item, imageAssets.map { it.name })
            panel.addView(assetSpinner)
            assetSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) { selectedAsset = null }
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                    selectedAsset = imageAssets.getOrNull(position); loadSelectedBitmap()
                }
            }
        }
        panel.addView(label("2. CLIP SETTINGS", 15f, Color.rgb(255, 190, 112)))
        panel.addView(fieldLabel("Animation name")); panel.addView(clipName)
        panel.addView(fieldLabel("Frame width (pixels)")); panel.addView(frameWidth)
        panel.addView(fieldLabel("Frame height (pixels)")); panel.addView(frameHeight)
        panel.addView(fieldLabel("Playback FPS (1–60)")); panel.addView(fps)
        panel.addView(looping)
        panel.addView(label("3. LIVE PREVIEW", 15f, Color.rgb(255, 190, 112)))
        preview.setBackgroundColor(Color.rgb(24, 17, 35))
        panel.addView(preview, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 230))
        panel.addView(button("REFRESH PREVIEW") { configurePreview() })
        panel.addView(button("SAVE ANIMATION CLIP") { saveClip() })
        panel.addView(status)
        panel.addView(label("SAVED CLIPS", 16f, Color.rgb(190, 120, 255)))
        renderClips()
    }

    private fun label(value: String, size: Float, color: Int) = TextView(app).apply {
        text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER; setPadding(8, 10, 8, 10)
    }
    private fun fieldLabel(value: String) = TextView(app).apply {
        text = value; textSize = 12f; setTextColor(Color.LTGRAY); setPadding(4, 8, 4, 2)
    }
    private fun button(value: String, action: () -> Unit) = Button(app).apply {
        text = value; isAllCaps = false; setOnClickListener { action() }
    }
    private fun loadSelectedBitmap() {
        val asset = selectedAsset ?: return
        val bitmap = runCatching { app.contentResolver.openInputStream(Uri.parse(asset.uri))?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
        if (bitmap == null) {
            status.text = "Could not open selected image. Re-import it if access expired."
            preview.setBitmap(null)
        } else {
            preview.setBitmap(bitmap); configurePreview()
            status.text = "Sprite sheet: ${bitmap.width} × ${bitmap.height}"
        }
    }
    private fun configurePreview() {
        val width = frameWidth.text.toString().toIntOrNull() ?: 0
        val height = frameHeight.text.toString().toIntOrNull() ?: 0
        val rate = fps.text.toString().toIntOrNull() ?: 0
        if (width <= 0 || height <= 0 || rate !in 1..60) {
            status.text = "Use positive frame dimensions and FPS from 1 to 60."; return
        }
        preview.configure(width, height, rate, looping.isChecked)
        status.text = "Preview configured • ${preview.frameCount} frames"
    }
    private fun saveClip() {
        val asset = selectedAsset
        val name = clipName.text.toString().trim()
        val width = frameWidth.text.toString().toIntOrNull() ?: 0
        val height = frameHeight.text.toString().toIntOrNull() ?: 0
        val rate = fps.text.toString().toIntOrNull() ?: 0
        val count = preview.frameCount
        if (asset == null || name.isEmpty() || width <= 0 || height <= 0 || rate !in 1..60 || count <= 0) {
            status.text = "Select a sprite sheet and enter valid clip settings first."; return
        }
        val clip = StudioAnimationClip(name, asset.uri, width, height, rate, looping.isChecked, count)
        val oldIndex = clips.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (oldIndex >= 0) clips[oldIndex] = clip else clips.add(clip)
        AnimationClipStore.save(app, project.id, clips)
        status.text = "Saved: $name"; renderClips()
    }
    private fun renderClips() {
        val start = panel.indexOfChild(status) + 1
        if (start < panel.childCount) panel.removeViews(start, panel.childCount - start)
        if (clips.isEmpty()) {
            panel.addView(label("No animation clips saved yet.", 12f, Color.LTGRAY)); return
        }
        clips.forEach { clip -> panel.addView(label(
            "${clip.name}  •  ${clip.frameCount} frames  •  ${clip.fps} FPS  •  ${if (clip.looping) "LOOP" else "ONCE"}",
            12f, Color.WHITE
        )) }
    }
    override fun onDetachedFromWindow() { preview.stop(); super.onDetachedFromWindow() }
}

private class SpritePreviewView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = false }
    private val handler = Handler(Looper.getMainLooper())
    private var bitmap: Bitmap? = null
    private var frameWidth = 32
    private var frameHeight = 32
    private var fps = 8
    private var looping = true
    private var frame = 0
    private var playing = true
    private var lastTick = 0L
    val frameCount: Int get() {
        val image = bitmap ?: return 0
        if (frameWidth <= 0 || frameHeight <= 0) return 0
        return (image.width / frameWidth) * (image.height / frameHeight)
    }
    private val ticker = object : Runnable {
        override fun run() {
            val now = android.os.SystemClock.uptimeMillis()
            if (lastTick == 0L) lastTick = now
            if (now - lastTick >= 1000L / max(1, fps)) {
                if (frameCount > 0) {
                    if (frame + 1 < frameCount) frame++ else if (looping) frame = 0 else playing = false
                }
                lastTick = now; invalidate()
            }
            if (playing && isAttachedToWindow) handler.postDelayed(this, 16L)
        }
    }
    fun setBitmap(value: Bitmap?) { bitmap = value; frame = 0; lastTick = 0L; invalidate() }
    fun configure(width: Int, height: Int, rate: Int, loop: Boolean) {
        frameWidth = width; frameHeight = height; fps = rate; looping = loop
        frame = 0; playing = true; lastTick = 0L
        handler.removeCallbacks(ticker); handler.post(ticker); invalidate()
    }
    fun stop() { playing = false; handler.removeCallbacks(ticker) }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (playing) handler.post(ticker) }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val image = bitmap ?: return
        val columns = image.width / frameWidth
        val rows = image.height / frameHeight
        if (columns <= 0 || rows <= 0) return
        val safeFrame = frame.coerceIn(0, max(0, columns * rows - 1))
        val left = (safeFrame % columns) * frameWidth
        val top = (safeFrame / columns) * frameHeight
        val source = Rect(left, top, left + frameWidth, top + frameHeight)
        val scale = minOf(width.toFloat() / frameWidth, height.toFloat() / frameHeight, 5f)
        val drawWidth = frameWidth * scale; val drawHeight = frameHeight * scale
        val destination = RectF((width - drawWidth) / 2f, (height - drawHeight) / 2f,
            (width + drawWidth) / 2f, (height + drawHeight) / 2f)
        canvas.drawBitmap(image, source, destination, paint)
    }
}
