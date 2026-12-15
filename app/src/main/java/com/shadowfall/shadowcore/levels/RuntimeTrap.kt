package com.shadowfall.shadowcore.levels

import com.shadowfall.shadowcore.physics.Aabb
import kotlin.math.abs
import kotlin.math.sin

/** Stateful hazard simulation. Each trap owns its timer and trigger state. */
class RuntimeTrap(val definition: TrapDefinition) {
    private var triggered = false
    private var fallingY = definition.y
    private var collapseTimer = 0f
    private var swingTime = 0f

    fun update(player: Aabb, elapsed: Float, deltaSeconds: Float): Boolean {
        val dt = deltaSeconds.coerceIn(0f, 0.1f)
        val centerX = (player.left + player.right) * 0.5f
        val base = definition
        return when (base.kind) {
            TrapKind.SPIKES -> player.overlaps(Aabb(base.x, base.y, base.x + base.width, base.y + base.height))
            TrapKind.FIRE_JET -> {
                val period = base.activePeriod.coerceAtLeast(1f)
                val active = base.activeDuration <= 0f || elapsed % period < base.activeDuration
                active && player.overlaps(Aabb(base.x, base.y - 26f, base.x + base.width, base.y + base.height))
            }
            TrapKind.SWINGING_BLADE -> {
                swingTime += dt
                val offset = sin(swingTime * 4.5f) * 16f
                val bladeX = base.x + offset
                val period = base.activePeriod.coerceAtLeast(1f)
                val active = base.activeDuration <= 0f || elapsed % period < base.activeDuration
                active && player.overlaps(Aabb(bladeX, base.y - 30f, bladeX + base.width, base.y + base.height))
            }
            TrapKind.FALLING_BLOCK -> {
                if (!triggered && abs(centerX - (base.x + base.width * 0.5f)) < base.width + 24f &&
                    player.top < base.y + 12f) triggered = true
                if (triggered) fallingY = (fallingY + 260f * dt).coerceAtMost(190f)
                triggered && player.overlaps(Aabb(base.x, fallingY, base.x + base.width, fallingY + base.height))
            }
            TrapKind.CRUMBLING_FLOOR -> {
                val floor = Aabb(base.x, base.y, base.x + base.width, base.y + base.height)
                val horizontalContact = player.right > base.x && player.left < base.x + base.width
                val touchingTop = abs(player.bottom - base.y) <= 6f
                if (horizontalContact && (player.overlaps(floor) || touchingTop)) collapseTimer += dt
                collapseTimer >= 0.35f && player.overlaps(floor)
            }
        }
    }
}
