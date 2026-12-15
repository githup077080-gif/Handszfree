package com.shadowfall.shadowcore.ai

enum class EnemyState { PATROL, ALERT, CHASE, ATTACK, RECOVER }
class EnemyBrain(private val detectionRange: Float, private val attackRange: Float) {
    var state: EnemyState = EnemyState.PATROL
        private set
    fun update(distanceToPlayer: Float, canSeePlayer: Boolean, attackReady: Boolean) {
        state = when {
            distanceToPlayer <= attackRange && canSeePlayer && attackReady -> EnemyState.ATTACK
            distanceToPlayer <= attackRange && canSeePlayer -> EnemyState.RECOVER
            distanceToPlayer <= detectionRange && canSeePlayer -> EnemyState.CHASE
            canSeePlayer -> EnemyState.ALERT
            else -> EnemyState.PATROL
        }
    }
}
