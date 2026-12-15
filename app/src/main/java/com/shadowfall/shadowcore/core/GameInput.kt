package com.shadowfall.shadowcore.core

/** Thread-safe snapshot of the on-screen game controls. */
data class GameInputSnapshot(
    val left: Boolean = false,
    val right: Boolean = false,
    val jump: Boolean = false,
    val attack: Boolean = false,
    val pause: Boolean = false
)

class GameInput {
    @Volatile private var current = GameInputSnapshot()
    fun set(next: GameInputSnapshot) { current = next }
    fun snapshot(): GameInputSnapshot = current
    fun consumePause(): Boolean {
        val wasPressed = current.pause
        if (wasPressed) current = current.copy(pause = false)
        return wasPressed
    }
}
