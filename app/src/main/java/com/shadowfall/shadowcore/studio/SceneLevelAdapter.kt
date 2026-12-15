package com.shadowfall.shadowcore.studio

import com.shadowfall.shadowcore.levels.*

object SceneLevelAdapter {
    fun toLevel(project: StudioProject, objects: List<SceneObject>): LevelDefinition {
        require(objects.any { it.type == "PLAYER" }) { "Add a PLAYER object before previewing this scene." }
        require(objects.any { it.type == "PLATFORM" }) { "Add at least one PLATFORM before previewing." }
        val player = objects.first { it.type == "PLAYER" }
        val exit = objects.firstOrNull { it.type == "EXIT" }
        val platforms = objects.filter { it.type == "PLATFORM" }.map {
            PlatformDefinition(it.x, it.y, it.width, it.height)
        }
        val traps = objects.filter { it.type == "SPIKE" }.mapIndexed { index, item ->
            TrapDefinition("studio_spike_$index", TrapKind.SPIKES, item.x, item.y, item.width, item.height)
        }
        val enemies = objects.filter { it.type == "ENEMY" }.map {
            EnemySpawn("studio_enemy", it.x, it.y, (it.x - 60f).coerceAtLeast(0f), it.x + 60f)
        }
        val checkpoints = objects.filter { it.type == "CHECKPOINT" }.map {
            CheckpointDefinition(it.x, it.y)
        }
        val width = maxOf(800f, objects.maxOf { it.x + it.width } + 120f)
        return LevelDefinition(
            id = "studio_" + project.id,
            world = "ShadowForge Studio",
            index = 1,
            title = project.name,
            difficulty = 1,
            kind = if (enemies.isNotEmpty()) StageKind.COMBAT else StageKind.PLATFORMING,
            layout = LevelLayout(
                width, 520f, player.x, player.y,
                exit?.x ?: width - 64f, exit?.y ?: 120f,
                platforms, traps, enemies, checkpoints
            )
        )
    }
}
