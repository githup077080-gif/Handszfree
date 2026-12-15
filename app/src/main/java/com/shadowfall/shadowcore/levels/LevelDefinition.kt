package com.shadowfall.shadowcore.levels

enum class StageKind { PLATFORMING, TRAP_GAUNTLET, COMBAT, BOSS }
enum class TrapKind { SPIKES, FALLING_BLOCK, SWINGING_BLADE, FIRE_JET, CRUMBLING_FLOOR }

data class WorldDefinition(val id: String, val name: String, val theme: String, val baseDifficulty: Int)
data class PlatformDefinition(val x: Float, val y: Float, val width: Float, val height: Float = 12f)
data class TrapDefinition(
    val id: String, val kind: TrapKind, val x: Float, val y: Float,
    val width: Float, val height: Float, val activePeriod: Float = 0f, val activeDuration: Float = 0f
)
data class EnemySpawn(val enemyType: String, val x: Float, val y: Float, val patrolMinX: Float, val patrolMaxX: Float)
data class CheckpointDefinition(val x: Float, val y: Float)

data class LevelLayout(
    val width: Float, val height: Float, val playerStartX: Float, val playerStartY: Float,
    val exitX: Float, val exitY: Float, val platforms: List<PlatformDefinition>,
    val traps: List<TrapDefinition>, val enemies: List<EnemySpawn>,
    val checkpoints: List<CheckpointDefinition>
) {
    init {
        require(width > 0f && height > 0f)
        require(playerStartX in 0f..width && exitX in 0f..width)
        require(platforms.all { it.width > 0f && it.height > 0f })
        require(traps.all { it.width > 0f && it.height > 0f })
    }
}

data class LevelDefinition(
    val id: String, val world: String, val index: Int, val title: String, val difficulty: Int,
    val kind: StageKind, val layout: LevelLayout, val bossId: String? = null
)

/** Seven themed worlds, each with seven concrete data-driven stage layouts. */
object ShadowfallCampaign {
    val worldDefinitions = listOf(
        WorldDefinition("forgotten_castle", "Forgotten Castle", "ruined stone halls", 1),
        WorldDefinition("the_abyss", "The Abyss", "bottomless void and ancient bridges", 2),
        WorldDefinition("cursed_forest", "Cursed Forest", "haunted roots and poisonous growth", 3),
        WorldDefinition("hollow_temple", "Hollow Temple", "forgotten sanctums and moving seals", 4),
        WorldDefinition("frozen_kingdom", "Frozen Kingdom", "ice caverns and collapsing glaciers", 5),
        WorldDefinition("demon_fortress", "Demon Fortress", "obsidian keeps and infernal machinery", 6),
        WorldDefinition("end_of_shadows", "End of Shadows", "the fractured heart of darkness", 7)
    )
    val worlds = worldDefinitions.map { it.name }
    val levels = worldDefinitions.flatMapIndexed { worldIndex, world ->
        (1..7).map { stage -> createLevel(worldIndex, world, stage) }
    }

    fun level(worldIndex: Int, stageIndex: Int): LevelDefinition? {
        if (worldIndex !in 0..6 || stageIndex !in 1..7) return null
        return levels[worldIndex * 7 + stageIndex - 1]
    }

    private fun createLevel(worldIndex: Int, world: WorldDefinition, stage: Int): LevelDefinition {
        val seed = worldIndex * 7 + stage
        val difficulty = (world.baseDifficulty + stage - 1).coerceAtMost(10)
        val kind = when {
            stage == 7 -> StageKind.BOSS
            stage == 4 -> StageKind.TRAP_GAUNTLET
            stage == 2 || stage == 5 -> StageKind.COMBAT
            else -> StageKind.PLATFORMING
        }
        val levelWidth = 960f + seed * 12f
        val platforms = buildList {
            val count = 10 + seed % 4
            repeat(count) { i ->
                val x = i * (levelWidth / count)
                val y = if (i % 3 == 0) 160f else 126f - ((seed + i * 5) % 4) * 20f
                val width = (levelWidth / count * 0.78f).coerceAtLeast(48f)
                add(PlatformDefinition(x, y, width))
            }
        }
        val trapKinds = TrapKind.values()
        val trapCount = 2 + worldIndex / 2 + stage % 3
        val traps = (0 until trapCount).map { i ->
            val x = 55f + i * ((levelWidth - 110f) / trapCount)
            val trapKind = trapKinds[(seed + i) % trapKinds.size]
            val timed = trapKind == TrapKind.FIRE_JET || trapKind == TrapKind.SWINGING_BLADE
            TrapDefinition(
                "trap_" + seed + "_" + i, trapKind, x,
                if (trapKind == TrapKind.FALLING_BLOCK) 72f else 148f,
                if (trapKind == TrapKind.SWINGING_BLADE) 18f else 24f,
                if (trapKind == TrapKind.FALLING_BLOCK) 30f else 12f,
                if (timed) 2f + seed % 3 else 0f,
                if (timed) 0.8f else 0f
            )
        }
        val enemies = if (kind == StageKind.PLATFORMING) emptyList() else
            buildList {
                val count = if (stage == 7) 1 else 1 + stage % 3
                repeat(count) { i ->
                    val x = 120f + i * ((levelWidth - 240f) / count)
                    add(EnemySpawn(
                        if (stage == 7) "world_" + (worldIndex + 1) + "_boss"
                        else "world_" + (worldIndex + 1) + "_enemy_" + ((seed + i) % 3 + 1),
                        x, 128f, (x - 48f).coerceAtLeast(0f), (x + 48f).coerceAtMost(levelWidth)
                    ))
                }
            }
        val layout = LevelLayout(
            levelWidth, 180f, 16f, 120f,
            levelWidth - 32f, 120f, platforms, traps, enemies,
            listOf(CheckpointDefinition(levelWidth * 0.5f, 128f))
        )
        return LevelDefinition(
            "world" + (worldIndex + 1) + "_stage" + stage,
            world.name, stage, world.name + " - " + stage, difficulty, kind, layout,
            if (stage == 7) "world" + (worldIndex + 1) + "_boss" else null
        )
    }
}
