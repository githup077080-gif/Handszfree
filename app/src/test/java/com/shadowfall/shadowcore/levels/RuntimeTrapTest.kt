package com.shadowfall.shadowcore.levels

import com.shadowfall.shadowcore.physics.Aabb
import org.junit.Assert.*
import org.junit.Test

class RuntimeTrapTest {
    @Test fun spikesDamageOnContactOnly() {
        val trap = RuntimeTrap(TrapDefinition("spike", TrapKind.SPIKES, 10f, 20f, 24f, 12f))
        assertTrue(trap.update(Aabb(12f, 22f, 18f, 30f), 0f, 0.016f))
        assertFalse(trap.update(Aabb(80f, 22f, 86f, 30f), 0f, 0.016f))
    }

    @Test fun fireJetUsesConfiguredActiveWindow() {
        val trap = RuntimeTrap(TrapDefinition("fire", TrapKind.FIRE_JET, 10f, 40f, 24f, 12f, 2f, 0.5f))
        val player = Aabb(12f, 20f, 20f, 42f)
        assertTrue(trap.update(player, 0.2f, 0.016f))
        assertFalse(trap.update(player, 1f, 0.016f))
    }

    @Test fun swingingBladeMovesAcrossItsArc() {
        val trap = RuntimeTrap(TrapDefinition("blade", TrapKind.SWINGING_BLADE, 20f, 50f, 18f, 12f))
        assertTrue(trap.update(Aabb(20f, 20f, 34f, 55f), 0f, 0.016f))
    }

    @Test fun crumblingFloorBecomesDangerousAfterBriefContact() {
        val trap = RuntimeTrap(TrapDefinition("floor", TrapKind.CRUMBLING_FLOOR, 10f, 40f, 30f, 12f))
        val player = Aabb(12f, 42f, 20f, 50f)
        assertFalse(trap.update(player, 0f, 0.1f))
        assertFalse(trap.update(player, 0.1f, 0.1f))
        assertFalse(trap.update(player, 0.2f, 0.1f))
        assertTrue(trap.update(player, 0.3f, 0.1f))
    }

    @Test fun crumblingFloorStartsItsTimerWhenPlayerStandsOnTop() {
        val trap = RuntimeTrap(TrapDefinition("floor_top", TrapKind.CRUMBLING_FLOOR, 10f, 40f, 30f, 12f))
        val standing = Aabb(12f, 20f, 20f, 40f)
        repeat(3) { assertFalse(trap.update(standing, it * 0.1f, 0.1f)) }
        assertFalse(trap.update(standing, 0.3f, 0.1f))
        assertTrue(trap.update(Aabb(12f, 42f, 20f, 50f), 0.4f, 0.05f))
    }

    @Test fun fallingBlockOnlyTriggersNearItsDropZone() {
        val trap = RuntimeTrap(TrapDefinition("block", TrapKind.FALLING_BLOCK, 30f, 60f, 24f, 30f))
        assertFalse(trap.update(Aabb(100f, 10f, 110f, 30f), 0f, 0.05f))
        assertFalse(trap.update(Aabb(32f, 10f, 42f, 30f), 0.05f, 0.05f))
        assertTrue(trap.update(Aabb(32f, 95f, 42f, 110f), 0.1f, 0.05f))
    }
}
