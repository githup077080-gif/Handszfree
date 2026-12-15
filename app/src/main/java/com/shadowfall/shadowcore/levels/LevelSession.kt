package com.shadowfall.shadowcore.levels

enum class LevelStatus { READY, PLAYING, PLAYER_DEAD, COMPLETED }
data class LevelProgress(
    val levelId: String, val status: LevelStatus, val checkpointIndex: Int,
    val deaths: Int, val collectedItems: Set<String>
)

/** Checkpoint, death, collectible and exit progression for one stage. */
class LevelSession(val level: LevelDefinition) {
    var status: LevelStatus = LevelStatus.READY
        private set
    var checkpointIndex: Int = -1
        private set
    var deaths: Int = 0
        private set
    private val collected = linkedSetOf<String>()

    val respawnPosition: Pair<Float, Float>
        get() = if (checkpointIndex >= 0) {
            val point = level.layout.checkpoints[checkpointIndex]
            point.x to point.y
        } else level.layout.playerStartX to level.layout.playerStartY

    fun start() {
        check(status == LevelStatus.READY || status == LevelStatus.PLAYER_DEAD)
        status = LevelStatus.PLAYING
    }
    fun reachCheckpoint(index: Int) {
        check(status == LevelStatus.PLAYING)
        require(index in level.layout.checkpoints.indices)
        if (index > checkpointIndex) checkpointIndex = index
    }
    fun collect(itemId: String): Boolean {
        check(status == LevelStatus.PLAYING)
        require(itemId.isNotBlank())
        return collected.add(itemId)
    }
    fun killPlayer() {
        check(status == LevelStatus.PLAYING)
        deaths++
        status = LevelStatus.PLAYER_DEAD
    }
    fun respawn() {
        check(status == LevelStatus.PLAYER_DEAD)
        status = LevelStatus.PLAYING
    }
    fun reachExit(playerX: Float, playerY: Float, radius: Float = 12f): Boolean {
        check(status == LevelStatus.PLAYING)
        require(radius >= 0f)
        val dx = playerX - level.layout.exitX
        val dy = playerY - level.layout.exitY
        if (dx * dx + dy * dy > radius * radius) return false
        status = LevelStatus.COMPLETED
        return true
    }
    fun snapshot() = LevelProgress(level.id, status, checkpointIndex, deaths, collected.toSet())
}
