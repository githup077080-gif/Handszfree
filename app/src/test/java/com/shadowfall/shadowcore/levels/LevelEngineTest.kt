package com.shadowfall.shadowcore.levels

import org.junit.Assert.*
import org.junit.Test

class LevelEngineTest {
    @Test fun campaignContainsSevenWorldsAndOneHundredUniqueStages() {
        assertEquals(7, ShadowfallCampaign.worldDefinitions.size)
        assertEquals(100, ShadowfallCampaign.levels.size)
        assertEquals(100, ShadowfallCampaign.levels.map { it.id }.toSet().size)
        assertTrue(ShadowfallCampaign.levels.all { it.layout.platforms.isNotEmpty() })
    }

    @Test fun worldStageDistributionAddsUpToOneHundred() {
        assertEquals(listOf(15, 15, 14, 14, 14, 14, 14), ShadowfallCampaign.stageCounts)
        ShadowfallCampaign.worldDefinitions.indices.forEach { world ->
            assertEquals(ShadowfallCampaign.stageCounts[world],
                ShadowfallCampaign.levels.count { it.world == ShadowfallCampaign.worlds[world] })
        }
    }

    @Test fun everyWorldEndsWithABossStage() {
        for (world in ShadowfallCampaign.worldDefinitions.indices) {
            val finalStage = ShadowfallCampaign.stageCounts[world]
            val boss = ShadowfallCampaign.level(world, finalStage)!!
            assertEquals(StageKind.BOSS, boss.kind)
            assertNotNull(boss.bossId)
            assertEquals(1, boss.layout.enemies.size)
        }
    }

    @Test fun campaignLookupRejectsInvalidStagesAndFindsIds() {
        assertNull(ShadowfallCampaign.level(-1, 1))
        assertNull(ShadowfallCampaign.level(0, 16))
        assertNull(ShadowfallCampaign.level(6, 15))
        val target = ShadowfallCampaign.level(6, 14)!!
        assertEquals(target, ShadowfallCampaign.levelById(target.id))
        assertNull(ShadowfallCampaign.levelById("missing_stage"))
    }

    @Test fun generatedWorldJumpsStayWithinThePlayerJumpEnvelope() {
        ShadowfallCampaign.levels.forEach { level ->
            level.layout.platforms.zipWithNext().forEach { (first, second) ->
                assertTrue(
                    "${level.id} has an excessive vertical platform gap",
                    kotlin.math.abs(first.y - second.y) <= 72f
                )
            }
        }
    }

    @Test fun stageLayoutsContainVariedPlayableElements() {
        assertTrue(ShadowfallCampaign.levels.any { it.layout.traps.isNotEmpty() })
        assertTrue(ShadowfallCampaign.levels.any { it.layout.enemies.isNotEmpty() })
        assertTrue(ShadowfallCampaign.levels.any { it.layout.checkpoints.size == 2 })
        assertTrue(ShadowfallCampaign.levels.map { it.kind }.toSet().containsAll(StageKind.values().toSet()))
        assertTrue(ShadowfallCampaign.levels.map { it.layout.width }.toSet().size > 20)
    }

    @Test fun checkpointSurvivesDeathAndRespawn() {
        val session = LevelSession(ShadowfallCampaign.levels.first())
        session.start()
        session.reachCheckpoint(0)
        val checkpointX = session.level.layout.checkpoints[0].x
        session.killPlayer()
        assertEquals(LevelStatus.PLAYER_DEAD, session.status)
        assertEquals(checkpointX, session.respawnPosition.first, 0.001f)
        session.respawn()
        assertEquals(LevelStatus.PLAYING, session.status)
        assertEquals(1, session.deaths)
    }

    @Test fun collectiblesAreOnlyCountedOnce() {
        val session = LevelSession(ShadowfallCampaign.levels.first())
        session.start()
        assertTrue(session.collect("soul_shard_1"))
        assertFalse(session.collect("soul_shard_1"))
        assertEquals(1, session.snapshot().collectedItems.size)
    }

    @Test fun exitCompletesOnlyWhenPlayerReachesIt() {
        val session = LevelSession(ShadowfallCampaign.levels.first())
        session.start()
        assertFalse(session.reachExit(0f, 0f))
        assertTrue(session.reachExit(session.level.layout.exitX, session.level.layout.exitY))
        assertEquals(LevelStatus.COMPLETED, session.status)
    }
}
