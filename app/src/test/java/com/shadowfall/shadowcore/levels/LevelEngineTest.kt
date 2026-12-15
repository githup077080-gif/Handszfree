package com.shadowfall.shadowcore.levels

import org.junit.Assert.*
import org.junit.Test

class LevelEngineTest {
    @Test fun campaignContainsSevenWorldsAndFortyNineUniqueStages() {
        assertEquals(7, ShadowfallCampaign.worldDefinitions.size)
        assertEquals(49, ShadowfallCampaign.levels.size)
        assertEquals(49, ShadowfallCampaign.levels.map { it.id }.toSet().size)
        assertTrue(ShadowfallCampaign.levels.all { it.layout.platforms.isNotEmpty() })
    }
    @Test fun everyWorldEndsWithABossStage() {
        for (world in 0 until 7) {
            val boss = ShadowfallCampaign.level(world, 7)!!
            assertEquals(StageKind.BOSS, boss.kind)
            assertNotNull(boss.bossId)
        }
    }
    @Test fun stageLayoutsContainPlayableElements() {
        assertTrue(ShadowfallCampaign.levels.any { it.layout.traps.isNotEmpty() })
        assertTrue(ShadowfallCampaign.levels.any { it.layout.enemies.isNotEmpty() })
        assertTrue(ShadowfallCampaign.levels.all { it.layout.checkpoints.isNotEmpty() })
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
