package com.shadowfall.shadowcore.ai

import com.shadowfall.shadowcore.levels.EnemySpawn
import org.junit.Assert.*
import org.junit.Test

class RuntimeEnemyTest {
    @Test fun eachSpawnHasIndependentPositionAndBrain() {
        val first = RuntimeEnemy(EnemySpawn("forest_enemy_1", 100f, 128f, 60f, 140f))
        val second = RuntimeEnemy(EnemySpawn("forest_enemy_2", 300f, 128f, 260f, 340f))
        repeat(10) { first.update(120f, 128f, false, 0.05f) }
        assertNotEquals(first.x, second.x)
        assertEquals(300f, second.x, 0.001f)
    }

    @Test fun enemyNeverLeavesItsOwnPatrolBounds() {
        val enemy = RuntimeEnemy(EnemySpawn("forest_enemy_1", 98f, 128f, 90f, 100f))
        repeat(100) { enemy.update(-500f, 128f, false, 0.05f) }
        assertTrue(enemy.x in 90f..100f)
    }

    @Test fun enemyChasesPlayerInsideDetectionRange() {
        val enemy = RuntimeEnemy(EnemySpawn("forest_enemy_1", 100f, 128f, 50f, 160f))
        enemy.update(140f, 128f, false, 0.05f)
        assertTrue(enemy.x > 100f)
    }

    @Test fun normalEnemyRequiresTwoHitsToDefeat() {
        val enemy = RuntimeEnemy(EnemySpawn("forest_enemy_1", 100f, 128f, 50f, 160f))
        assertFalse(enemy.takeDamage())
        assertTrue(enemy.alive)
        assertTrue(enemy.takeDamage())
        assertFalse(enemy.alive)
    }

    @Test fun defeatedEnemyDoesNotMoveAgain() {
        val enemy = RuntimeEnemy(EnemySpawn("forest_enemy_1", 100f, 128f, 50f, 160f))
        enemy.takeDamage(2)
        val stoppedAt = enemy.x
        repeat(10) { enemy.update(150f, 128f, false, 0.05f) }
        assertEquals(stoppedAt, enemy.x, 0.001f)
    }

    @Test fun bossHasMoreHealthThanNormalEnemy() {
        val boss = RuntimeEnemy(EnemySpawn("world_1_boss", 100f, 128f, 50f, 160f))
        repeat(7) { assertFalse(boss.takeDamage()) }
        assertTrue(boss.alive)
        assertTrue(boss.takeDamage())
        assertFalse(boss.alive)
    }

    @Test fun bossAdvancesThroughThreeHealthPhases() {
        val boss = RuntimeEnemy(EnemySpawn("world_1_boss", 100f, 128f, 50f, 160f))
        assertEquals(BossPhase.ONE, boss.currentBossPhase)
        repeat(4) { boss.takeDamage() }
        boss.update(120f, 128f, false, 0.016f)
        assertEquals(BossPhase.TWO, boss.currentBossPhase)
        repeat(2) { boss.takeDamage() }
        boss.update(120f, 128f, false, 0.016f)
        assertEquals(BossPhase.THREE, boss.currentBossPhase)
    }

    @Test fun bossSignalsTelegraphBeforeItsFirstAttack() {
        val boss = RuntimeEnemy(EnemySpawn("world_1_boss", 100f, 128f, 50f, 160f))
        val first = boss.update(300f, 128f, false, 0.016f)
        assertTrue(first.telegraphing)
        assertFalse(first.attackedPlayer)
    }

    @Test fun bossAttackPatternEscalatesWithHealthPhase() {
        val boss = RuntimeEnemy(EnemySpawn("world_1_boss", 100f, 128f, 50f, 160f))
        repeat(4) { boss.takeDamage() }
        boss.update(120f, 128f, false, 0.016f)
        var phaseTwoPattern: BossAttackPattern? = null
        repeat(80) {
            val result = boss.update(120f, 128f, false, 0.05f)
            if (result.bossAttackPattern != null) phaseTwoPattern = result.bossAttackPattern
        }
        assertEquals(BossAttackPattern.DASH, phaseTwoPattern)
        repeat(2) { boss.takeDamage() }
        boss.update(120f, 128f, false, 0.016f)
        var phaseThreePattern: BossAttackPattern? = null
        repeat(80) {
            val result = boss.update(120f, 128f, false, 0.05f)
            if (result.bossAttackPattern != null) phaseThreePattern = result.bossAttackPattern
        }
        assertEquals(BossAttackPattern.GROUND_SLAM, phaseThreePattern)
    }

    @Test fun bossUsesLargerDetectionRangeAndCanDamagePlayer() {
        val boss = RuntimeEnemy(EnemySpawn("world_1_boss", 100f, 128f, 50f, 160f))
        var attackedPlayer = false
        repeat(30) {
            val result = boss.update(105f, 128f, false, 0.05f)
            if (result.attackedPlayer) attackedPlayer = true
        }
        assertTrue(attackedPlayer)
    }
}
