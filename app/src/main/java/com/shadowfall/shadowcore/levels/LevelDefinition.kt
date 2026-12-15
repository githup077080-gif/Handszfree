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

/** Seven themed worlds containing 100 individually seeded, data-driven stages. */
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

    // 15 + 15 + 14 + 14 + 14 + 14 + 14 = 100 campaign stages.
    val stageCounts = listOf(15, 15, 14, 14, 14, 14, 14)
    val worlds = worldDefinitions.map { it.name }
    private val worldOffsets = stageCounts.runningFold(0) { total, count -> total + count }
    val levels = worldDefinitions.flatMapIndexed { worldIndex, world ->
        (1..stageCounts[worldIndex]).map { stage -> createLevel(worldIndex, world, stage) }
    }

    fun level(worldIndex: Int, stageIndex: Int): LevelDefinition? {
        if (worldIndex !in worldDefinitions.indices || stageIndex !in 1..stageCounts[worldIndex]) return null
        return levels[worldOffsets[worldIndex] + stageIndex - 1]
    }

    fun levelById(id: String): LevelDefinition? = levels.firstOrNull { it.id == id }

    private fun createLevel(worldIndex: Int, world: WorldDefinition, stage: Int): LevelDefinition {
        val seed = worldIndex * 20 + stage
        val finalStage = stageCounts[worldIndex]
        val difficulty = (world.baseDifficulty + (stage - 1) / 2).coerceAtMost(10)
        val kind = when {
            stage == finalStage -> StageKind.BOSS
            stage % 4 == 0 -> StageKind.TRAP_GAUNTLET
            stage % 5 == 0 || stage % 3 == 0 -> StageKind.COMBAT
            else -> StageKind.PLATFORMING
        }
        val levelWidth = 960f + seed * 16f + (stage % 3) * 80f
        val platformCount = 10 + (seed % 5)
        val worldHeightPattern = when (worldIndex) {
            0 -> listOf(158f, 118f, 82f, 138f, 98f, 150f)
            1 -> listOf(150f, 88f, 132f, 95f, 116f, 72f)
            2 -> listOf(145f, 96f, 150f, 90f, 124f, 90f)
            3 -> listOf(154f, 112f, 76f, 132f, 92f, 58f)
            4 -> listOf(145f, 100f, 65f, 130f, 84f, 120f)
            5 -> listOf(150f, 86f, 132f, 90f, 116f, 72f)
            else -> listOf(140f, 72f, 124f, 85f, 108f, 65f)
        }
        val platformWidthFactor = when (worldIndex) {
            0 -> 0.66f
            1 -> 0.58f
            2 -> 0.64f
            3 -> 0.70f
            4 -> 0.60f
            5 -> 0.57f
            else -> 0.54f
        }
        val platforms = buildList {
            repeat(platformCount) { i ->
                val x = i * (levelWidth / platformCount)
                val pattern = (seed + i * 3) % worldHeightPattern.size
                val y = worldHeightPattern[pattern]
                val width = (levelWidth / platformCount *
                    (platformWidthFactor + ((seed + i) % 3) * 0.045f)).coerceAtLeast(42f)
                add(PlatformDefinition(x, y, width))
            }
        }

        val trapKinds = TrapKind.values()
        val trapCount = 2 + worldIndex / 2 + stage % 4
        val traps = (0 until trapCount).map { i ->
            val x = 48f + i * ((levelWidth - 96f) / trapCount)
            val trapKind = trapKinds[(seed + i * 2) % trapKinds.size]
            val timed = trapKind == TrapKind.FIRE_JET || trapKind == TrapKind.SWINGING_BLADE
            TrapDefinition(
                "trap_" + (worldIndex + 1) + "_" + stage + "_" + i, trapKind, x,
                if (trapKind == TrapKind.FALLING_BLOCK) 72f else 148f,
                if (trapKind == TrapKind.SWINGING_BLADE) 18f else 24f,
                if (trapKind == TrapKind.FALLING_BLOCK) 30f else 12f,
                if (timed) 1.6f + seed % 4 * 0.35f else 0f,
                if (timed) 0.65f + (stage % 3) * 0.1f else 0f
            )
        }

        val enemyCount = when (kind) {
            StageKind.BOSS -> 1
            StageKind.COMBAT -> 2 + stage % 3
            StageKind.TRAP_GAUNTLET -> 1 + stage % 2
            StageKind.PLATFORMING -> if (stage % 6 == 0) 1 else 0
        }
        val enemies = buildList {
            repeat(enemyCount) { i ->
                val x = 120f + i * ((levelWidth - 240f) / enemyCount.coerceAtLeast(1))
                val boss = kind == StageKind.BOSS
                add(EnemySpawn(
                    if (boss) "world_" + (worldIndex + 1) + "_boss"
                    else "world_" + (worldIndex + 1) + "_enemy_" + ((seed + i) % 4 + 1),
                    x, 128f, (x - 56f).coerceAtLeast(0f), (x + 56f).coerceAtMost(levelWidth)
                ))
            }
        }

        val checkpoints = if (stage % 5 == 0 || kind == StageKind.BOSS) {
            listOf(CheckpointDefinition(levelWidth * 0.34f, 128f),
                CheckpointDefinition(levelWidth * 0.68f, 128f))
        } else listOf(CheckpointDefinition(levelWidth * 0.5f, 128f))

        val layout = LevelLayout(
            levelWidth, 180f, 16f, 120f,
            levelWidth - 32f, 120f, platforms, traps, enemies, checkpoints
        )
        val bossId = if (kind == StageKind.BOSS) "world" + (worldIndex + 1) + "_boss" else null
        return LevelDefinition(
            "world" + (worldIndex + 1) + "_stage" + stage,
            world.name, stage, world.name + " - " + stage, difficulty, kind, layout, bossId
        )
    }
}
