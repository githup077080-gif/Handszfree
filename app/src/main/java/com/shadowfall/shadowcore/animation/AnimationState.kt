package com.shadowfall.shadowcore.animation

import com.shadowfall.shadowcore.physics.PhysicsBody

enum class CharacterState { IDLE, RUN, JUMP, FALL, ATTACK, HURT, DEATH }

data class AnimationClip(
    val name: String,
    val frameCount: Int,
    val framesPerSecond: Float,
    val looping: Boolean = true,
    val firstFrame: Int = 0
) {
    init {
        require(frameCount > 0) { "Animation must contain at least one frame" }
        require(framesPerSecond > 0f) { "Animation FPS must be positive" }
        require(firstFrame >= 0) { "First frame cannot be negative" }
    }
}

class AnimationPlayer {
    var clip: AnimationClip? = null
        private set
    var currentFrame: Int = 0
        private set
    var isFinished: Boolean = false
        private set
    var playbackSpeed: Float = 1f
        set(value) { field = value.coerceAtLeast(0f) }

    private var elapsed = 0f

    val spriteFrame: Int
        get() = (clip?.firstFrame ?: 0) + currentFrame

    val normalizedTime: Float
        get() {
            val active = clip ?: return 0f
            if (active.frameCount <= 1) return if (isFinished) 1f else 0f
            return currentFrame.toFloat() / (active.frameCount - 1)
        }

    fun play(next: AnimationClip, restart: Boolean = false) {
        if (clip?.name == next.name && !restart) return
        clip = next
        currentFrame = 0
        elapsed = 0f
        isFinished = false
    }

    fun stop() {
        clip = null
        currentFrame = 0
        elapsed = 0f
        isFinished = false
    }

    fun update(deltaSeconds: Float) {
        val active = clip ?: return
        if (isFinished || playbackSpeed == 0f || deltaSeconds <= 0f) return
        elapsed += deltaSeconds.coerceAtMost(0.1f) * playbackSpeed
        val frameDuration = 1f / active.framesPerSecond
        while (elapsed >= frameDuration && !isFinished) {
            elapsed -= frameDuration
            if (currentFrame + 1 < active.frameCount) {
                currentFrame++
            } else if (active.looping) {
                currentFrame = 0
            } else {
                currentFrame = active.frameCount - 1
                elapsed = 0f
                isFinished = true
            }
        }
    }
}

data class CharacterAnimationSet(
    val clips: Map<CharacterState, AnimationClip>
) {
    operator fun get(state: CharacterState): AnimationClip? = clips[state]

    companion object {
        /** Default timing/layout profile. Replace frame ranges with the final sprite-sheet layout. */
        fun standard(): CharacterAnimationSet = CharacterAnimationSet(
            mapOf(
                CharacterState.IDLE to AnimationClip("idle", 6, 6f, true, 0),
                CharacterState.RUN to AnimationClip("run", 8, 12f, true, 6),
                CharacterState.JUMP to AnimationClip("jump", 4, 10f, false, 14),
                CharacterState.FALL to AnimationClip("fall", 2, 6f, true, 18),
                CharacterState.ATTACK to AnimationClip("attack", 6, 14f, false, 20),
                CharacterState.HURT to AnimationClip("hurt", 3, 10f, false, 26),
                CharacterState.DEATH to AnimationClip("death", 8, 8f, false, 29)
            )
        )
    }
}

/**
 * Selects locomotion from physics state and supports one-shot actions.
 * Death is terminal; hurt/attack play to completion before locomotion resumes.
 */
class CharacterAnimationController(
    private val animationSet: CharacterAnimationSet,
    val player: AnimationPlayer = AnimationPlayer(),
    var horizontalSpeedThreshold: Float = 8f
) {
    var state: CharacterState = CharacterState.IDLE
        private set

    private var oneShotState: CharacterState? = null

    fun attack() = startOneShot(CharacterState.ATTACK)
    fun hurt() {
        if (state != CharacterState.DEATH) startOneShot(CharacterState.HURT)
    }
    fun die() {
        oneShotState = CharacterState.DEATH
        transition(CharacterState.DEATH, restart = true)
    }

    fun update(body: PhysicsBody, deltaSeconds: Float) {
        if (state == CharacterState.DEATH) {
            player.update(deltaSeconds)
            return
        }

        val action = oneShotState
        if (action != null) {
            player.update(deltaSeconds)
            if (!player.isFinished) return
            oneShotState = null
        }

        val locomotion = when {
            !body.grounded && body.velocity.y < -horizontalSpeedThreshold -> CharacterState.JUMP
            !body.grounded && body.velocity.y >= -horizontalSpeedThreshold -> CharacterState.FALL
            kotlin.math.abs(body.velocity.x) > horizontalSpeedThreshold -> CharacterState.RUN
            else -> CharacterState.IDLE
        }
        transition(locomotion)
        player.update(deltaSeconds)
    }

    private fun startOneShot(next: CharacterState) {
        if (state == CharacterState.DEATH) return
        oneShotState = next
        transition(next, restart = true)
    }

    private fun transition(next: CharacterState, restart: Boolean = false) {
        val clip = animationSet[next] ?: return
        if (state != next || restart) {
            state = next
            player.play(clip, restart)
        }
    }
}
