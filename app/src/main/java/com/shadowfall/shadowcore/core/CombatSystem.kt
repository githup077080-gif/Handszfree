package com.shadowfall.shadowcore.core

/** Deterministic combat timing and player survivability, independent of rendering. */
class CombatSystem(
    val maximumHealth: Int = 3,
    private val attackDuration: Float = 0.22f,
    private val attackCooldown: Float = 0.38f,
    private val damageInvulnerability: Float = 0.85f
) {
    var playerHealth: Int = maximumHealth
        private set
    var attackRemaining: Float = 0f
        private set
    var invulnerabilityRemaining: Float = 0f
        private set
    private var attackCooldownRemaining: Float = 0f

    val isAttackActive: Boolean get() = attackRemaining > 0f
    val isPlayerInvulnerable: Boolean get() = invulnerabilityRemaining > 0f
    val isPlayerDead: Boolean get() = playerHealth <= 0

    fun update(deltaSeconds: Float) {
        val dt = deltaSeconds.coerceAtLeast(0f)
        attackRemaining = (attackRemaining - dt).coerceAtLeast(0f)
        attackCooldownRemaining = (attackCooldownRemaining - dt).coerceAtLeast(0f)
        invulnerabilityRemaining = (invulnerabilityRemaining - dt).coerceAtLeast(0f)
    }

    fun beginAttack(): Boolean {
        if (attackCooldownRemaining > 0f || isPlayerDead) return false
        attackRemaining = attackDuration
        attackCooldownRemaining = attackCooldown
        return true
    }

    /** Returns true only when damage was actually applied. */
    fun damagePlayer(amount: Int = 1): Boolean {
        if (amount <= 0 || isPlayerDead || isPlayerInvulnerable) return false
        playerHealth = (playerHealth - amount).coerceAtLeast(0)
        invulnerabilityRemaining = damageInvulnerability
        return true
    }

    fun restorePlayer() {
        playerHealth = maximumHealth
        invulnerabilityRemaining = 0f
        attackRemaining = 0f
        attackCooldownRemaining = 0f
    }
}
