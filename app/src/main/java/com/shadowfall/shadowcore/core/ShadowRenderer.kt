package com.shadowfall.shadowcore.core

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.shadowfall.shadowcore.ai.EnemyBrain
import com.shadowfall.shadowcore.ai.EnemyConfig
import com.shadowfall.shadowcore.ai.EnemyPerception
import com.shadowfall.shadowcore.ai.EnemyState
import com.shadowfall.shadowcore.levels.ShadowfallCampaign
import com.shadowfall.shadowcore.levels.TrapKind
import com.shadowfall.shadowcore.physics.Aabb
import com.shadowfall.shadowcore.physics.PhysicsBody
import com.shadowfall.shadowcore.physics.PhysicsWorld
import com.shadowfall.shadowcore.physics.PlayerMotor
import com.shadowfall.shadowcore.physics.StaticCollider
import com.shadowfall.shadowcore.physics.Vec2
import com.shadowfall.shadowcore.render.PixelCamera
import com.shadowfall.shadowcore.render.PixelSpriteBatch
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * First playable SHADOWFALL slice: real physics, touch movement, jumping,
 * a patrol enemy, hazards, checkpoint respawn, exit trigger and pixel camera.
 */
class ShadowRenderer(private val input: GameInput) : GLSurfaceView.Renderer {
    private val virtualWidth = 320
    private val virtualHeight = 180
    private val camera = PixelCamera(virtualWidth, virtualHeight)
    private var batch: PixelSpriteBatch? = null
    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var elapsed = 0f
    private var lastFrameNanos = 0L

    private val level = ShadowfallCampaign.level(0, 1)!!
    private val physics = PhysicsWorld(gravity = 1550f)
    private val platforms = level.layout.platforms.map {
        StaticCollider(Aabb(it.x, it.y, it.x + it.width, it.y + it.height))
    }
    private val ground = StaticCollider(Aabb(0f, 170f, level.layout.width, 190f))
    private val colliders = platforms + ground
    private val player = PhysicsBody(
        Vec2(level.layout.playerStartX, level.layout.playerStartY),
        width = 14f, height = 22f
    )
    private val motor = PlayerMotor(physics, runSpeed = 132f, jumpSpeed = 475f)
    private val enemyBrain = EnemyBrain(EnemyConfig(
        detectionRange = 150f, attackRange = 25f, moveSpeed = 48f,
        patrolMinX = 205f, patrolMaxX = 315f, attackCooldown = 1.1f
    ))
    private var enemyX = 260f
    private var enemyAlive = true
    private var enemyFacing = -1f
    private var checkpointX = level.layout.playerStartX
    private var checkpointY = level.layout.playerStartY
    private var jumpWasDown = false
    private var facing = 1f
    private var deaths = 0
    private var completed = false
    private var flashTimer = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glDisable(GLES30.GL_DITHER)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        batch?.release()
        batch = PixelSpriteBatch()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        configurePixelViewport()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0f else
            ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNanos = now
        elapsed += dt
        updateGame(dt)

        GLES30.glClearColor(0.018f, 0.012f, 0.032f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        configurePixelViewport()
        val renderer = batch ?: return
        renderer.begin(virtualWidth, virtualHeight)
        drawWorld(renderer)
        drawHud(renderer)
        renderer.end()
    }

    private fun updateGame(dt: Float) {
        if (dt <= 0f || completed) return
        val controls = input.snapshot()
        val move = (if (controls.right) 1f else 0f) - (if (controls.left) 1f else 0f)
        if (move != 0f) facing = move
        motor.update(player, move, controls.jump && !jumpWasDown, dt, colliders)
        jumpWasDown = controls.jump

        // Hazards reset the player to the latest checkpoint.
        val hitTrap = level.layout.traps.any { trap ->
            player.bounds.overlaps(Aabb(trap.x, trap.y, trap.x + trap.width, trap.y + trap.height))
        }
        if (hitTrap || player.position.y > 205f) respawn()

        // Checkpoint activation is persistent for this run.
        level.layout.checkpoints.forEach { checkpoint ->
            if (player.position.x >= checkpoint.x && checkpoint.x > checkpointX) {
                checkpointX = checkpoint.x
                checkpointY = checkpoint.y - player.height
            }
        }

        if (enemyAlive) {
            val distance = abs(player.position.x - enemyX)
            val decision = enemyBrain.update(
                EnemyPerception(enemyX, player.position.x, distance, distance < 150f),
                dt
            )
            enemyFacing = decision.horizontalDirection
            if (decision.state == EnemyState.PATROL || decision.state == EnemyState.CHASE) {
                enemyX = (enemyX + decision.horizontalDirection * 48f * dt)
                    .coerceIn(205f, 315f)
            }
            if (controls.attack && distance < 39f && abs(player.position.y - 128f) < 34f) {
                enemyBrain.markDead()
                enemyAlive = false
            }
            if (distance < 15f && abs(player.position.y - 128f) < 25f &&
                decision.state == EnemyState.ATTACK) respawn()
        }

        if (player.position.x >= level.layout.exitX - 18f) completed = true
        flashTimer = (flashTimer - dt).coerceAtLeast(0f)
        camera.x += ((player.position.x + 7f) - camera.x) * min(1f, dt * 7f)
        camera.y = 90f
    }

    private fun respawn() {
        deaths++
        player.position.x = checkpointX
        player.position.y = checkpointY
        player.velocity.x = 0f
        player.velocity.y = 0f
        player.grounded = false
        flashTimer = 0.28f
    }

    private fun configurePixelViewport() {
        val scale = minOf(surfaceWidth / virtualWidth, surfaceHeight / virtualHeight).coerceAtLeast(1)
        val viewportWidth = (virtualWidth * scale).coerceAtMost(surfaceWidth)
        val viewportHeight = (virtualHeight * scale).coerceAtMost(surfaceHeight)
        GLES30.glViewport((surfaceWidth - viewportWidth) / 2,
            (surfaceHeight - viewportHeight) / 2, viewportWidth, viewportHeight)
    }

    private fun sx(x: Float) = camera.worldToScreenX(x)
    private fun sy(y: Float) = camera.worldToScreenY(y)
    private fun worldRect(r: PixelSpriteBatch, x: Float, y: Float, w: Float, h: Float,
                          red: Float, green: Float, blue: Float, alpha: Float = 1f) {
        r.rect(sx(x), sy(y), camera.worldToScreenSize(w), camera.worldToScreenSize(h),
            red, green, blue, alpha)
    }

    private fun drawWorld(r: PixelSpriteBatch) {
        r.rect(0f, 0f, 320f, 180f, 0.025f, 0.018f, 0.05f)
        // Layered distant silhouettes create depth while retaining crisp pixel edges.
        for (i in -1..5) {
            val base = i * 118f - (camera.x * 0.12f % 118f)
            r.rect(base, 42f, 42f, 92f, 0.065f, 0.035f, 0.09f)
            r.rect(base + 9f, 26f, 24f, 18f, 0.085f, 0.04f, 0.11f)
            r.rect(base + 17f, 12f, 8f, 16f, 0.11f, 0.045f, 0.12f)
        }
        // Blood moon and drifting embers.
        r.rect(246f, 18f, 28f, 28f, 0.28f, 0.055f, 0.12f, 0.75f)
        for (i in 0 until 18) {
            val x = (i * 53f + elapsed * (7f + i % 4 * 3f)) % 320f
            val y = 30f + (i * 31f % 115f)
            r.rect(x, y, 1.5f, 1.5f, 0.85f, 0.19f, 0.23f, 0.75f)
        }

        // Platforms and stone ground from the actual level definition.
        level.layout.platforms.forEachIndexed { index, p ->
            worldRect(r, p.x, p.y, p.width, p.height, 0.20f, 0.12f, 0.16f)
            worldRect(r, p.x, p.y, p.width, 3f, 0.48f, 0.25f, 0.22f)
            if (index % 2 == 0) worldRect(r, p.x + 8f, p.y + 5f, 5f, 2f, 0.30f, 0.22f, 0.25f)
        }
        worldRect(r, 0f, 170f, level.layout.width, 20f, 0.13f, 0.075f, 0.11f)
        worldRect(r, 0f, 170f, level.layout.width, 3f, 0.48f, 0.23f, 0.20f)

        // Trap silhouettes are driven by the stage data.
        level.layout.traps.forEach { trap ->
            val color = when (trap.kind) {
                TrapKind.SPIKES -> floatArrayOf(0.72f, 0.72f, 0.78f)
                TrapKind.FALLING_BLOCK -> floatArrayOf(0.40f, 0.23f, 0.28f)
                TrapKind.SWINGING_BLADE -> floatArrayOf(0.72f, 0.78f, 0.86f)
                TrapKind.FIRE_JET -> floatArrayOf(0.95f, 0.22f, 0.08f)
                TrapKind.CRUMBLING_FLOOR -> floatArrayOf(0.48f, 0.27f, 0.20f)
            }
            worldRect(r, trap.x, trap.y, trap.width, trap.height, color[0], color[1], color[2])
            if (trap.kind == TrapKind.SPIKES || trap.kind == TrapKind.SWINGING_BLADE) {
                for (i in 0..3) worldRect(r, trap.x + i * 6f, trap.y - 5f, 3f, 5f,
                    color[0], color[1], color[2])
            }
            if (trap.kind == TrapKind.FIRE_JET) {
                val flame = 0.55f + 0.35f * sin(elapsed * 8f)
                worldRect(r, trap.x + 5f, trap.y - 12f * flame, trap.width - 10f,
                    12f * flame, 1f, 0.20f, 0.025f, 0.9f)
            }
        }

        // Exit gate.
        val exitX = level.layout.exitX
        worldRect(r, exitX, 116f, 18f, 54f, 0.23f, 0.08f, 0.35f)
        worldRect(r, exitX + 4f, 120f, 10f, 46f, 0.70f, 0.35f, 0.95f, 0.8f)
        worldRect(r, exitX + 7f, 136f, 4f, 4f, 1f, 0.82f, 0.35f)

        // Patrol enemy.
        if (enemyAlive) {
            worldRect(r, enemyX - 7f, 136f, 14f, 17f, 0.30f, 0.045f, 0.10f)
            worldRect(r, enemyX - 5f, 130f, 10f, 9f, 0.46f, 0.07f, 0.13f)
            worldRect(r, enemyX + enemyFacing * 2f - 3f, 133f, 2f, 2f, 1f, 0.75f, 0.28f)
            worldRect(r, enemyX - 5f, 151f, 4f, 3f, 0.12f, 0.04f, 0.08f)
            worldRect(r, enemyX + 1f, 151f, 4f, 3f, 0.12f, 0.04f, 0.08f)
        }

        // Player silhouette with cloak, face, and animated footstep accents.
        val px = player.position.x
        val py = player.position.y
        worldRect(r, px + 2f, py + 4f, 10f, 17f, 0.10f, 0.075f, 0.16f)
        worldRect(r, px + 3f, py, 8f, 9f, 0.77f, 0.65f, 0.55f)
        worldRect(r, px + if (facing > 0f) 9f else 2f, py + 3f, 2f, 2f, 0.92f, 0.20f, 0.20f)
        worldRect(r, px + 1f, py + 7f, 12f, 9f, 0.28f, 0.045f, 0.10f)
        worldRect(r, px + 1f, py + 17f, 5f, 5f, 0.12f, 0.07f, 0.12f)
        worldRect(r, px + 8f, py + 17f, 5f, 5f, 0.12f, 0.07f, 0.12f)
        if (flashTimer > 0f) worldRect(r, px - 2f, py - 2f, 18f, 26f, 1f, 0.15f, 0.12f, 0.3f)
    }

    private fun drawHud(r: PixelSpriteBatch) {
        // Compact status strip.
        r.rect(5f, 5f, 98f, 15f, 0.025f, 0.018f, 0.04f, 0.88f)
        r.rect(9f, 9f, 8f, 7f, 0.75f, 0.12f, 0.18f)
        repeat(3) { i -> r.rect(21f + i * 8f, 9f, 5f, 7f,
            if (i < max(0, 3 - deaths % 4)) 0.82f else 0.18f,
            if (i < max(0, 3 - deaths % 4)) 0.18f else 0.12f, 0.20f) }
        r.rect(51f, 9f, 45f, 2f, 0.34f, 0.22f, 0.42f)
        val progress = (player.position.x / level.layout.width).coerceIn(0f, 1f)
        r.rect(51f, 9f, 45f * progress, 2f, 0.75f, 0.38f, 0.92f)

        // Large touch targets, drawn over the world.
        drawButton(r, 8f, 132f, 48f, 40f, 0.28f, 0.20f, 0.38f)
        drawButton(r, 62f, 132f, 48f, 40f, 0.28f, 0.20f, 0.38f)
        drawButton(r, 184f, 132f, 52f, 40f, 0.42f, 0.12f, 0.20f)
        drawButton(r, 246f, 132f, 68f, 40f, 0.18f, 0.30f, 0.48f)
        // Simple directional glyphs.
        r.rect(25f, 147f, 12f, 3f, 0.92f, 0.85f, 0.98f)
        r.rect(77f, 147f, 17f, 3f, 0.92f, 0.85f, 0.98f)
        r.rect(90f, 141f, 4f, 15f, 0.92f, 0.85f, 0.98f)
        r.rect(204f, 142f, 12f, 12f, 0.98f, 0.72f, 0.46f)
        r.rect(267f, 143f, 25f, 5f, 0.82f, 0.92f, 1f)
        r.rect(277f, 136f, 5f, 20f, 0.82f, 0.92f, 1f)
        if (completed) {
            r.rect(70f, 55f, 180f, 58f, 0.10f, 0.055f, 0.17f, 0.96f)
            r.rect(94f, 75f, 132f, 4f, 0.85f, 0.65f, 1f)
            r.rect(130f, 87f, 60f, 3f, 1f, 0.72f, 0.30f)
        }
    }

    private fun drawButton(r: PixelSpriteBatch, x: Float, y: Float, w: Float, h: Float,
                           red: Float, green: Float, blue: Float) {
        r.rect(x, y, w, h, red, green, blue, 0.58f)
        r.rect(x, y, w, 2f, red + 0.18f, green + 0.18f, blue + 0.18f, 0.8f)
    }
}
