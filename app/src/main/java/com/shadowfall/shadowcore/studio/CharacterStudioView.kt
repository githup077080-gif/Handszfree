package com.shadowfall.shadowcore.studio

import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

data class StudioCharacterProfile(
    val name: String,
    val spriteUri: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val runSpeed: Float,
    val jumpStrength: Float
)

object CharacterProfileStore {
    private const val PREFS = "shadowforge_character_profiles"

    fun load(context: Context, projectId: String): List<StudioCharacterProfile> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(projectId, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    add(StudioCharacterProfile(
                        item.getString("name"), item.getString("spriteUri"),
                        item.getInt("frameWidth"), item.getInt("frameHeight"),
                        item.getDouble("runSpeed").toFloat(), item.getDouble("jumpStrength").toFloat()
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, projectId: String, profiles: List<StudioCharacterProfile>) {
        val array = JSONArray()
        profiles.forEach { profile ->
            array.put(JSONObject().apply {
                put("name", profile.name)
                put("spriteUri", profile.spriteUri)
                put("frameWidth", profile.frameWidth)
                put("frameHeight", profile.frameHeight)
                put("runSpeed", profile.runSpeed.toDouble())
                put("jumpStrength", profile.jumpStrength.toDouble())
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(projectId, array.toString()).apply()
    }
}

/** Per-project character profile editor. Profiles are stored locally and reference imported sprite assets. */
class CharacterStudioView(
    context: Context,
    private val project: StudioProject,
    private val onBack: () -> Unit
) : ScrollView(context) {
    private val app = context
    private val spriteAssets = AssetStore.load(context, project.id).filter { it.mimeType.startsWith("image/") }
    private val profiles = CharacterProfileStore.load(context, project.id).toMutableList()
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(20, 18, 20, 30)
    }
    private val nameInput = EditText(context).apply { setSingleLine(true); hint = "Character name" }
    private val widthInput = EditText(context).apply { setSingleLine(true); inputType = 2; setText("32") }
    private val heightInput = EditText(context).apply { setSingleLine(true); inputType = 2; setText("32") }
    private val speedInput = EditText(context).apply { setSingleLine(true); inputType = 8194; setText("132") }
    private val jumpInput = EditText(context).apply { setSingleLine(true); inputType = 8194; setText("475") }
    private val assetSpinner = Spinner(context)
    private val profileSpinner = Spinner(context)
    private val preview = ImageView(context).apply {
        adjustViewBounds = true
        scaleType = ImageView.ScaleType.FIT_CENTER
        setBackgroundColor(Color.rgb(25, 18, 38))
    }
    private val status = TextView(context).apply {
        setTextColor(Color.rgb(255, 190, 112))
        gravity = Gravity.CENTER
        setPadding(8, 10, 8, 10)
    }

    init {
        setBackgroundColor(Color.rgb(9, 6, 19))
        addView(panel)
        panel.addView(label("CHARACTER STUDIO  •  ${project.name}", 21f, Color.rgb(231, 190, 255)))
        panel.addView(button("← BACK TO PROJECT") { onBack() })
        panel.addView(label("SPRITE SOURCE", 15f, Color.rgb(255, 190, 112)))
        if (spriteAssets.isEmpty()) {
            panel.addView(label("No image assets found. Import a character sprite sheet in Asset Library first.", 13f, Color.LTGRAY))
        } else {
            assetSpinner.adapter = ArrayAdapter(app, android.R.layout.simple_spinner_dropdown_item, spriteAssets.map { it.name })
            panel.addView(assetSpinner)
            assetSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) { preview.setImageDrawable(null) }
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    preview.setImageURI(Uri.parse(spriteAssets[position].uri))
                }
            }
        }
        panel.addView(preview, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 190))
        panel.addView(label("CHARACTER PROFILE", 15f, Color.rgb(255, 190, 112)))
        addField("Name", nameInput)
        addField("Sprite frame width (px)", widthInput)
        addField("Sprite frame height (px)", heightInput)
        addField("Run speed", speedInput)
        addField("Jump strength", jumpInput)
        panel.addView(button("SAVE CHARACTER PROFILE") { saveProfile() })
        panel.addView(status)
        panel.addView(label("SAVED CHARACTERS", 16f, Color.rgb(190, 120, 255)))
        profileSpinner.adapter = ArrayAdapter(app, android.R.layout.simple_spinner_dropdown_item, profiles.map { it.name })
        panel.addView(profileSpinner)
        panel.addView(button("LOAD SELECTED PROFILE") { loadSelected() })
        panel.addView(button("DELETE SELECTED PROFILE") { deleteSelected() })
        if (profiles.isEmpty()) status.text = "Create a character profile to begin."
    }

    private fun label(value: String, size: Float, color: Int) = TextView(app).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        setPadding(8, 10, 8, 10)
    }

    private fun button(value: String, action: () -> Unit) = Button(app).apply {
        text = value
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun addField(title: String, field: EditText) {
        panel.addView(TextView(app).apply {
            text = title
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(4, 7, 4, 2)
        })
        panel.addView(field)
    }

    private fun saveProfile() {
        val name = nameInput.text.toString().trim()
        val asset = spriteAssets.getOrNull(assetSpinner.selectedItemPosition)
        val frameWidth = widthInput.text.toString().toIntOrNull() ?: 0
        val frameHeight = heightInput.text.toString().toIntOrNull() ?: 0
        val runSpeed = speedInput.text.toString().toFloatOrNull() ?: 0f
        val jumpStrength = jumpInput.text.toString().toFloatOrNull() ?: 0f
        if (name.isBlank() || asset == null || frameWidth !in 1..2048 || frameHeight !in 1..2048 ||
            runSpeed !in 1f..2000f || jumpStrength !in 1f..2000f) {
            status.text = "Check the name, sprite sheet, frame dimensions and movement values."
            return
        }
        val profile = StudioCharacterProfile(name, asset.uri, frameWidth, frameHeight, runSpeed, jumpStrength)
        val index = profiles.indexOfFirst { it.name.equals(name, true) }
        if (index >= 0) profiles[index] = profile else profiles.add(profile)
        CharacterProfileStore.save(app, project.id, profiles)
        refreshProfiles(name)
        status.text = "Saved character: $name"
    }

    private fun refreshProfiles(selectName: String? = null) {
        profileSpinner.adapter = ArrayAdapter(app, android.R.layout.simple_spinner_dropdown_item, profiles.map { it.name })
        val index = profiles.indexOfFirst { it.name == selectName }
        if (index >= 0) profileSpinner.setSelection(index)
    }

    private fun loadSelected() {
        val profile = profiles.getOrNull(profileSpinner.selectedItemPosition) ?: return
        nameInput.setText(profile.name)
        widthInput.setText(profile.frameWidth.toString())
        heightInput.setText(profile.frameHeight.toString())
        speedInput.setText(profile.runSpeed.toString())
        jumpInput.setText(profile.jumpStrength.toString())
        val assetIndex = spriteAssets.indexOfFirst { it.uri == profile.spriteUri }
        if (assetIndex >= 0) assetSpinner.setSelection(assetIndex)
        status.text = "Loaded profile: ${profile.name}"
    }

    private fun deleteSelected() {
        val index = profileSpinner.selectedItemPosition
        if (index !in profiles.indices) return
        val removed = profiles.removeAt(index)
        CharacterProfileStore.save(app, project.id, profiles)
        refreshProfiles()
        status.text = "Deleted: ${removed.name}"
    }
}
