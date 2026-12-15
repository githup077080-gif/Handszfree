package com.shadowfall.shadowcore.physics

import kotlin.math.abs
import kotlin.math.ceil

data class Vec2(var x: Float = 0f, var y: Float = 0f) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun times(scale: Float) = Vec2(x * scale, y * scale)
}

/** Axis-aligned rectangle. World coordinates use Y-down: top is the smaller Y value. */
data class Aabb(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    init { require(right >= left && bottom >= top) { "Aabb dimensions cannot be negative" } }
    fun overlaps(other: Aabb): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}

data class PhysicsBody(
    val position: Vec2,
    val velocity: Vec2 = Vec2(),
    var gravityScale: Float = 1f,
    var grounded: Boolean = false,
    var width: Float = 16f,
    var height: Float = 32f,
    var enabled: Boolean = true,
    var collisionLayer: Int = 1,
    var collisionMask: Int = Int.MAX_VALUE
) {
    init { require(width > 0f && height > 0f) { "Body dimensions must be positive" } }
    val bounds: Aabb get() = Aabb(position.x, position.y, position.x + width, position.y + height)
}

data class StaticCollider(
    val bounds: Aabb,
    val collisionLayer: Int = 1,
    val collisionMask: Int = Int.MAX_VALUE,
    var enabled: Boolean = true
)

/** Deterministic AABB world. Positive Y is down; gravity is positive and jumping is negative Y. */
class PhysicsWorld(
    var gravity: Float = 1800f,
    private val maxSubstepDistance: Float = 8f,
    private val maxSubsteps: Int = 32,
    var terminalVelocity: Float = 900f
) {
    fun step(body: PhysicsBody, deltaSeconds: Float, colliders: List<StaticCollider> = emptyList()) {
        if (!body.enabled || deltaSeconds <= 0f) return
        val dt = deltaSeconds.coerceAtMost(0.05f)
        val travel = maxOf(abs(body.velocity.x) * dt,
            abs(body.velocity.y) * dt + 0.5f * abs(gravity * body.gravityScale) * dt * dt)
        val steps = ceil(travel / maxSubstepDistance).toInt().coerceIn(1, maxSubsteps)
        val subDt = dt / steps
        val wasGrounded = body.grounded
        body.grounded = false
        repeat(steps) {
            body.velocity.y = (body.velocity.y + gravity * body.gravityScale * subDt)
                .coerceAtMost(terminalVelocity)
            moveX(body, body.velocity.x * subDt, colliders)
            moveY(body, body.velocity.y * subDt, colliders)
        }
        if (wasGrounded && body.velocity.y >= 0f && !body.grounded) {
            body.grounded = colliders.any { collider ->
                canCollide(body, collider) && abs(body.bounds.bottom - collider.bounds.top) <= 0.001f &&
                    body.bounds.right > collider.bounds.left && body.bounds.left < collider.bounds.right
            }
            if (body.grounded) body.velocity.y = 0f
        }
    }

    private fun canCollide(body: PhysicsBody, collider: StaticCollider) =
        collider.enabled && (body.collisionMask and collider.collisionLayer) != 0 &&
            (collider.collisionMask and body.collisionLayer) != 0

    private fun moveX(body: PhysicsBody, amount: Float, colliders: List<StaticCollider>) {
        if (amount == 0f) return
        body.position.x += amount
        for (collider in colliders) {
            if (!canCollide(body, collider) || !body.bounds.overlaps(collider.bounds)) continue
            body.position.x = if (amount > 0f) collider.bounds.left - body.width else collider.bounds.right
            body.velocity.x = 0f
        }
    }

    private fun moveY(body: PhysicsBody, amount: Float, colliders: List<StaticCollider>) {
        if (amount == 0f) return
        body.position.y += amount
        for (collider in colliders) {
            if (!canCollide(body, collider) || !body.bounds.overlaps(collider.bounds)) continue
            if (amount > 0f) {
                body.position.y = collider.bounds.top - body.height
                body.grounded = true
            } else body.position.y = collider.bounds.bottom
            body.velocity.y = 0f
        }
    }
}

/**
 * Responsive platformer motor with acceleration, ground/air control, friction,
 * coyote time and jump buffering. Input is normalized to -1..1.
 */
class PlayerMotor(
    private val world: PhysicsWorld,
    var runSpeed: Float = 220f,
    var jumpSpeed: Float = 620f,
    var groundAcceleration: Float = 1800f,
    var airAcceleration: Float = 900f,
    var groundFriction: Float = 2200f,
    var airFriction: Float = 250f,
    var coyoteTime: Float = 0.10f,
    var jumpBufferTime: Float = 0.12f
) {
    private var coyoteRemaining = 0f
    private var jumpBufferRemaining = 0f

    fun update(
        body: PhysicsBody,
        inputX: Float,
        jumpPressed: Boolean,
        deltaSeconds: Float,
        colliders: List<StaticCollider> = emptyList()
    ) {
        if (!body.enabled || deltaSeconds <= 0f) return
        val dt = deltaSeconds.coerceAtMost(0.05f)
        val axis = inputX.coerceIn(-1f, 1f)
        val targetSpeed = axis * runSpeed
        if (axis != 0f) {
            val acceleration = if (body.grounded) groundAcceleration else airAcceleration
            body.velocity.x = moveTowards(body.velocity.x, targetSpeed, acceleration * dt)
        } else {
            val friction = if (body.grounded) groundFriction else airFriction
            body.velocity.x = moveTowards(body.velocity.x, 0f, friction * dt)
        }

        if (body.grounded) coyoteRemaining = coyoteTime
        else coyoteRemaining = (coyoteRemaining - dt).coerceAtLeast(0f)
        if (jumpPressed) jumpBufferRemaining = jumpBufferTime
        else jumpBufferRemaining = (jumpBufferRemaining - dt).coerceAtLeast(0f)

        if (jumpBufferRemaining > 0f && coyoteRemaining > 0f) {
            body.velocity.y = -jumpSpeed
            body.grounded = false
            coyoteRemaining = 0f
            jumpBufferRemaining = 0f
        }
        world.step(body, dt, colliders)
    }

    private fun moveTowards(current: Float, target: Float, maxDelta: Float): Float =
        when {
            abs(target - current) <= maxDelta -> target
            current < target -> current + maxDelta
            else -> current - maxDelta
        }
}
