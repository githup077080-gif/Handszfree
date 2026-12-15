package com.shadowfall.shadowcore.animation

enum class CharacterState { IDLE, RUN, JUMP, FALL, ATTACK, HURT, DEATH }
data class AnimationClip(val name: String, val frameCount: Int, val framesPerSecond: Float, val looping: Boolean = true) {
    init { require(frameCount > 0); require(framesPerSecond > 0f) }
}
class AnimationPlayer {
    var clip: AnimationClip? = null
        private set
    var currentFrame: Int = 0
        private set
    private var elapsed = 0f
    fun play(next: AnimationClip, restart: Boolean = false) {
        if (clip?.name == next.name && !restart) return
        clip = next; currentFrame = 0; elapsed = 0f
    }
    fun update(deltaSeconds: Float) {
        val active = clip ?: return
        elapsed += deltaSeconds.coerceIn(0f, 0.1f)
        val duration = 1f / active.framesPerSecond
        while (elapsed >= duration) {
            elapsed -= duration
            if (currentFrame + 1 < active.frameCount) currentFrame++
            else if (active.looping) currentFrame = 0
            else { currentFrame = active.frameCount - 1; elapsed = 0f; break }
        }
    }
}
