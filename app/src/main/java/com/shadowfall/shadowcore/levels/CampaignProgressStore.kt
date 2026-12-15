package com.shadowfall.shadowcore.levels

import android.content.Context

/** Offline campaign save: completed stages and the furthest unlocked stage survive restarts. */
class CampaignProgressStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("shadowfall_campaign", Context.MODE_PRIVATE)

    fun isUnlocked(level: LevelDefinition): Boolean {
        val index = ShadowfallCampaign.levels.indexOfFirst { it.id == level.id }
        return index >= 0 && index <= prefs.getInt(KEY_HIGHEST_UNLOCKED, 0)
    }

    fun isCompleted(level: LevelDefinition): Boolean =
        prefs.getBoolean("completed_${level.id}", false)

    fun completedCount(): Int =
        ShadowfallCampaign.levels.count { isCompleted(it) }

    fun markCompleted(level: LevelDefinition) {
        val index = ShadowfallCampaign.levels.indexOfFirst { it.id == level.id }
        if (index < 0) return
        val next = (index + 1).coerceAtMost(ShadowfallCampaign.levels.lastIndex)
        prefs.edit()
            .putBoolean("completed_${level.id}", true)
            .putInt(KEY_HIGHEST_UNLOCKED, maxOf(prefs.getInt(KEY_HIGHEST_UNLOCKED, 0), next))
            .apply()
    }

    fun reset() {
        prefs.edit().clear().apply()
    }

    companion object { private const val KEY_HIGHEST_UNLOCKED = "highest_unlocked" }
}
