package com.shadowfall.shadowcore.physics

data class Vec2(var x: Float = 0f, var y: Float = 0f) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun times(scale: Float) = Vec2(x * scale, y * scale)
}
data class PhysicsBody(val position: Vec2, val velocity: Vec2 = Vec2(), var gravityScale: Float = 1f, var grounded: Boolean = false)
class PhysicsWorld(var gravity: Float = 1800f) {
    fun step(body: PhysicsBody, deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0f, 0.05f)
        if (!body.grounded) body.velocity.y += gravity * body.gravityScale * dt
        body.position.x += body.velocity.x * dt
        body.position.y += body.velocity.y * dt
    }
}
