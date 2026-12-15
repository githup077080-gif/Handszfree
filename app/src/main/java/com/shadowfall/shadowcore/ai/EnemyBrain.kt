package com.shadowfall.shadowcore.ai

enum class EnemyState { IDLE, PATROL, ALERT, CHASE, ATTACK, DODGE, HURT, DEAD }
enum class BossPhase { ONE, TWO, THREE }
enum class BossAttackPattern { MELEE, DASH, GROUND_SLAM }

data class EnemyPerception(
    val enemyX: Float,
    val playerX: Float,
    val distanceToPlayer: Float,
    val canSeePlayer: Boolean,
    val threatNearby: Boolean = false,
    val playerAlive: Boolean = true
)

data class EnemyConfig(
    val detectionRange: Float = 180f,
    val attackRange: Float = 28f,
    val moveSpeed: Float = 55f,
    val patrolMinX: Float = 0f,
    val patrolMaxX: Float = 120f,
    val attackCooldown: Float = 1.2f,
    val dodgeDuration: Float = 0.35f,
    val alertDuration: Float = 0.25f
) {
    init {
        require(detectionRange >= attackRange && attackRange >= 0f)
        require(moveSpeed >= 0f && patrolMaxX >= patrolMinX)
        require(attackCooldown >= 0f && dodgeDuration >= 0f && alertDuration >= 0f)
    }
}

data class EnemyDecision(
    val state: EnemyState,
    val horizontalDirection: Float,
    val shouldAttack: Boolean = false,
    val shouldDodge: Boolean = false
)

/** Deterministic behavior controller. Physics and combat consume its decisions. */
class EnemyBrain(private val config: EnemyConfig = EnemyConfig()) {
    var state: EnemyState = EnemyState.PATROL
        private set
    private var patrolDirection = 1f
    private var attackTimer = 0f
    private var stateTimer = 0f

    fun update(perception: EnemyPerception, deltaSeconds: Float): EnemyDecision {
        val dt = deltaSeconds.coerceIn(0f, 0.1f)
        attackTimer = (attackTimer - dt).coerceAtLeast(0f)
        stateTimer = (stateTimer - dt).coerceAtLeast(0f)

        if (!perception.playerAlive) {
            state = EnemyState.IDLE
            return EnemyDecision(state, 0f)
        }
        if (state == EnemyState.DEAD || state == EnemyState.HURT) return EnemyDecision(state, 0f)

        if (perception.threatNearby && state != EnemyState.DODGE && config.dodgeDuration > 0f) {
            state = EnemyState.DODGE
            stateTimer = config.dodgeDuration
        }
        if (state == EnemyState.DODGE) {
            if (stateTimer > 0f) {
                val away = if (perception.playerX >= perception.enemyX) -1f else 1f
                return EnemyDecision(state, away, shouldDodge = true)
            }
            state = EnemyState.CHASE
        }

        if (perception.canSeePlayer && perception.distanceToPlayer <= config.attackRange) {
            if (attackTimer <= 0f) {
                state = EnemyState.ATTACK
                attackTimer = config.attackCooldown
                return EnemyDecision(state, 0f, shouldAttack = true)
            }
            state = EnemyState.ALERT
            stateTimer = config.alertDuration
            return EnemyDecision(state, 0f)
        }
        if (perception.canSeePlayer && perception.distanceToPlayer <= config.detectionRange) {
            state = EnemyState.CHASE
            return EnemyDecision(state, direction(perception.playerX - perception.enemyX))
        }
        if (state == EnemyState.ALERT && stateTimer > 0f) return EnemyDecision(state, 0f)

        state = EnemyState.PATROL
        if (perception.enemyX >= config.patrolMaxX) patrolDirection = -1f
        if (perception.enemyX <= config.patrolMinX) patrolDirection = 1f
        return EnemyDecision(state, patrolDirection)
    }

    fun markHurt() { if (state != EnemyState.DEAD) state = EnemyState.HURT }
    fun markDead() { state = EnemyState.DEAD }
    private fun direction(value: Float) = when {
        value > 0f -> 1f
        value < 0f -> -1f
        else -> 0f
    }
}

data class BossDecision(
    val phase: BossPhase,
    val horizontalDirection: Float,
    val shouldAttack: Boolean,
    val telegraphing: Boolean,
    val attackPattern: BossAttackPattern
)

/** Three escalating, one-way health phases with a telegraph before each attack. */
class BossBrain(
    private val maxHealth: Float,
    private val attackCooldown: Float = 1.5f,
    private val telegraphDuration: Float = 0.45f
) {
    init { require(maxHealth > 0f && attackCooldown >= 0f && telegraphDuration >= 0f) }

    var phase: BossPhase = BossPhase.ONE
        private set
    private var cooldown = 0f
    private var telegraph = 0f

    fun update(health: Float, bossX: Float, playerX: Float, deltaSeconds: Float): BossDecision {
        val dt = deltaSeconds.coerceIn(0f, 0.1f)
        val ratio = (health / maxHealth).coerceIn(0f, 1f)
        phase = when {
            ratio <= 0.25f -> BossPhase.THREE
            ratio <= 0.60f && phase == BossPhase.ONE -> BossPhase.TWO
            else -> phase
        }
        val phaseCooldown = when (phase) {
            BossPhase.ONE -> attackCooldown
            BossPhase.TWO -> attackCooldown * 0.78f
            BossPhase.THREE -> attackCooldown * 0.58f
        }
        val phaseTelegraph = when (phase) {
            BossPhase.ONE -> telegraphDuration
            BossPhase.TWO -> telegraphDuration * 0.78f
            BossPhase.THREE -> telegraphDuration * 0.58f
        }
        cooldown = (cooldown - dt).coerceAtLeast(0f)
        var attacking = false
        if (telegraph > 0f) {
            telegraph = (telegraph - dt).coerceAtLeast(0f)
            if (telegraph == 0f) {
                attacking = true
                cooldown = phaseCooldown
            }
        } else if (cooldown == 0f) {
            if (phaseTelegraph == 0f) {
                attacking = true
                cooldown = phaseCooldown
            } else {
                telegraph = phaseTelegraph
                cooldown = phaseCooldown + phaseTelegraph
            }
        }
        val speed = when (phase) {
            BossPhase.ONE -> 0.7f
            BossPhase.TWO -> 1f
            BossPhase.THREE -> 1.35f
        }
        val direction = when {
            playerX > bossX -> 1f
            playerX < bossX -> -1f
            else -> 0f
        }
        val pattern = when (phase) {
            BossPhase.ONE -> BossAttackPattern.MELEE
            BossPhase.TWO -> BossAttackPattern.DASH
            BossPhase.THREE -> BossAttackPattern.GROUND_SLAM
        }
        return BossDecision(phase, direction * speed, attacking, telegraph > 0f, pattern)
    }
}
