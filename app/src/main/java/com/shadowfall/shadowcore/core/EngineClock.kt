package com.shadowfall.shadowcore.core

/** Fixed-step simulation clock with bounded catch-up to avoid a spiral of death. */
class EngineClock(
    val fixedDeltaSeconds: Double = 1.0 / 60.0,
    private val maxStepsPerFrame: Int = 5
) {
    private var previousNanos = 0L
    private var accumulator = 0.0
    data class TickResult(val steps: Int, val interpolationAlpha: Double, val frameDelta: Double)

    fun reset(nowNanos: Long = System.nanoTime()) { previousNanos = nowNanos; accumulator = 0.0 }

    fun advance(nowNanos: Long = System.nanoTime(), onFixedUpdate: (Double) -> Unit): TickResult {
        if (previousNanos == 0L) reset(nowNanos)
        val frameDelta = ((nowNanos - previousNanos) / 1_000_000_000.0).coerceIn(0.0, 0.25)
        previousNanos = nowNanos
        accumulator += frameDelta
        var steps = 0
        while (accumulator >= fixedDeltaSeconds && steps < maxStepsPerFrame) {
            onFixedUpdate(fixedDeltaSeconds)
            accumulator -= fixedDeltaSeconds
            steps++
        }
        if (steps == maxStepsPerFrame && accumulator >= fixedDeltaSeconds) accumulator %= fixedDeltaSeconds
        return TickResult(steps, accumulator / fixedDeltaSeconds, frameDelta)
    }
}
