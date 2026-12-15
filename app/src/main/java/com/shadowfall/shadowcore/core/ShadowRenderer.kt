package com.shadowfall.shadowcore.core

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.shadowfall.shadowcore.ai.RuntimeEnemy
import com.shadowfall.shadowcore.ai.EnemyState
import com.shadowfall.shadowcore.ai.BossAttackPattern
import com.shadowfall.shadowcore.audio.AndroidAudioEngine
import com.shadowfall.shadowcore.audio.AudioBus
import com.shadowfall.shadowcore.audio.AudioChannel
import com.shadowfall.shadowcore.audio.AudioCue
import com.shadowfall.shadowcore.audio.AudioEvent
import com.shadowfall.shadowcore.audio.AudioSettings
import com.shadowfall.shadowcore.animation.CharacterAnimationController
import com.shadowfall.shadowcore.animation.CharacterAnimationSet
import com.shadowfall.shadowcore.animation.CharacterState
import com.shadowfall.shadowcore.levels.LevelDefinition
import com.shadowfall.shadowcore.levels.RuntimeTrap
import com.shadowfall.shadowcore.levels.CampaignProgressStore
import com.shadowfall.shadowcore.levels.ShadowfallCampaign
import com.shadowfall.shadowcore.ui.GameSettings
import com.shadowfall.shadowcore.levels.TrapKind
import com.shadowfall.shadowcore.physics.Aabb
import com.shadowfall.shadowcore.physics.PhysicsBody
import com.shadowfall.shadowcore.physics.PhysicsWorld
import com.shadowfall.shadowcore.physics.PlayerMotor
import com.shadowfall.shadowcore.physics.StaticCollider
import com.shadowfall.shadowcore.physics.Vec2
import com.shadowfall.shadowcore.render.GameTextureRenderer
import com.shadowfall.shadowcore.render.PixelCamera
import com.shadowfall.shadowcore.render.PixelSpriteBatch
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** First playable slice using authored character and World 1 background textures. */
class ShadowRenderer(private val input: GameInput, context: Context, private val level: LevelDefinition, private val settings: GameSettings) : GLSurfaceView.Renderer {
    private val worldThemeIndex = ShadowfallCampaign.worldDefinitions.indexOfFirst { it.name == level.world }.coerceAtLeast(0)
    private val virtualWidth = 320
    private val virtualHeight = 180
    private val camera = PixelCamera(virtualWidth, virtualHeight)
    private var batch: PixelSpriteBatch? = null
    private var textures: GameTextureRenderer? = null
    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var elapsed = 0f
    private var lastFrameNanos = 0L

    private val physics = PhysicsWorld(gravity = 1550f)
    private val platforms = level.layout.platforms.map {
        StaticCollider(Aabb(it.x, it.y, it.x + it.width, it.y + it.height))
    }
    private val ground = StaticCollider(Aabb(0f, 170f, level.layout.width, 190f))
    private val colliders = platforms + ground
    private val player = PhysicsBody(Vec2(level.layout.playerStartX, level.layout.playerStartY),
        width = 14f, height = 22f)
    private val playerAnimation = CharacterAnimationController(CharacterAnimationSet.standard())
    private val difficultyScale = when (settings.difficulty) { "hard" -> 1.18f; "nightmare" -> 1.38f; else -> 1f }
    private val motor = PlayerMotor(physics, runSpeed = 132f * difficultyScale, jumpSpeed = 475f)
    private val enemies = level.layout.enemies.map { RuntimeEnemy(it, difficultyScale) }
    private val runtimeTraps = level.layout.traps.map(::RuntimeTrap)
    private val campaignProgress = CampaignProgressStore(context)
    private var trapDamageCooldown = 0f
    private var checkpointX = level.layout.playerStartX
    private var checkpointY = level.layout.playerStartY
    private var jumpWasDown = false
    private var facing = 1f
    private var deaths = 0
    private var completed = false
    private var paused = false
    private var flashTimer = 0f
    private val combat = CombatSystem()
    private val hitEnemiesThisSwing = mutableSetOf<RuntimeEnemy>()
    private val bossTelegraphAudio = mutableSetOf<RuntimeEnemy>()
    private val alertedEnemies = mutableSetOf<RuntimeEnemy>()
    private var wasAttacking = false
    private val audio = AndroidAudioEngine(
        context.applicationContext,
        AudioBus(AudioSettings(
            masterVolume = settings.masterVolume / 100f,
            musicVolume = settings.musicVolume / 100f,
            sfxVolume = settings.sfxVolume / 100f
        )),
        soundResources = mapOf(
            AudioCue.JUMP to com.shadowfall.shadowcore.R.raw.sfx_jump,
            AudioCue.LAND to com.shadowfall.shadowcore.R.raw.sfx_land,
            AudioCue.HIT to com.shadowfall.shadowcore.R.raw.sfx_hit,
            AudioCue.DEATH to com.shadowfall.shadowcore.R.raw.sfx_death,
            AudioCue.CHECKPOINT to com.shadowfall.shadowcore.R.raw.sfx_checkpoint,
            AudioCue.ATTACK to com.shadowfall.shadowcore.R.raw.sfx_attack,
            AudioCue.COLLECT to com.shadowfall.shadowcore.R.raw.sfx_collect,
            AudioCue.TRAP to com.shadowfall.shadowcore.R.raw.sfx_trap,
            AudioCue.ENEMY_ALERT to com.shadowfall.shadowcore.R.raw.sfx_enemy_alert,
            AudioCue.BOSS_TELEGRAPH to com.shadowfall.shadowcore.R.raw.sfx_enemy_alert,
            AudioCue.BOSS_DEATH to com.shadowfall.shadowcore.R.raw.sfx_boss_death
        ),
        musicResources = mapOf("world_01" to com.shadowfall.shadowcore.R.raw.music_world_01)
    )
    fun pauseAudio() { audio.pause(AudioChannel.MUSIC) }
    fun resumeAudio() { audio.resume(AudioChannel.MUSIC) }
    fun releaseAudio() { audio.release() }

    init { textures = GameTextureRenderer(context); audio.playMusic("world_01", 2f) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glDisable(GLES30.GL_DITHER)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        batch?.release()
        textures?.release()
        batch = PixelSpriteBatch()
        textures?.create()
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
        audio.update(dt)

        GLES30.glClearColor(0.018f, 0.012f, 0.032f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        configurePixelViewport()

        textures?.drawBackground()
        val renderer = batch ?: return
        renderer.begin(virtualWidth, virtualHeight)
        drawParallaxAndAtmosphere(renderer)
        drawWorld(renderer)
        renderer.end()

        drawTexturedPlatforms()
        drawTexturedHazardsAndEnemies()
        drawPlayerTexture()
        renderer.begin(virtualWidth, virtualHeight)
        drawForegroundAtmosphere(renderer)
        drawHud(renderer)
        renderer.end()
    }

    private fun updateGame(dt: Float) {
        if (dt <= 0f || completed) return
        val controls = input.snapshot()
        if (input.consumePause()) {
            paused = !paused
            if (paused) audio.pause(AudioChannel.MUSIC) else audio.resume(AudioChannel.MUSIC)
            audio.play(AudioEvent(AudioCue.UI_CONFIRM, AudioChannel.UI))
        }
        if (paused) return
        val move = (if (controls.right) 1f else 0f) - (if (controls.left) 1f else 0f)
        if (move != 0f) facing = move
        val jumpPressed = controls.jump && !jumpWasDown
        val wasGrounded = player.grounded
        motor.update(player, move, jumpPressed, dt, colliders)
        if (!wasGrounded && player.grounded) audio.play(AudioEvent(AudioCue.LAND))
        if (jumpPressed) audio.play(AudioEvent(AudioCue.JUMP))
        jumpWasDown = controls.jump
        combat.update(dt)
        if (controls.attack && !wasAttacking && combat.beginAttack()) {
            hitEnemiesThisSwing.clear()
            playerAnimation.attack()
            audio.play(AudioEvent(AudioCue.ATTACK))
        }
        wasAttacking = controls.attack
        playerAnimation.update(player, dt)

        trapDamageCooldown = (trapDamageCooldown - dt).coerceAtLeast(0f)
        val hitTrap = trapDamageCooldown <= 0f && runtimeTraps.any { trap ->
            trap.update(player.bounds, elapsed, dt)
        }
        if (hitTrap || player.position.y > 205f) {
            trapDamageCooldown = 0.9f
            audio.play(AudioEvent(AudioCue.TRAP))
            respawn()
        }

        level.layout.checkpoints.forEach { checkpoint ->
            if (player.position.x >= checkpoint.x && checkpoint.x > checkpointX) {
                checkpointX = checkpoint.x
                checkpointY = checkpoint.y - player.height
            }
        }

        enemies.forEach { enemy ->
            if (!enemy.alive) return@forEach
            val result = enemy.update(
                playerX = player.position.x,
                playerY = player.position.y,
                playerAttacking = combat.isAttackActive,
                deltaSeconds = dt
            )
            if (result.telegraphing) {
                if (bossTelegraphAudio.add(enemy)) audio.play(AudioEvent(AudioCue.BOSS_TELEGRAPH))
            } else bossTelegraphAudio.remove(enemy)
            if (result.state == EnemyState.ALERT) {
                if (alertedEnemies.add(enemy)) audio.play(AudioEvent(AudioCue.ENEMY_ALERT))
            } else alertedEnemies.remove(enemy)
            if (combat.isAttackActive && !hitEnemiesThisSwing.contains(enemy)) {
                val attackLeft = if (facing > 0f) player.position.x + player.width else player.position.x - 30f
                val attackRight = if (facing > 0f) player.position.x + player.width + 30f else player.position.x
                val attackBox = Aabb(attackLeft, player.position.y + 2f, attackRight, player.position.y + player.height - 2f)
                val enemyBox = Aabb(enemy.x, enemy.y, enemy.x + 24f, enemy.y + 28f)
                if (attackBox.overlaps(enemyBox)) {
                    hitEnemiesThisSwing.add(enemy)
                    if (enemy.takeDamage()) audio.play(AudioEvent(if (enemy.type.contains("boss", true)) AudioCue.BOSS_DEATH else AudioCue.HIT))
                    else audio.play(AudioEvent(AudioCue.HIT))
                }
            }
            if (result.attackedPlayer && combat.damagePlayer()) {
                audio.play(AudioEvent(AudioCue.HIT))
                playerAnimation.hurt()
                val bossPattern = result.bossAttackPattern
                val knockback = when (bossPattern) {
                    BossAttackPattern.DASH -> 190f
                    BossAttackPattern.GROUND_SLAM -> 75f
                    else -> 115f
                }
                player.velocity.x = if (player.position.x < enemy.x) -knockback else knockback
                player.velocity.y = when (bossPattern) {
                    BossAttackPattern.GROUND_SLAM -> -260f
                    BossAttackPattern.DASH -> -95f
                    else -> -175f
                }
                if (combat.isPlayerDead) respawn()
            }
        }

        val bossGateOpen = level.kind.name != "BOSS" || enemies.none { it.type.contains("boss", true) && it.alive }
        if (player.position.x >= level.layout.exitX - 18f && bossGateOpen && !completed) {
            completed = true
            campaignProgress.markCompleted(level)
            audio.play(AudioEvent(AudioCue.COLLECT, AudioChannel.UI))
            audio.stopMusic(1.5f)
        }
        flashTimer = (flashTimer - dt).coerceAtLeast(0f)
        camera.x += ((player.position.x + 7f) - camera.x) * min(1f, dt * 7f)
        camera.y = 90f
    }

    private fun respawn() {
        deaths++
        combat.restorePlayer()
        audio.play(AudioEvent(AudioCue.DEATH))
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

    /**
     * Low-cost layered silhouettes, drifting embers and localized torch glow.
     * Everything is drawn in the 320x180 virtual resolution to preserve crisp pixels.
     */
    private fun drawParallaxAndAtmosphere(r: PixelSpriteBatch) {
        val tintRed = when (worldThemeIndex) { 0 -> 0.20f; 1 -> 0.025f; 2 -> 0.035f; 3 -> 0.14f; 4 -> 0.10f; 5 -> 0.30f; else -> 0.025f }
        val tintGreen = when (worldThemeIndex) { 0 -> 0.07f; 1 -> 0.10f; 2 -> 0.17f; 3 -> 0.07f; 4 -> 0.20f; 5 -> 0.035f; else -> 0.015f }
        val tintBlue = when (worldThemeIndex) { 0 -> 0.25f; 1 -> 0.28f; 2 -> 0.07f; 3 -> 0.30f; 4 -> 0.38f; 5 -> 0.015f; else -> 0.045f }
        r.rect(0f, 0f, 320f, 180f, tintRed, tintGreen, tintBlue, 0.24f)
        val farDrift = (camera.x * 0.12f) % 360f
        val nearDrift = (camera.x * 0.28f) % 420f

        // Distant castle skyline: slow parallax layer.
        for (i in -1..7) {
            val x = i * 58f - farDrift
            val h = 20f + ((i * 17 + 31) % 4) * 7f
            r.rect(x, 108f - h, 34f, h + 72f, 0.035f, 0.025f, 0.065f, 0.48f)
            r.rect(x + 8f, 101f - h, 4f, 9f, 0.055f, 0.035f, 0.085f, 0.5f)
            r.rect(x + 22f, 96f - h, 4f, 13f, 0.055f, 0.035f, 0.085f, 0.5f)
        }

        // Closer broken walls create a second depth plane.
        for (i in -1..8) {
            val x = i * 49f - nearDrift
            val h = 10f + ((i * 13 + 19) % 3) * 8f
            r.rect(x, 145f - h, 28f, h + 35f, 0.055f, 0.035f, 0.075f, 0.38f)
            r.rect(x + 5f, 140f - h, 3f, 7f, 0.08f, 0.045f, 0.09f, 0.42f)
        }

        // Animated torch glow, built from soft transparent pixel layers.
        val flicker = 0.82f + 0.18f * sin(elapsed * 7.3f)
        val torchX = sx(148f)
        val torchY = sy(112f)
        r.rect(torchX - 19f, torchY - 25f, 38f, 48f, 0.62f, 0.18f, 0.055f, 0.045f * flicker)
        r.rect(torchX - 12f, torchY - 17f, 24f, 33f, 0.92f, 0.32f, 0.08f, 0.075f * flicker)
        r.rect(torchX - 6f, torchY - 9f, 12f, 19f, 1f, 0.62f, 0.20f, 0.12f * flicker)

        // Deterministic embers: no random allocations and no particle objects per frame.
        val particleCount = when (settings.graphics) { "low" -> 6; "medium" -> 14; "ultra" -> 32; else -> 22 }
        repeat(particleCount) { i ->
            val speed = 3f + (i % 5) * 1.35f
            val px = ((i * 47f + elapsed * speed) % 336f) - 8f
            val baseY = (i * 29f) % 166f
            val py = (baseY - elapsed * (5f + i % 4) + 180f) % 180f
            val shimmer = 0.35f + 0.35f * (0.5f + 0.5f * sin(elapsed * 3f + i))
            val size = if (i % 6 == 0) 2.5f else 1.5f
            r.rect(px, py, size, size, 1f, 0.38f + (i % 3) * 0.12f, 0.12f, shimmer)
        }

        // Cold blue motes contrast with the warm embers.
        if (settings.graphics != "low") repeat(if (settings.graphics == "ultra") 16 else 9) { i ->
            val px = ((i * 71f - elapsed * (2f + i % 3)) % 334f + 334f) % 334f
            val py = (i * 37f + sin(elapsed * 0.8f + i * 2f) * 8f) % 176f
            r.rect(px, py, 2f, 2f, 0.42f, 0.55f, 1f, 0.24f)
        }
    }

    /** Subtle foreground fog and edge darkening, kept below the HUD draw pass. */
    private fun drawForegroundAtmosphere(r: PixelSpriteBatch) {
        val fogPulse = 0.5f + 0.5f * sin(elapsed * 0.55f)
        r.rect(0f, 158f, 320f, 22f, 0.16f, 0.13f, 0.24f, 0.10f + fogPulse * 0.035f)
        r.rect(0f, 168f, 320f, 12f, 0.045f, 0.035f, 0.075f, 0.22f)
        r.rect(0f, 0f, 7f, 180f, 0.012f, 0.008f, 0.025f, 0.22f)
        r.rect(313f, 0f, 7f, 180f, 0.012f, 0.008f, 0.025f, 0.22f)
        if (flashTimer > 0f) {
            val alpha = (flashTimer / 0.28f).coerceIn(0f, 1f) * 0.20f
            r.rect(0f, 0f, 320f, 180f, 0.85f, 0.08f, 0.12f, alpha)
        }
    }

    private fun drawWorld(r: PixelSpriteBatch) {
        // Platforms, hazards and exit remain data-driven; background is a real image asset.
        // Platform and ground artwork is drawn from authored PNG textures after the
        // primitive hazard pass, so level geometry remains data-driven.


        val exitX = level.layout.exitX
        worldRect(r, exitX, 116f, 18f, 54f, 0.23f, 0.08f, 0.35f)
        worldRect(r, exitX + 4f, 120f, 10f, 46f, 0.70f, 0.35f, 0.95f, 0.8f)
        worldRect(r, exitX + 7f, 136f, 4f, 4f, 1f, 0.82f, 0.35f)

    }

    private fun drawTexturedPlatforms() {
        val textureRenderer = textures ?: return
        val left = camera.x - virtualWidth / 2f - 64f
        val right = camera.x + virtualWidth / 2f + 64f
        level.layout.platforms.forEach { p ->
            if (p.x + p.width < left || p.x > right) return@forEach
            textureRenderer.drawPlatform(
                sx(p.x), sy(p.y), camera.worldToScreenSize(p.width),
                camera.worldToScreenSize(p.height)
            )
        }
        textureRenderer.drawPlatform(
            sx(0f), sy(170f), camera.worldToScreenSize(level.layout.width),
            camera.worldToScreenSize(20f)
        )
    }

    /** Authored trap and enemy sprites, culled outside the camera view. */
    private fun drawTexturedHazardsAndEnemies() {
        val textureRenderer = textures ?: return
        val left = camera.x - virtualWidth / 2f - 48f
        val right = camera.x + virtualWidth / 2f + 48f
        level.layout.traps.forEach { trap ->
            if (trap.x + trap.width < left || trap.x > right) return@forEach
            val variant = when (trap.kind) {
                TrapKind.SPIKES -> 0
                TrapKind.SWINGING_BLADE -> 1
                TrapKind.FIRE_JET -> 2
                TrapKind.FALLING_BLOCK, TrapKind.CRUMBLING_FLOOR -> 3
            }
            val visualWidth = max(22f, trap.width + 8f)
            val visualHeight = if (trap.kind == TrapKind.FALLING_BLOCK) 30f else 25f
            val lift = if (trap.kind == TrapKind.FIRE_JET) 12f + 3f * sin(elapsed * 8f) else 5f
            textureRenderer.drawTrap(
                sx(trap.x - 4f), sy(trap.y - lift),
                camera.worldToScreenSize(visualWidth),
                camera.worldToScreenSize(visualHeight), variant, elapsed
            )
        }
        enemies.forEach { enemy ->
            if (!enemy.alive || enemy.x !in (left - 40f)..(right + 40f)) return@forEach
            if (enemy.type.contains("boss", true)) {
                textureRenderer.drawDemonBoss(
                    sx(enemy.x) - 16f, sy(enemy.y) - 30f, 42f, 40f,
                    flipX = enemy.facing < 0f
                )
            } else {
                val variant = when {
                    enemy.type.endsWith("_4") -> 2
                    enemy.type.endsWith("_3") -> 1
                    else -> 0
                }
                textureRenderer.drawEnemy(
                    sx(enemy.x) - 13f, sy(enemy.y) - 24f, 28f, 30f,
                    variant = variant, flipX = enemy.facing < 0f, frame = (elapsed * 5f).toInt()
                )
            }
        }
    }

    private fun drawPlayerTexture() {
        val row = when (playerAnimation.state) {
            CharacterState.IDLE -> 0
            CharacterState.RUN -> 1
            CharacterState.JUMP, CharacterState.FALL -> 2
            CharacterState.ATTACK, CharacterState.HURT, CharacterState.DEATH -> 3
        }
        // The current authored player atlas is a 4-column, 4-row sheet.
        // AnimationPlayer supplies frame timing; the state selects the atlas row.
        val frame = playerAnimation.player.currentFrame.coerceIn(0, 3)
        val x = sx(player.position.x) - 9f
        val y = sy(player.position.y) - 15f
        textures?.drawPlayer(x, y, 34f, 40f, frame, row, facing < 0f)
    }

    private fun drawHud(r: PixelSpriteBatch) {
        r.rect(5f, 5f, 98f, 15f, 0.025f, 0.018f, 0.04f, 0.88f)
        r.rect(286f, 5f, 29f, 15f, 0.025f, 0.018f, 0.04f, 0.88f)
        r.rect(294f, 9f, 3f, 7f, 0.92f, 0.85f, 0.98f)
        r.rect(301f, 9f, 3f, 7f, 0.92f, 0.85f, 0.98f)
        r.rect(9f, 9f, 8f, 7f, 0.75f, 0.12f, 0.18f)
        repeat(combat.maximumHealth) { i -> r.rect(21f + i * 8f, 9f, 5f, 7f,
            if (i < combat.playerHealth) 0.82f else 0.18f,
            if (i < combat.playerHealth) 0.18f else 0.12f, 0.20f) }
        val boss = enemies.firstOrNull { it.type.contains("boss", true) && it.alive }
        if (boss != null) {
            r.rect(205f, 5f, 110f, 15f, 0.025f, 0.018f, 0.04f, 0.9f)
            r.rect(210f, 9f, 100f, 4f, 0.20f, 0.06f, 0.09f, 1f)
            val bossHealthRatio = boss.health / 8f
            val bossColor = when (boss.currentBossPhase) {
                com.shadowfall.shadowcore.ai.BossPhase.ONE -> floatArrayOf(0.75f, 0.16f, 0.18f)
                com.shadowfall.shadowcore.ai.BossPhase.TWO -> floatArrayOf(0.92f, 0.34f, 0.08f)
                com.shadowfall.shadowcore.ai.BossPhase.THREE -> floatArrayOf(1f, 0.05f, 0.22f)
                else -> floatArrayOf(0.75f, 0.16f, 0.18f)
            }
            r.rect(210f, 9f, 100f * bossHealthRatio, 4f, bossColor[0], bossColor[1], bossColor[2], 1f)
            if (boss.isBossTelegraphing) {
                r.rect(210f, 16f, 100f, 2f, 1f, 0.72f, 0.12f, 0.95f)
            }
        }
        r.rect(51f, 9f, 45f, 2f, 0.34f, 0.22f, 0.42f)
        val progress = (player.position.x / level.layout.width).coerceIn(0f, 1f)
        r.rect(51f, 9f, 45f * progress, 2f, 0.75f, 0.38f, 0.92f, 1f)
        drawButton(r, 8f, 132f, 48f, 40f, 0.28f, 0.20f, 0.38f)
        drawButton(r, 62f, 132f, 48f, 40f, 0.28f, 0.20f, 0.38f)
        drawButton(r, 184f, 132f, 52f, 40f, 0.42f, 0.12f, 0.20f)
        drawButton(r, 246f, 132f, 68f, 40f, 0.18f, 0.30f, 0.48f)
        r.rect(25f, 147f, 12f, 3f, 0.92f, 0.85f, 0.98f)
        r.rect(77f, 147f, 17f, 3f, 0.92f, 0.85f, 0.98f)
        r.rect(90f, 141f, 4f, 15f, 0.92f, 0.85f, 0.98f)
        r.rect(204f, 142f, 12f, 12f, 0.98f, 0.72f, 0.46f)
        r.rect(267f, 143f, 25f, 5f, 0.82f, 0.92f, 1f)
        r.rect(277f, 136f, 5f, 20f, 0.82f, 0.92f, 1f)
        if (paused) {
            r.rect(70f, 55f, 180f, 58f, 0.035f, 0.02f, 0.065f, 0.96f)
            r.rect(112f, 77f, 96f, 4f, 0.88f, 0.72f, 1f, 1f)
            r.rect(150f, 67f, 20f, 4f, 1f, 0.70f, 0.30f, 1f)
        }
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
