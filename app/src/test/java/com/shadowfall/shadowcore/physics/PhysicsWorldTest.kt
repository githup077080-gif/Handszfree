package com.shadowfall.shadowcore.physics

import org.junit.Assert.*
import org.junit.Test

class PhysicsWorldTest {
    private val floor = StaticCollider(Aabb(-500f, 100f, 500f, 120f))
    private val wall = StaticCollider(Aabb(50f, 0f, 70f, 100f))

    @Test fun fallingBodyLandsOnFloor() {
        val body = PhysicsBody(Vec2(10f, 75f), Vec2(0f, 100f), width = 10f, height = 20f)
        PhysicsWorld().step(body, 0.05f, listOf(floor))
        assertEquals(80f, body.position.y, 0.001f)
        assertTrue(body.grounded)
        assertEquals(0f, body.velocity.y, 0.001f)
    }

    @Test fun movingBodyStopsAtWall() {
        val body = PhysicsBody(Vec2(10f, 20f), Vec2(1000f, 0f), gravityScale = 0f, width = 10f, height = 20f)
        PhysicsWorld().step(body, 0.1f, listOf(wall))
        assertTrue("body must stop before wall", body.position.x + body.width <= wall.bounds.left + 0.001f)
        assertEquals(0f, body.velocity.x, 0.001f)
    }

    @Test fun risingBodyHitsCeiling() {
        val ceiling = StaticCollider(Aabb(0f, 0f, 100f, 10f))
        val body = PhysicsBody(Vec2(20f, 20f), Vec2(0f, -300f), gravityScale = 0f, width = 10f, height = 10f)
        PhysicsWorld().step(body, 0.1f, listOf(ceiling))
        assertEquals(10f, body.position.y, 0.001f)
        assertEquals(0f, body.velocity.y, 0.001f)
    }

    @Test fun collisionMasksCanDisableContact() {
        val body = PhysicsBody(Vec2(10f, 75f), Vec2(0f, 100f), width = 10f, height = 20f, collisionMask = 2)
        PhysicsWorld().step(body, 0.05f, listOf(floor))
        assertTrue(body.position.y > 80f)
        assertFalse(body.grounded)
    }

    @Test fun touchingEdgesAreNotOverlapping() {
        assertFalse(Aabb(0f, 0f, 10f, 10f).overlaps(Aabb(10f, 0f, 20f, 10f)))
    }

    @Test fun gravityMovesBodyDownward() {
        val body = PhysicsBody(Vec2(0f, 0f))
        PhysicsWorld().step(body, 0.05f)
        assertTrue(body.position.y > 0f)
        assertTrue(body.velocity.y > 0f)
    }
}
