package com.shadowfall.shadowcore.levels

data class LevelDefinition(val id: String, val world: String, val index: Int, val title: String, val difficulty: Int)
object ShadowfallCampaign {
    val worlds = listOf("Forgotten Castle", "The Abyss", "Cursed Forest", "Hollow Temple", "Frozen Kingdom", "Demon Fortress", "End of Shadows")
    val levels: List<LevelDefinition> = worlds.flatMapIndexed { worldIndex, world ->
        (1..7).map { stage ->
            LevelDefinition(
                id = "world${worldIndex + 1}_stage$stage",
                world = world,
                index = stage,
                title = "$world - $stage",
                difficulty = (worldIndex * 7 + stage).coerceAtMost(49)
            )
        }
    }
}
