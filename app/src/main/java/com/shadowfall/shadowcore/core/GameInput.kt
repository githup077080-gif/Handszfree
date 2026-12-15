package com.shadowfall.shadowcore.core

/** Thread-safe snapshot of the on-screen game controls. */
data class GameInputSnapshot(
    val left: Boolean = false,
    val right: Boolean = false,
    val jump: Boolean = false,
    val attack: Boolean = false
)

class GameInput {
    @Volatile private var current = GameInputSnapshot()
    fun set(next: GameInputSnapshot) { current = next }
    fun snapshot(): GameInputSnapshot = current
}
