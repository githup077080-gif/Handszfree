package com.shadowfall.shadowcore.core

import org.junit.Assert.*
import org.junit.Test

class CombatSystemTest {
    @Test fun playerStartsWithThreeHealthPoints() {
        assertEquals(3, CombatSystem().playerHealth)
    }

    @Test fun damageReducesHealthAndStartsInvulnerability() {
        val combat = CombatSystem()
        assertTrue(combat.damagePlayer())
        assertEquals(2, combat.playerHealth)
        assertTrue(combat.isPlayerInvulnerable)
        assertFalse(combat.damagePlayer())
    }

    @Test fun damageCanBeAppliedAgainAfterInvulnerabilityExpires() {
        val combat = CombatSystem()
        combat.damagePlayer()
        combat.update(0.9f)
        assertTrue(combat.damagePlayer())
        assertEquals(1, combat.playerHealth)
    }

    @Test fun playerDiesAtZeroHealthAndCanBeRestored() {
        val combat = CombatSystem()
        repeat(3) {
            assertTrue(combat.damagePlayer())
            combat.update(0.9f)
        }
        assertTrue(combat.isPlayerDead)
        combat.restorePlayer()
        assertEquals(3, combat.playerHealth)
        assertFalse(combat.isPlayerDead)
    }

    @Test fun attacksRespectDurationAndCooldown() {
        val combat = CombatSystem()
        assertTrue(combat.beginAttack())
        assertTrue(combat.isAttackActive)
        assertFalse(combat.beginAttack())
        combat.update(0.25f)
        assertFalse(combat.isAttackActive)
        assertFalse(combat.beginAttack())
        combat.update(0.2f)
        assertTrue(combat.beginAttack())
    }

    @Test fun invalidDamageIsIgnored() {
        val combat = CombatSystem()
        assertFalse(combat.damagePlayer(0))
        assertEquals(3, combat.playerHealth)
    }
}
