package com.shadowfall.shadowcore.ai

import org.junit.Assert.*
import org.junit.Test

class EnemyBrainTest {
    @Test fun patrolsInsideBoundsAndTurnsAtEdge() {
        val brain = EnemyBrain(EnemyConfig(patrolMinX = 0f, patrolMaxX = 50f))
        assertEquals(1f, brain.update(EnemyPerception(20f, 200f, 200f, false), 0.016f).horizontalDirection)
        assertEquals(-1f, brain.update(EnemyPerception(50f, 200f, 200f, false), 0.016f).horizontalDirection)
    }

    @Test fun chasesVisiblePlayerInsideDetectionRange() {
        val decision = EnemyBrain().update(EnemyPerception(10f, 80f, 70f, true), 0.016f)
        assertEquals(EnemyState.CHASE, decision.state)
        assertEquals(1f, decision.horizontalDirection)
    }

    @Test fun attacksAndRespectsCooldown() {
        val brain = EnemyBrain(EnemyConfig(attackCooldown = 0.2f))
        val seen = EnemyPerception(10f, 20f, 10f, true)
        assertTrue(brain.update(seen, 0.016f).shouldAttack)
        assertFalse(brain.update(seen, 0.016f).shouldAttack)
        assertFalse(brain.update(seen, 0.1f).shouldAttack)
        assertTrue(brain.update(seen, 0.1f).shouldAttack)
    }

    @Test fun dodgesNearbyThreatThenResumes() {
        val brain = EnemyBrain()
        val threat = EnemyPerception(50f, 80f, 30f, true, threatNearby = true)
        val dodge = brain.update(threat, 0.016f)
        assertEquals(EnemyState.DODGE, dodge.state)
        assertTrue(dodge.shouldDodge)
        repeat(4) { brain.update(EnemyPerception(50f, 100f, 50f, true), 0.1f) }
        val resume = brain.update(EnemyPerception(50f, 100f, 50f, true), 0.016f)
        assertEquals(EnemyState.CHASE, resume.state)
    }

    @Test fun bossAdvancesThroughHealthPhases() {
        val boss = BossBrain(100f)
        assertEquals(BossPhase.ONE, boss.update(80f, 0f, 20f, 0.016f).phase)
        assertEquals(BossPhase.TWO, boss.update(55f, 0f, 20f, 0.016f).phase)
        assertEquals(BossPhase.THREE, boss.update(20f, 0f, 20f, 0.016f).phase)
        assertEquals(BossPhase.THREE, boss.update(90f, 0f, 20f, 0.016f).phase)
    }
}
