package com.shadowfall.shadowcore.studio

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class StudioProject(val id: String, val name: String, val template: String, val createdAt: Long)

object StudioProjectStore {
    private const val PREFS = "mother_jandh_studio_projects"
    private const val KEY = "projects"

    fun list(context: Context): List<StudioProject> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw.isNullOrBlank()) {
            val starter = StudioProject("shadowfall", "SHADOWFALL", "2D Pixel Platformer", System.currentTimeMillis())
            save(context, listOf(starter))
            return listOf(starter)
        }
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    add(StudioProject(item.getString("id"), item.getString("name"),
                        item.optString("template", "2D Game"), item.optLong("createdAt", 0L)))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun create(context: Context, name: String, template: String): StudioProject {
        val cleanName = name.trim().take(32)
        require(cleanName.isNotEmpty()) { "Project name cannot be empty" }
        val project = StudioProject(UUID.randomUUID().toString(), cleanName, template, System.currentTimeMillis())
        save(context, list(context) + project)
        return project
    }

    private fun save(context: Context, projects: List<StudioProject>) {
        val array = JSONArray()
        projects.forEach { p ->
            array.put(JSONObject().apply {
                put("id", p.id); put("name", p.name); put("template", p.template); put("createdAt", p.createdAt)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}
