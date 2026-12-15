package com.shadowfall.shadowcore.studio

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import java.text.DateFormat
import java.util.Date

class StudioHomeView(context: Context, private val onOpenProject: (StudioProject) -> Unit) : ScrollView(context) {
    private val app = context
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(28, 24, 28, 36)
        setBackgroundColor(Color.rgb(9, 6, 19))
    }

    init { setBackgroundColor(Color.rgb(9, 6, 19)); isFillViewport = true; addView(panel); render() }

    private fun label(value: String, size: Float, color: Int) = TextView(app).apply {
        text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER; setPadding(8, 10, 8, 10)
    }

    private fun action(value: String, click: () -> Unit) = Button(app).apply {
        text = value; isAllCaps = false; setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(76, 28, 104))
        setOnClickListener { click() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 54).apply { setMargins(0, 6, 0, 6) }
    }

    private fun render() {
        panel.removeAllViews()
        panel.addView(label("MOTHER JANDH ENJOY", 27f, Color.rgb(231, 190, 255)))
        panel.addView(label("SHADOWFORGE STUDIO  •  PROJECT HUB", 16f, Color.rgb(255, 190, 112)))
        panel.addView(label("Create, organize and open your game projects.", 13f, Color.LTGRAY))
        panel.addView(action("+  CREATE NEW PROJECT") { showCreateDialog() })
        panel.addView(label("YOUR PROJECTS", 18f, Color.rgb(190, 120, 255)))
        val projects = StudioProjectStore.list(app)
        if (projects.isEmpty()) panel.addView(label("No projects yet. Create your first project.", 14f, Color.LTGRAY))
        projects.forEach { project ->
            val card = LinearLayout(app).apply {
                orientation = LinearLayout.VERTICAL; setPadding(14, 10, 14, 10); setBackgroundColor(Color.rgb(27, 17, 42))
            }
            card.addView(label(project.name, 19f, Color.WHITE))
            card.addView(label(project.template + "  •  " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(project.createdAt)), 12f, Color.LTGRAY))
            card.addView(action("OPEN PROJECT") { onOpenProject(project) })
            panel.addView(card)
        }
        panel.addView(label("ENGINE: SHADOWCORE  •  STUDIO: SHADOWFORGE", 11f, Color.GRAY))
        panel.addView(label("Project data is saved locally on this device.", 11f, Color.GRAY))
    }

    private fun showCreateDialog() {
        val input = EditText(app).apply { hint = "Project name"; setSingleLine(true) }
        val templates = listOf("2D Pixel Platformer", "2D Action", "Top-Down Adventure")
        val spinner = Spinner(app).apply {
            adapter = ArrayAdapter(app, android.R.layout.simple_spinner_dropdown_item, templates)
        }
        val content = LinearLayout(app).apply {
            orientation = LinearLayout.VERTICAL; setPadding(22, 8, 22, 0); addView(input); addView(spinner)
        }
        val dialog = AlertDialog.Builder(app).setTitle("Create project").setView(content)
            .setNegativeButton("CANCEL", null).setPositiveButton("CREATE", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isEmpty()) { input.error = "Enter a project name"; return@setOnClickListener }
                runCatching { StudioProjectStore.create(app, name, templates[spinner.selectedItemPosition]) }
                    .onSuccess { dialog.dismiss(); render() }
                    .onFailure { input.error = it.message ?: "Could not create project" }
            }
        }
        dialog.show()
    }
}

class ProjectWorkspaceView(
    context: Context,
    private val project: StudioProject,
    private val onBack: () -> Unit,
    private val onLaunchShadowfall: (() -> Unit)? = null,
    private val onOpenEditor: () -> Unit = {},
    private val onOpenAssets: () -> Unit = {},
    private val onOpenAnimations: () -> Unit = {},
    private val onOpenCharacters: () -> Unit = {}
) : LinearLayout(context) {
    init {
        orientation = VERTICAL; gravity = Gravity.CENTER; setPadding(28, 24, 28, 24)
        setBackgroundColor(Color.rgb(9, 6, 19))
        addView(TextView(context).apply {
            text = "PROJECT WORKSPACE"; textSize = 15f; setTextColor(Color.rgb(190, 120, 255)); gravity = Gravity.CENTER
        })
        addView(TextView(context).apply {
            text = project.name; textSize = 28f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(8, 16, 8, 8)
        })
        addView(TextView(context).apply {
            text = "Template: " + project.template + "\nProject ID: " + project.id +
                "\n\nProject metadata is saved locally. Scene editing, asset import and build export are planned for later studio stages."
            textSize = 13f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER; setPadding(8, 8, 8, 18)
        })
        addView(Button(context).apply { text = "OPEN SCENE EDITOR"; isAllCaps = false; setOnClickListener { onOpenEditor() } })
        addView(Button(context).apply { text = "ASSET LIBRARY"; isAllCaps = false; setOnClickListener { onOpenAssets() } })
        addView(Button(context).apply { text = "ANIMATION STUDIO"; isAllCaps = false; setOnClickListener { onOpenAnimations() } })
        addView(Button(context).apply { text = "CHARACTER STUDIO"; isAllCaps = false; setOnClickListener { onOpenCharacters() } })
        if (onLaunchShadowfall != null) addView(Button(context).apply {
            text = "OPEN SHADOWFALL CAMPAIGN"; isAllCaps = false; setOnClickListener { onLaunchShadowfall.invoke() }
        })
        addView(Button(context).apply { text = "BACK TO PROJECTS"; isAllCaps = false; setOnClickListener { onBack() } })
    }
}
