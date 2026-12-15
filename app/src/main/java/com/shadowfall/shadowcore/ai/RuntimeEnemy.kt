package com.shadowfall.shadowcore.ai

import com.shadowfall.shadowcore.levels.EnemySpawn
import kotlin.math.abs

data class EnemyRuntimeUpdate(
    val state: EnemyState,
    val attackedPlayer: Boolean = false,
    val defeated: Boolean = false
)

/** One independently simulated enemy instance created from a level spawn record. */
class RuntimeEnemy(
    val spawn: EnemySpawn,
    difficultyScale: Float = 1f
) {
    val type: String = spawn.enemyType
    var x: Float = spawn.x
        private set
    val y: Float = spawn.y
    var facing: Float = -1f
        private set
    var alive: Boolean = true
        private set
    var health: Int = if (type.contains("boss", true)) 8 else 2
        private set

    fun takeDamage(amount: Int = 1): Boolean {
        if (!alive || amount <= 0) return false
        health = (health - amount).coerceAtLeast(0)
        if (health == 0) {
            alive = false
            brain.markDead()
            return true
        }
        return false
    }

    private val isBoss = type.contains("boss", ignoreCase = true)
    private val variantSpeed = when {
        type.endsWith("_2") -> 0.88f
        type.endsWith("_3") -> 1.12f
        type.endsWith("_4") -> 1.28f
        else -> 1f
    }
    private val moveSpeed = (if (isBoss) 40f else 48f * variantSpeed) * difficultyScale.coerceIn(0.75f, 1.6f)
    private val brain = EnemyBrain(
        EnemyConfig(
            detectionRange = if (isBoss) 210f else 150f,
            attackRange = if (isBoss) 34f else 25f,
            moveSpeed = moveSpeed,
            patrolMinX = spawn.patrolMinX,
            patrolMaxX = spawn.patrolMaxX,
            attackCooldown = if (isBoss) 0.9f else 1.15f,
            dodgeDuration = if (isBoss) 0.22f else 0.32f,
            alertDuration = 0.22f
        )
    )

    fun update(
        playerX: Float,
        playerY: Float,
        playerAttacking: Boolean,
        deltaSeconds: Float
    ): EnemyRuntimeUpdate {
        if (!alive) return EnemyRuntimeUpdate(EnemyState.DEAD)
        val distance = abs(playerX - x)
        val decision = brain.update(
            EnemyPerception(
                enemyX = x,
                playerX = playerX,
                distanceToPlayer = distance,
                canSeePlayer = distance <= (if (isBoss) 210f else 150f),
                threatNearby = playerAttacking && distance <= 52f
            ),
            deltaSeconds
        )

        val dt = deltaSeconds.coerceIn(0f, 0.1f)
        if (decision.horizontalDirection != 0f) facing = decision.horizontalDirection
        if (decision.state == EnemyState.PATROL ||
            decision.state == EnemyState.CHASE ||
            decision.state == EnemyState.DODGE
        ) {
            x = (x + decision.horizontalDirection * moveSpeed * dt)
                .coerceIn(spawn.patrolMinX, spawn.patrolMaxX)
        }

        val verticallyAligned = abs(playerY - y) < (if (isBoss) 42f else 34f)
        val hitPlayer = decision.shouldAttack &&
            abs(playerX - x) <= (if (isBoss) 28f else 18f) && verticallyAligned
        return EnemyRuntimeUpdate(decision.state, attackedPlayer = hitPlayer)
    }
}
