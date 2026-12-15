package com.shadowfall.shadowcore.animation

import com.shadowfall.shadowcore.physics.PhysicsBody
import com.shadowfall.shadowcore.physics.Vec2
import org.junit.Assert.*
import org.junit.Test

class CharacterAnimationTest {
    private val set = CharacterAnimationSet.standard()

    @Test fun idleAndRunAreSelectedFromMovement() {
        val controller = CharacterAnimationController(set)
        val body = PhysicsBody(Vec2(), grounded = true)
        controller.update(body, 1f / 60f)
        assertEquals(CharacterState.IDLE, controller.state)
        body.velocity.x = 100f
        controller.update(body, 1f / 60f)
        assertEquals(CharacterState.RUN, controller.state)
    }

    @Test fun airborneBodySelectsJumpThenFall() {
        val controller = CharacterAnimationController(set)
        val body = PhysicsBody(Vec2(), Vec2(0f, -100f), grounded = false)
        controller.update(body, 1f / 60f)
        assertEquals(CharacterState.JUMP, controller.state)
        body.velocity.y = 100f
        controller.update(body, 1f / 60f)
        assertEquals(CharacterState.FALL, controller.state)
    }

    @Test fun oneShotAttackReturnsToLocomotion() {
        val controller = CharacterAnimationController(set)
        val body = PhysicsBody(Vec2(), grounded = true)
        controller.attack()
        assertEquals(CharacterState.ATTACK, controller.state)
        repeat(30) { controller.update(body, 1f / 30f) }
        assertEquals(CharacterState.IDLE, controller.state)
    }

    @Test fun deathCannotBeInterrupted() {
        val controller = CharacterAnimationController(set)
        val body = PhysicsBody(Vec2(), grounded = true)
        controller.die()
        controller.attack()
        controller.update(body, 0.1f)
        assertEquals(CharacterState.DEATH, controller.state)
    }

    @Test fun nonLoopingClipFinishesAtLastFrame() {
        val player = AnimationPlayer()
        player.play(AnimationClip("death-test", 3, 10f, false, 40))
        player.update(0.5f)
        assertTrue(player.isFinished)
        assertEquals(2, player.currentFrame)
        assertEquals(42, player.spriteFrame)
    }
}
