package com.shadowfall.shadowcore.studio

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

data class StudioAsset(val uri: String, val name: String, val mimeType: String, val category: String)

object AssetStore {
    private const val PREFS = "shadowforge_assets"
    fun load(context: Context, projectId: String): MutableList<StudioAsset> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(projectId, null) ?: return mutableListOf()
        return runCatching {
            val a = JSONArray(raw)
            MutableList(a.length()) { i ->
                val o = a.getJSONObject(i)
                StudioAsset(o.getString("uri"), o.getString("name"), o.getString("mime"), o.getString("category"))
            }
        }.getOrDefault(mutableListOf())
    }
    fun save(context: Context, projectId: String, assets: List<StudioAsset>) {
        val a = JSONArray()
        assets.forEach { item -> a.put(JSONObject().apply {
            put("uri", item.uri); put("name", item.name); put("mime", item.mimeType); put("category", item.category)
        }) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(projectId, a.toString()).apply()
    }
}

class AssetStudioView(context: Context, private val project: StudioProject, private val onBack: () -> Unit) : ScrollView(context) {
    companion object { const val REQUEST_IMPORT = 7314 }
    private val app = context
    private val assets = AssetStore.load(context, project.id)
    private val panel = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 16, 20, 30) }
    private val status = TextView(context)
    init {
        setBackgroundColor(Color.rgb(9, 6, 19))
        addView(panel)
        panel.addView(TextView(app).apply {
            text = "ASSET LIBRARY  •  " + project.name; textSize = 21f
            setTextColor(Color.rgb(231, 190, 255)); gravity = Gravity.CENTER; setPadding(8, 12, 8, 12)
        })
        panel.addView(button("← BACK TO PROJECT") { onBack() })
        panel.addView(button("IMPORT IMAGE / SPRITE SHEET") { pick("image/*") })
        panel.addView(button("IMPORT AUDIO / MUSIC") { pick("audio/*") })
        panel.addView(button("IMPORT ANY SUPPORTED FILE") { pick("*/*") })
        status.setTextColor(Color.rgb(255, 190, 112)); status.gravity = Gravity.CENTER
        panel.addView(status)
        renderAssets()
    }
    private fun button(label: String, click: () -> Unit) = Button(app).apply {
        text = label; isAllCaps = false; setOnClickListener { click() }
    }
    private fun pick(type: String) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); this.type = type
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        (app as? Activity)?.startActivityForResult(intent, REQUEST_IMPORT)
            ?: run { status.text = "File picker unavailable in this context." }
    }
    fun onAssetPicked(uri: Uri) {
        val resolver = app.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val name = runCatching {
            resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: "Imported asset"
        val category = when {
            mime.startsWith("image/") -> "IMAGE / SPRITE"
            mime.startsWith("audio/") -> "AUDIO"
            else -> "FILE"
        }
        val item = StudioAsset(uri.toString(), name, mime, category)
        if (assets.none { it.uri == item.uri }) assets.add(item)
        AssetStore.save(app, project.id, assets)
        status.text = "Imported: $name"
        renderAssets()
    }
    private fun renderAssets() {
        panel.removeViews(panel.indexOfChild(status) + 1, panel.childCount - panel.indexOfChild(status) - 1)
        assets.forEachIndexed { index, item ->
            val card = LinearLayout(app).apply {
                orientation = LinearLayout.VERTICAL; setPadding(12, 8, 12, 8)
                setBackgroundColor(Color.rgb(27, 17, 42))
            }
            card.addView(TextView(app).apply {
                text = item.category + "  •  " + item.name; setTextColor(Color.WHITE); textSize = 14f
            })
            if (item.mimeType.startsWith("image/")) {
                val preview = ImageView(app).apply {
                    adjustViewBounds = true; maxHeight = 220
                    setImageURI(Uri.parse(item.uri))
                }
                card.addView(preview, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 180))
            }
            card.addView(TextView(app).apply {
                text = item.mimeType; setTextColor(Color.LTGRAY); textSize = 11f
            })
            card.addView(button("REMOVE") {
                assets.removeAt(index); AssetStore.save(app, project.id, assets); renderAssets()
            })
            panel.addView(card)
        }
        if (assets.isEmpty()) panel.addView(TextView(app).apply {
            text = "No assets imported yet."; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER; setPadding(8, 18, 8, 18)
        })
    }
}
