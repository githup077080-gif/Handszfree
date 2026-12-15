package com.shadowfall.shadowcore.ai

import com.shadowfall.shadowcore.levels.EnemySpawn
import kotlin.math.abs

data class EnemyRuntimeUpdate(
    val state: EnemyState,
    val attackedPlayer: Boolean = false,
    val defeated: Boolean = false,
    val bossPhase: BossPhase? = null,
    val telegraphing: Boolean = false,
    val bossAttackPattern: BossAttackPattern? = null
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
    private val bossBrain = if (isBoss) BossBrain(maxHealth = 8f, attackCooldown = 1.35f, telegraphDuration = 0.55f) else null
    val currentBossPhase: BossPhase? get() = bossBrain?.phase
    val isBossTelegraphing: Boolean get() = bossTelegraphing
    private var bossTelegraphing = false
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
        val dt = deltaSeconds.coerceIn(0f, 0.1f)
        val distance = abs(playerX - x)
        val verticallyAligned = abs(playerY - y) < (if (isBoss) 42f else 34f)

        if (isBoss) {
            val decision = bossBrain!!.update(health.toFloat(), x, playerX, dt)
            bossTelegraphing = decision.telegraphing
            if (decision.horizontalDirection != 0f) facing = if (decision.horizontalDirection > 0f) 1f else -1f
            x = (x + decision.horizontalDirection * moveSpeed * dt)
                .coerceIn(spawn.patrolMinX, spawn.patrolMaxX)
            val attackRange = when (decision.attackPattern) {
                BossAttackPattern.MELEE -> 38f
                BossAttackPattern.DASH -> 54f
                BossAttackPattern.GROUND_SLAM -> 72f
            }
            val verticalRange = if (decision.attackPattern == BossAttackPattern.GROUND_SLAM) 58f else 42f
            val hitPlayer = decision.shouldAttack &&
                abs(playerX - x) <= attackRange && abs(playerY - y) < verticalRange
            return EnemyRuntimeUpdate(
                state = if (decision.shouldAttack) EnemyState.ATTACK else if (decision.telegraphing) EnemyState.ALERT else EnemyState.CHASE,
                attackedPlayer = hitPlayer,
                bossPhase = decision.phase,
                telegraphing = decision.telegraphing,
                bossAttackPattern = if (decision.shouldAttack) decision.attackPattern else null
            )
        }

        val decision = brain.update(
            EnemyPerception(
                enemyX = x,
                playerX = playerX,
                distanceToPlayer = distance,
                canSeePlayer = distance <= 150f,
                threatNearby = playerAttacking && distance <= 52f
            ),
            deltaSeconds
        )

        if (decision.horizontalDirection != 0f) facing = decision.horizontalDirection
        if (decision.state == EnemyState.PATROL ||
            decision.state == EnemyState.CHASE ||
            decision.state == EnemyState.DODGE
        ) {
            x = (x + decision.horizontalDirection * moveSpeed * dt)
                .coerceIn(spawn.patrolMinX, spawn.patrolMaxX)
        }

        val hitPlayer = decision.shouldAttack && abs(playerX - x) <= 18f && verticallyAligned
        return EnemyRuntimeUpdate(decision.state, attackedPlayer = hitPlayer)
    }
}
