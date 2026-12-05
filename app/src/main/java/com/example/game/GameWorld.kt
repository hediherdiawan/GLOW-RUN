package com.example.game

import com.example.data.PlayerProgress
import com.example.game.ai.AiAutopilotEngine
import com.example.game.model.AiSettings
import com.example.game.model.AiState
import com.example.game.model.AuraId
import com.example.game.model.BackpackId
import com.example.game.model.BossType
import com.example.game.model.CharacterId
import com.example.game.model.CostumeId
import com.example.game.model.EnemyType
import com.example.game.model.GameMode
import com.example.game.model.HudSnapshot
import com.example.game.model.ItemType
import com.example.game.model.PlayerAnimState
import com.example.game.model.TimeOfDay
import com.example.game.model.WeaponType
import com.example.game.model.WeatherType
import com.example.game.model.WorldId
import com.example.game.world.BossEntity
import com.example.game.world.CollectibleEntity
import com.example.game.world.EnemyEntity
import com.example.game.world.ObstacleEntity
import com.example.game.world.ObstacleKind
import com.example.game.world.ParticleEntity
import com.example.game.world.PointLightEntity
import com.example.game.world.ProjectileEntity
import com.example.game.world.SceneryProp
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

interface GameFeedbackListener {
    fun onFootstep()
    fun onJump(isDouble: Boolean)
    fun onSlide()
    fun onDash()
    fun onShoot(weapon: WeaponType)
    fun onExplosion(x: Float, z: Float, intensity: Float)
    fun onPickup(item: ItemType)
    fun onHit()
    fun onBossSpawn(boss: BossType)
    fun onBossDefeat()
    fun onVictory()
    fun onInCombatChanged(inCombat: Boolean)
}

class GameWorld(private val feedback: GameFeedbackListener? = null) {
    companion object {
        val LANES = AiAutopilotEngine.LANES
        const val TRACK_CHUNK_LEN = 24f
    }

    // Pools
    val obstacles = List(48) { ObstacleEntity() }
    val collectibles = List(96) { CollectibleEntity() }
    val enemies = List(24) { EnemyEntity() }
    val projectiles = List(72) { ProjectileEntity() }
    val particles = List(280) { ParticleEntity() }
    val pointLights = List(16) { PointLightEntity() }
    val sceneryProps = List(84) { SceneryProp() }
    val boss = BossEntity()

    val trackChunkZs = FloatArray(7) { it * TRACK_CHUNK_LEN }

    // Player physical state
    var playerX = 0f
    var playerY = 0f
    var playerZ = 0f
    var targetLaneIndex = 2
    var velY = 0f
    var forwardSpeed = 16f
    var isGrounded = true
    var canDoubleJump = true
    var slideTimer = 0f
    var dashTimer = 0f
    var dashCooldown = 0f
    var wallRunTimer = 0f
    var ziplineTimer = 0f
    var grappleTimer = 0f
    var recoilTimer = 0f
    var hitReactionTimer = 0f
    var invulnTimer = 0f
    var animState = PlayerAnimState.IDLE
    var animTime = 0f
    var aimPitch = 0f
    var aimYaw = 0f

    // Player stats & loadout
    var character = CharacterId.PIP
    var costume = CostumeId.CLASSIC
    var backpack = BackpackId.AERO_PACK
    var aura = AuraId.CYAN_PULSE
    var currentWeapon = WeaponType.PLASMA_BLASTER
    var weaponLevels = List(8) { 1 }
    var health = 100f
    var maxHealth = 100f
    var armor = 50f
    var maxArmor = 50f
    var skillCharge = 1f
    var score = 0L
    var coinsRun = 0
    var gemsRun = 0
    var xpRun = 0
    var combo = 0
    var comboTimer = 0f
    var enemiesDefeatedRun = 0
    var bossesDefeatedRun = 0
    var bossRushStage = 0

    // Power-up timers
    var shieldTimer = 0f
    var jetpackTimer = 0f
    var speedShoesTimer = 0f
    var powerGlovesTimer = 0f
    var regenTimer = 0f
    var droneTimer = 0f
    var droneShootTimer = 0f
    var ufoTimer = 0f
    var timeFreezeTimer = 0f
    var invincibilityTimer = 0f
    var slowMoTimer = 0f
    var hitFlash = 0f
    var lightningFlash = 0f

    // World & Mode
    var world = WorldId.FUTURE_CITY
    var mode = GameMode.ENDLESS_RUN
    var timeOfDay = TimeOfDay.AUTO_CYCLE
    var weather = WeatherType.CLEAR
    var worldTime = 0f
    var timeAttackRemaining = 90f
    var isPaused = false
    var isHubPreview = true
    var isGameOver = false
    var isVictory = false

    // Combat & Input
    private var fireCooldown = 0f
    private var isManualFiring = false
    private var footstepTimer = 0f
    private var spawnAheadZ = 20f
    private var nextBossZ = 240f
    private var lastCombatFlag = false
    private var weatherSpawnTimer = 0f
    private var rng = Random(42L)

    // AI Autopilot
    val aiEngine = AiAutopilotEngine()
    var aiSettings = AiSettings()
    var aiDecisionState = AiState.RUN
    var aiThreatText = ""
    var manualOverrideTimer = 0f

    fun startHubPreview(progress: PlayerProgress, timeChoice: TimeOfDay) {
        isHubPreview = true
        isPaused = false
        isGameOver = false
        isVictory = false
        applyProgress(progress, timeChoice)
        clearAllPools()
        resetPlayerTransforms()
        populateInitialScenery()
        animState = PlayerAnimState.IDLE
    }

    fun startRun(progress: PlayerProgress, timeChoice: TimeOfDay, ai: AiSettings) {
        isHubPreview = false
        isPaused = false
        isGameOver = false
        isVictory = false
        aiSettings = ai
        applyProgress(progress, timeChoice)
        clearAllPools()
        resetPlayerTransforms()

        val seed = if (mode == GameMode.DAILY_CHALLENGE) {
            System.currentTimeMillis() / 86_400_000L
        } else {
            System.nanoTime()
        }
        rng = Random(seed)

        score = 0L
        coinsRun = 0
        gemsRun = 0
        xpRun = 0
        combo = 0
        comboTimer = 0f
        enemiesDefeatedRun = 0
        bossesDefeatedRun = 0
        bossRushStage = 0
        timeAttackRemaining = 90f
        skillCharge = 1f
        slowMoTimer = 0f
        hitFlash = 0f
        lightningFlash = 0f
        manualOverrideTimer = 0f
        spawnAheadZ = 26f
        nextBossZ = when (mode) {
            GameMode.BOSS_RUSH -> 65f
            GameMode.ADVENTURE -> 210f
            GameMode.COMBAT_CHALLENGE -> 180f
            else -> 260f
        }
        forwardSpeed = when (mode) {
            GameMode.TIME_ATTACK -> 20f
            GameMode.BOSS_RUSH -> 15f
            else -> 16.5f
        } * character.speedBonus

        populateInitialScenery()
        while (spawnAheadZ < 130f) {
            spawnChunkContent(spawnAheadZ)
            spawnAheadZ += 20f
        }
        animState = PlayerAnimState.RUNNING
    }

    private fun applyProgress(progress: PlayerProgress, timeChoice: TimeOfDay) {
        character = progress.selectedCharacter
        costume = progress.selectedCostume
        backpack = progress.selectedBackpack
        aura = progress.selectedAura
        currentWeapon = progress.selectedWeapon
        weaponLevels = progress.weaponLevels
        world = progress.selectedWorld
        mode = progress.selectedMode
        timeOfDay = timeChoice
        weather = world.defaultWeather
        maxHealth = 100f + character.hpBonus + (progress.healthUpgradeLevel - 1) * 20f
        health = maxHealth
        maxArmor = 45f + (progress.armorUpgradeLevel - 1) * 18f
        armor = maxArmor
    }

    private fun resetPlayerTransforms() {
        playerX = 0f
        playerY = 0f
        playerZ = 0f
        targetLaneIndex = 2
        velY = 0f
        isGrounded = true
        canDoubleJump = true
        slideTimer = 0f
        dashTimer = 0f
        dashCooldown = 0f
        wallRunTimer = 0f
        ziplineTimer = 0f
        grappleTimer = 0f
        shieldTimer = 0f
        jetpackTimer = 0f
        speedShoesTimer = 0f
        powerGlovesTimer = 0f
        regenTimer = 0f
        droneTimer = 0f
        ufoTimer = 0f
        timeFreezeTimer = 0f
        invincibilityTimer = 0f
        for (i in trackChunkZs.indices) {
            trackChunkZs[i] = (i - 1) * TRACK_CHUNK_LEN
        }
    }

    private fun clearAllPools() {
        obstacles.forEach { it.active = false }
        collectibles.forEach { it.active = false }
        enemies.forEach { it.active = false }
        projectiles.forEach { it.active = false }
        particles.forEach { it.active = false }
        pointLights.forEach { it.active = false }
        sceneryProps.forEach { it.active = false }
        boss.active = false
    }

    private fun populateInitialScenery() {
        var z = -12f
        while (z < 150f) {
            spawnSceneryRow(z)
            z += 12f
        }
    }

    // Manual input commands
    fun moveLane(delta: Int, fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview) return
        if (fromManual) triggerManualOverride()
        targetLaneIndex = (targetLaneIndex + delta).coerceIn(0, 4)
    }

    fun jump(fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview) return
        if (fromManual) triggerManualOverride()
        if (isGrounded || wallRunTimer > 0f) {
            velY = 12.6f
            isGrounded = false
            canDoubleJump = true
            slideTimer = 0f
            wallRunTimer = 0f
            animState = PlayerAnimState.JUMPING
            feedback?.onJump(false)
            spawnBurst(playerX, playerY + 0.1f, playerZ, 8, auraColor(0), 2.5f)
        } else if (canDoubleJump) {
            velY = 11.4f
            canDoubleJump = false
            slideTimer = 0f
            animState = PlayerAnimState.DOUBLE_JUMP
            feedback?.onJump(true)
            spawnBurst(playerX, playerY, playerZ, 12, 0.2f, 0.95f, 1f, 3.8f)
        }
    }

    fun slide(fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview) return
        if (fromManual) triggerManualOverride()
        if (!isGrounded && velY > -14f) {
            velY = -16f // fast slam down into slide
        }
        slideTimer = 0.72f
        animState = PlayerAnimState.SLIDING
        feedback?.onSlide()
    }

    fun dash(fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview) return
        if (fromManual) triggerManualOverride()
        if (dashCooldown <= 0f) {
            dashTimer = 0.34f
            dashCooldown = 1.6f
            invulnTimer = maxOf(invulnTimer, 0.38f)
            animState = PlayerAnimState.DASH
            feedback?.onDash()
            spawnBurst(playerX, playerY + 0.7f, playerZ, 16, 0f, 0.95f, 1f, 5.5f)
        }
    }

    fun setFiring(firing: Boolean, fromManual: Boolean = true) {
        if (fromManual && firing) triggerManualOverride()
        isManualFiring = firing
    }

    fun triggerSkill(fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview) return
        if (fromManual) triggerManualOverride()
        if (skillCharge < 1f) return
        skillCharge = 0f
        shieldTimer = maxOf(shieldTimer, 5.5f)
        slowMoTimer = 0.75f
        // Radial Nova Blast!
        addPointLight(playerX, playerY + 1.5f, playerZ + 2f, 0.2f, 0.95f, 1f, 6.5f, 3.0f)
        spawnBurst(playerX, playerY + 1f, playerZ, 44, 0.1f, 0.95f, 1f, 12f)
        feedback?.onExplosion(playerX, playerZ, 1.0f)
        for (e in enemies) {
            if (e.active && abs(e.z - playerZ) < 28f) {
                damageEnemy(e, 110f)
            }
        }
        if (boss.active && abs(boss.z - playerZ) < 42f) {
            damageBoss(160f)
        }
    }

    fun cycleWeapon() {
        val values = WeaponType.entries
        val next = (currentWeapon.ordinal + 1) % values.size
        currentWeapon = values[next]
    }

    private fun triggerManualOverride() {
        if (aiSettings.active) {
            manualOverrideTimer = 2.6f
        }
    }

    fun step(rawDt: Float) {
        val cappedDt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += cappedDt

        if (isHubPreview) {
            animTime += cappedDt
            animState = PlayerAnimState.IDLE
            return
        }
        if (isPaused || isGameOver || isVictory) {
            updateParticles(cappedDt * 0.4f)
            updatePointLights(cappedDt)
            return
        }

        // Slow-motion cinematic time scaling
        val timeScale = if (slowMoTimer > 0f) {
            slowMoTimer = (slowMoTimer - cappedDt).coerceAtLeast(0f)
            0.34f
        } else 1.0f
        val dt = cappedDt * timeScale

        // Cooldowns & timers
        fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        dashTimer = (dashTimer - dt).coerceAtLeast(0f)
        dashCooldown = (dashCooldown - dt).coerceAtLeast(0f)
        slideTimer = (slideTimer - dt).coerceAtLeast(0f)
        wallRunTimer = (wallRunTimer - dt).coerceAtLeast(0f)
        ziplineTimer = (ziplineTimer - dt).coerceAtLeast(0f)
        grappleTimer = (grappleTimer - dt).coerceAtLeast(0f)
        recoilTimer = (recoilTimer - dt).coerceAtLeast(0f)
        hitReactionTimer = (hitReactionTimer - dt).coerceAtLeast(0f)
        invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        hitFlash = (hitFlash - cappedDt * 2.4f).coerceAtLeast(0f)
        lightningFlash = (lightningFlash - cappedDt * 3.5f).coerceAtLeast(0f)
        manualOverrideTimer = (manualOverrideTimer - cappedDt).coerceAtLeast(0f)

        shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
        jetpackTimer = (jetpackTimer - dt).coerceAtLeast(0f)
        speedShoesTimer = (speedShoesTimer - dt).coerceAtLeast(0f)
        powerGlovesTimer = (powerGlovesTimer - dt).coerceAtLeast(0f)
        regenTimer = (regenTimer - dt).coerceAtLeast(0f)
        droneTimer = (droneTimer - dt).coerceAtLeast(0f)
        ufoTimer = (ufoTimer - dt).coerceAtLeast(0f)
        timeFreezeTimer = (timeFreezeTimer - dt).coerceAtLeast(0f)

        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) combo = 0
        }

        if (regenTimer > 0f) {
            health = (health + 10f * dt).coerceAtMost(maxHealth)
        } else if (mode != GameMode.SURVIVAL && health < maxHealth) {
            health = (health + 0.6f * dt).coerceAtMost(maxHealth)
        }
        skillCharge = (skillCharge + 0.055f * dt).coerceAtMost(1f)

        if (mode == GameMode.TIME_ATTACK) {
            timeAttackRemaining -= cappedDt
            if (timeAttackRemaining <= 0f) {
                timeAttackRemaining = 0f
                isVictory = true
                animState = PlayerAnimState.VICTORY
                feedback?.onVictory()
                return
            }
        }

        // Dynamic World Transitions in Endless Run
        if (mode == GameMode.ENDLESS_RUN) {
            val worldIdx = ((playerZ / 360f).toInt()) % WorldId.entries.size
            val nextWorld = WorldId.entries[worldIdx]
            if (nextWorld != world) {
                world = nextWorld
                weather = nextWorld.defaultWeather
            }
        }

        // Storm lightning
        if (weather == WeatherType.STORM && rng.nextFloat() < 0.008f) {
            lightningFlash = 1.0f
        }

        // 1. Evaluate AI Autopilot
        var aiShoot = false
        var hasAiAim = false
        if (aiSettings.active) {
            val dec = aiEngine.evaluate(
                dt = dt,
                settings = aiSettings,
                manualOverrideActive = manualOverrideTimer > 0f,
                playerX = playerX,
                playerY = playerY,
                playerZ = playerZ,
                playerVelY = velY,
                forwardSpeed = forwardSpeed,
                isGrounded = isGrounded,
                isSliding = slideTimer > 0f,
                canDoubleJump = canDoubleJump,
                dashCooldown = dashCooldown,
                skillCharge = skillCharge,
                hp = health,
                maxHp = maxHealth,
                armor = armor,
                maxArmor = maxArmor,
                activeShieldTime = shieldTimer,
                currentWeapon = currentWeapon,
                obstacles = obstacles,
                collectibles = collectibles,
                enemies = enemies,
                projectiles = projectiles,
                boss = boss,
                victoryReached = isVictory
            )
            aiDecisionState = dec.state
            aiThreatText = dec.threatDescription
            if (manualOverrideTimer <= 0f) {
                if (aiSettings.fullAutopilot || aiSettings.autoDodgeOnly) {
                    targetLaneIndex = dec.desiredLaneIndex
                }
                if (dec.requestJump) jump(fromManual = false)
                if (dec.requestSlide) slide(fromManual = false)
                if (dec.requestDash) dash(fromManual = false)
                if (dec.requestSkill) triggerSkill(fromManual = false)
                dec.recommendedWeapon?.let { currentWeapon = it }
            } else {
                if (dec.requestJump) jump(fromManual = false)
                if (dec.requestSlide) slide(fromManual = false)
                if (dec.requestDash) dash(fromManual = false)
            }
            aiShoot = dec.requestShoot
            if (dec.hasAimTarget) {
                hasAiAim = true
                val dx = dec.aimTargetX - playerX
                val dy = dec.aimTargetY - (playerY + 1.0f)
                val dz = (dec.aimTargetZ - playerZ).coerceAtLeast(2f)
                aimYaw = kotlin.math.atan2(dx, dz)
                aimPitch = kotlin.math.atan2(dy, dz)
            }
        }
        if (!hasAiAim) {
            // Auto-orient aim toward closest forward enemy if nearby
            var nearEnemy: EnemyEntity? = null
            var bestDz = 44f
            for (e in enemies) {
                if (e.active && e.z > playerZ && e.z - playerZ < bestDz) {
                    bestDz = e.z - playerZ
                    nearEnemy = e
                }
            }
            if (nearEnemy != null) {
                aimYaw = kotlin.math.atan2(nearEnemy.x - playerX, bestDz)
                aimPitch = kotlin.math.atan2(nearEnemy.y + 0.8f - (playerY + 1.0f), bestDz)
            } else if (boss.active) {
                val bdz = (boss.z - playerZ).coerceAtLeast(4f)
                aimYaw = kotlin.math.atan2(boss.x - playerX, bdz)
                aimPitch = kotlin.math.atan2(boss.y + 2.0f - (playerY + 1.0f), bdz)
            } else {
                aimYaw *= 0.85f
                aimPitch *= 0.85f
            }
        }

        // 2. Forward & Lateral Movement
        val distBoost = (playerZ / 1600f).coerceAtMost(0.45f)
        val baseSpeed = (16.5f * character.speedBonus) * (1f + distBoost)
        val mult = (if (speedShoesTimer > 0f) 1.35f else 1f) *
            (if (dashTimer > 0f) 1.65f else 1f) *
            (if (ufoTimer > 0f) 1.28f else 1f)
        forwardSpeed = baseSpeed * mult
        playerZ += forwardSpeed * dt
        score += (forwardSpeed * dt * (1f + combo * 0.1f)).toLong()

        val targetX = LANES[targetLaneIndex]
        playerX += (targetX - playerX) * (14f * dt).coerceAtMost(1f)

        // 3. Vertical & Parkour Physics
        var floorY = 0f
        // Check elevated platforms
        for (obs in obstacles) {
            if (!obs.active) continue
            if (obs.kind == ObstacleKind.MOVING_PLATFORM &&
                abs(obs.z - playerZ) < obs.depth * 0.55f &&
                abs(obs.x - playerX) < obs.width * 0.55f &&
                playerY >= obs.y + obs.height - 0.55f
            ) {
                floorY = maxOf(floorY, obs.y + obs.height)
            }
        }

        if (ufoTimer > 0f || jetpackTimer > 0f) {
            val cruiseY = 3.2f + sin(worldTime * 3.5f) * 0.25f
            playerY += (cruiseY - playerY) * (6f * dt).coerceAtMost(1f)
            velY = 0f
            isGrounded = false
            spawnBurst(playerX, playerY + 0.1f, playerZ - 0.3f, 1, 1f, 0.55f, 0.12f, 1.8f)
        } else if (ziplineTimer > 0f) {
            playerY += (3.8f - playerY) * (10f * dt).coerceAtMost(1f)
            velY = 0f
            isGrounded = false
            spawnBurst(playerX, playerY + 1.5f, playerZ, 1, 0f, 0.95f, 1f, 1.6f)
        } else if (grappleTimer > 0f) {
            velY = 4.2f
            playerY += velY * dt
            isGrounded = false
        } else if (wallRunTimer > 0f) {
            playerY += (2.1f - playerY) * (8f * dt).coerceAtMost(1f)
            velY = 0f
            isGrounded = false
        } else {
            velY -= 31.0f * dt
            playerY += velY * dt
            if (playerY <= floorY) {
                playerY = floorY
                velY = 0f
                isGrounded = true
                canDoubleJump = true
            } else {
                isGrounded = false
            }
        }

        // Footsteps audio
        if (isGrounded && slideTimer <= 0f) {
            footstepTimer -= dt * (forwardSpeed / 16f)
            if (footstepTimer <= 0f) {
                footstepTimer = 0.24f
                feedback?.onFootstep()
            }
        }

        // 4. Shooting & Mini Drone
        if (isManualFiring || aiShoot) {
            tryShoot()
        }
        if (droneTimer > 0f) {
            droneShootTimer -= dt
            if (droneShootTimer <= 0f) {
                droneShootTimer = 0.32f
                fireProjectile(
                    fromPlayer = true,
                    x = playerX + 1.1f,
                    y = playerY + 1.9f,
                    z = playerZ + 0.5f,
                    vx = sin(aimYaw) * 72f,
                    vy = sin(aimPitch) * 72f,
                    vz = forwardSpeed + 72f,
                    damage = 18f,
                    weapon = WeaponType.DUAL_PISTOLS
                )
            }
        }

        // 5. Scroll Track Chunks & Spawn Procedural Content
        for (i in trackChunkZs.indices) {
            if (trackChunkZs[i] < playerZ - TRACK_CHUNK_LEN * 1.5f) {
                val maxZ = trackChunkZs.max()
                trackChunkZs[i] = maxZ + TRACK_CHUNK_LEN
                spawnSceneryRow(trackChunkZs[i])
            }
        }

        while (spawnAheadZ < playerZ + 125f) {
            if (!boss.active && playerZ >= nextBossZ) {
                spawnBoss()
                nextBossZ += if (mode == GameMode.BOSS_RUSH) 160f else 320f
            } else {
                spawnChunkContent(spawnAheadZ)
            }
            spawnAheadZ += 18f
        }

        // 6. Update Obstacles, Collectibles, Enemies, Boss, Projectiles, Particles
        updateObstacles(dt)
        updateCollectibles(dt)
        updateEnemies(dt)
        updateBoss(dt)
        updateProjectiles(dt)
        updateWeatherParticles(dt)
        updateParticles(dt)
        updatePointLights(cappedDt)

        val inCombat = boss.active || enemies.any { it.active && it.z - playerZ in 0f..55f }
        if (inCombat != lastCombatFlag) {
            lastCombatFlag = inCombat
            feedback?.onInCombatChanged(inCombat)
        }

        // 7. Update Animation State
        animTime += dt
        animState = when {
            hitReactionTimer > 0f -> PlayerAnimState.HIT
            ufoTimer > 0f -> PlayerAnimState.UFO
            ziplineTimer > 0f -> PlayerAnimState.ZIPLINE
            wallRunTimer > 0f -> PlayerAnimState.WALL_RUN
            dashTimer > 0f -> PlayerAnimState.DASH
            slideTimer > 0f -> PlayerAnimState.SLIDING
            !isGrounded -> if (!canDoubleJump) PlayerAnimState.DOUBLE_JUMP else PlayerAnimState.JUMPING
            recoilTimer > 0f -> PlayerAnimState.SHOOTING
            else -> PlayerAnimState.RUNNING
        }
    }

    private fun tryShoot() {
        if (fireCooldown > 0f) return
        val lvl = weaponLevels.getOrElse(currentWeapon.ordinal) { 1 }
        val dmgMult = (1f + (lvl - 1) * 0.16f) * (if (powerGlovesTimer > 0f) 1.55f else 1f)
        val dmg = currentWeapon.baseDamage * dmgMult
        fireCooldown = currentWeapon.fireInterval
        recoilTimer = 0.16f

        val speed = forwardSpeed + currentWeapon.projectileSpeed
        val vx = sin(aimYaw) * currentWeapon.projectileSpeed
        val vy = sin(aimPitch) * currentWeapon.projectileSpeed

        if (currentWeapon.isDual) {
            fireProjectile(true, playerX - 0.42f, playerY + 1.0f, playerZ + 0.9f, vx, vy, speed, dmg, currentWeapon)
            fireProjectile(true, playerX + 0.42f, playerY + 1.0f, playerZ + 0.9f, vx, vy, speed, dmg, currentWeapon)
        } else {
            fireProjectile(true, playerX + 0.38f, playerY + 1.02f, playerZ + 1.0f, vx, vy, speed, dmg, currentWeapon)
        }

        val c = currentWeapon.color
        addPointLight(playerX + 0.4f, playerY + 1.1f, playerZ + 1.2f, c[0], c[1], c[2], 3.8f, 9f)
        spawnBurst(playerX + 0.38f, playerY + 1.02f, playerZ + 1.25f, 6, c[0], c[1], c[2], 3.5f)
        feedback?.onShoot(currentWeapon)
    }

    private fun fireProjectile(
        fromPlayer: Boolean,
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        damage: Float,
        weapon: WeaponType?
    ) {
        val p = projectiles.firstOrNull { !it.active } ?: return
        p.active = true
        p.fromPlayer = fromPlayer
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.damage = damage
        p.life = if (fromPlayer) 1.6f else 3.2f
        if (weapon != null) {
            p.radius = weapon.beamWidth * 2.2f
            p.splashRadius = weapon.splashRadius
            p.isFreeze = weapon.isFreeze
            p.isChain = weapon.isChain
            p.isBeam = weapon.isBeam
            p.r = weapon.color[0]; p.g = weapon.color[1]; p.b = weapon.color[2]
        } else {
            p.radius = 0.48f
            p.splashRadius = 0f
            p.isFreeze = false; p.isChain = false; p.isBeam = false
            p.r = 1f; p.g = 0.2f; p.b = 0.42f
        }
    }

    private fun updateObstacles(dt: Float) {
        val freezeScale = if (timeFreezeTimer > 0f) 0.35f else 1.0f
        for (obs in obstacles) {
            if (!obs.active) continue
            if (obs.z < playerZ - 14f) {
                obs.active = false
                continue
            }
            if (obs.vx != 0f) {
                obs.x += obs.vx * dt * freezeScale
                if (obs.x > 3.3f || obs.x < -3.3f) obs.vx = -obs.vx
            }
            if (obs.kind == ObstacleKind.FALLING_ROCK) {
                if (obs.z - playerZ < 24f && obs.y > 0f) {
                    obs.y = (obs.y - 14f * dt * freezeScale).coerceAtLeast(0f)
                }
            }

            // Player interaction / collision
            val dz = abs(obs.z - playerZ)
            val dx = abs(obs.x - playerX)
            if (dz < obs.depth * 0.5f + 0.45f && dx < obs.width * 0.5f + 0.42f) {
                when (obs.kind) {
                    ObstacleKind.RAMP -> {
                        if (playerY < 2.2f) {
                            velY = 14.5f
                            isGrounded = false
                            canDoubleJump = true
                            feedback?.onJump(true)
                        }
                    }
                    ObstacleKind.WALL_RUN_PANEL -> {
                        if (wallRunTimer <= 0f) {
                            wallRunTimer = 1.4f
                            canDoubleJump = true
                        }
                    }
                    ObstacleKind.ZIPLINE_RAIL -> {
                        if (playerY > 1.4f && ziplineTimer <= 0f) {
                            ziplineTimer = 1.7f
                        }
                    }
                    ObstacleKind.GRAPPLE_ANCHOR -> {
                        if (grappleTimer <= 0f) {
                            grappleTimer = 0.65f
                            canDoubleJump = true
                        }
                    }
                    ObstacleKind.MOVING_PLATFORM -> {
                        // handled in floorY
                    }
                    ObstacleKind.HIGH_BEAM -> {
                        val playerTop = playerY + if (slideTimer > 0f) 0.72f else 1.65f
                        if (playerTop > obs.y && playerY < obs.y + obs.height) {
                            applyPlayerDamage(16f)
                            obs.active = false
                        }
                    }
                    else -> {
                        val playerTop = playerY + if (slideTimer > 0f) 0.72f else 1.65f
                        if (playerTop > obs.y && playerY < obs.y + obs.height - 0.15f) {
                            applyPlayerDamage(18f)
                            obs.active = false
                        }
                    }
                }
            }
        }
    }

    private fun updateCollectibles(dt: Float) {
        for (c in collectibles) {
            if (!c.active) continue
            if (c.z < playerZ - 8f) {
                c.active = false
                continue
            }
            c.spin += dt * 3.2f
            c.bobPhase += dt * 4.0f

            // Magnet attraction when close (stronger when speed shoes/UFO active)
            val dx = playerX - c.x
            val dy = (playerY + 0.85f) - c.y
            val dz = playerZ - c.z
            val distSq = dx * dx + dy * dy + dz * dz
            val magnetRadius = if (ufoTimer > 0f || jetpackTimer > 0f) 36f else 10.5f
            if (distSq < magnetRadius) {
                val pull = 12f * dt
                c.x += dx * pull
                c.y += dy * pull
                c.z += dz * pull
            }
            if (distSq < 1.65f) {
                collectItem(c.type)
                spawnBurst(c.x, c.y, c.z, 10, c.type.color[0], c.type.color[1], c.type.color[2], 4f)
                c.active = false
            }
        }
    }

    private fun collectItem(item: ItemType) {
        feedback?.onPickup(item)
        xpRun += 8
        when (item) {
            ItemType.GOLDEN_ORB -> { coinsRun += 5; score += 50L }
            ItemType.BLUE_CRYSTAL -> { gemsRun += 1; score += 140L }
            ItemType.PURPLE_GEM -> { gemsRun += 3; score += 260L }
            ItemType.RAINBOW_CORE -> { gemsRun += 6; coinsRun += 25; score += 600L; skillCharge = (skillCharge + 0.4f).coerceAtMost(1f) }
            ItemType.JETPACK -> { jetpackTimer = 6.0f }
            ItemType.ENERGY_SHIELD -> { shieldTimer = 8.0f }
            ItemType.SPEED_SHOES -> { speedShoesTimer = 7.0f }
            ItemType.POWER_GLOVES -> { powerGlovesTimer = 9.0f }
            ItemType.HEALTH_POTION -> { health = (health + 38f).coerceAtMost(maxHealth) }
            ItemType.ARMOR_CRYSTAL -> { armor = (armor + 35f).coerceAtMost(maxArmor) }
            ItemType.REGEN_CORE -> { regenTimer = 10.0f }
            ItemType.MINI_DRONE -> { droneTimer = 12.0f }
            ItemType.UFO_TRANSFORM -> { ufoTimer = 7.5f; invulnTimer = maxOf(invulnTimer, 7.5f) }
            ItemType.TIME_FREEZE -> {
                timeFreezeTimer = 6.5f
                if (mode == GameMode.TIME_ATTACK) timeAttackRemaining += 8f
            }
            ItemType.INVINCIBILITY -> { invincibilityTimer = 6.5f }
        }
    }

    private fun updateEnemies(dt: Float) {
        val freezeScale = if (timeFreezeTimer > 0f) 0.25f else 1.0f
        for (e in enemies) {
            if (!e.active) continue
            if (e.z < playerZ - 10f) {
                e.active = false
                continue
            }
            e.animPhase += dt * 4.5f
            e.hitFlash = (e.hitFlash - dt * 5f).coerceAtLeast(0f)
            e.freezeTimer = (e.freezeTimer - dt).coerceAtLeast(0f)
            val eScale = freezeScale * (if (e.freezeTimer > 0f) 0.35f else 1f)

            if (e.vx != 0f) {
                e.x += e.vx * dt * eScale
                if (e.x > 3.2f || e.x < -3.2f) e.vx = -e.vx
            }
            // Hovering drones bob
            if (e.type == EnemyType.DRONE) {
                e.y = 1.6f + sin(e.animPhase) * 0.35f
            }

            // Enemy firing
            val distZ = e.z - playerZ
            if (distZ in 8f..52f) {
                e.attackTimer -= dt * eScale
                e.isCharging = e.attackTimer < 0.45f
                if (e.attackTimer <= 0f) {
                    e.attackTimer = 1.9f + rng.nextFloat() * 1.1f
                    val dx = playerX - e.x
                    val dy = (playerY + 0.9f) - (e.y + 0.9f)
                    val len = kotlin.math.sqrt(dx * dx + dy * dy + distZ * distZ).coerceAtLeast(1f)
                    val pSpeed = 24f
                    fireProjectile(
                        fromPlayer = false,
                        x = e.x, y = e.y + 0.9f, z = e.z - 0.8f,
                        vx = (dx / len) * pSpeed,
                        vy = (dy / len) * pSpeed,
                        vz = forwardSpeed - 18f,
                        damage = e.type.damage,
                        weapon = null
                    )
                }
            }

            // Body collision with player
            if (abs(e.z - playerZ) < 1.0f && abs(e.x - playerX) < 1.0f && abs(e.y - playerY) < 1.5f) {
                if (dashTimer > 0f || invincibilityTimer > 0f) {
                    damageEnemy(e, 150f)
                } else {
                    applyPlayerDamage(e.type.damage)
                    damageEnemy(e, 80f)
                }
            }
        }
    }

    private fun spawnBoss() {
        val bType = if (mode == GameMode.BOSS_RUSH) {
            BossType.entries[bossRushStage % BossType.entries.size]
        } else {
            world.bossType
        }
        boss.active = true
        boss.type = bType
        boss.maxHp = bType.maxHp * (1f + bossesDefeatedRun * 0.25f)
        boss.hp = boss.maxHp
        boss.phase = 1
        boss.x = 0f
        boss.y = if (bType == BossType.MECHA_DRAGON || bType == BossType.COSMIC_GUARDIAN) 2.2f else 0f
        boss.z = playerZ + 38f
        boss.attackCooldown = 2.0f
        boss.activeAttack = 0
        boss.attackTimer = 0f
        boss.weakPointExposed = false
        boss.defeatSlowMoDone = false
        feedback?.onBossSpawn(bType)
        addPointLight(boss.x, boss.y + 2.5f, boss.z, bType.glowColor[0], bType.glowColor[1], bType.glowColor[2], 6.0f, 1.5f)
    }

    private fun updateBoss(dt: Float) {
        if (!boss.active) return
        boss.animTime += dt
        boss.hitFlash = (boss.hitFlash - dt * 5f).coerceAtLeast(0f)

        // Boss paces ahead of player!
        val desiredZ = playerZ + 34f
        boss.z += (desiredZ - boss.z) * (10f * dt).coerceAtMost(1f)
        boss.x += (sin(boss.animTime * 1.15f) * 2.8f - boss.x) * (2.5f * dt).coerceAtMost(1f)

        val hpRatio = boss.hp / boss.maxHp.coerceAtLeast(1f)
        boss.phase = when {
            hpRatio < 0.35f -> 3
            hpRatio < 0.70f -> 2
            else -> 1
        }

        val freezeScale = if (timeFreezeTimer > 0f) 0.35f else 1.0f
        if (boss.activeAttack == 0) {
            boss.weakPointExposed = true
            boss.attackCooldown -= dt * freezeScale * (1f + (boss.phase - 1) * 0.28f)
            if (boss.attackCooldown <= 0f) {
                boss.activeAttack = 1 + rng.nextInt(3)
                boss.attackTimer = 2.2f
                boss.targetLaneX = LANES[rng.nextInt(5)]
                boss.weakPointExposed = boss.activeAttack != 1
            }
        } else {
            boss.attackTimer -= dt * freezeScale
            when (boss.activeAttack) {
                1 -> {
                    // Sweeping Laser Beam warning/damage
                    if (boss.attackTimer < 1.0f && abs(playerX - boss.x) < 1.35f && playerY < 1.6f) {
                        applyPlayerDamage(18f * dt * 4f)
                    }
                    addPointLight(boss.x, boss.y + 2.2f, boss.z - 8f, boss.type.glowColor[0], boss.type.glowColor[1], boss.type.glowColor[2], 5f, 12f)
                }
                2 -> {
                    // Meteor / Falling hazard barrage on targetLaneX
                    if (rng.nextFloat() < 0.12f) {
                        spawnObstacle(ObstacleKind.FALLING_ROCK, boss.targetLaneX, 8.5f, playerZ + 20f)
                    }
                }
                3 -> {
                    // Plasma volley spread
                    if ((boss.attackTimer * 4f).toInt() != ((boss.attackTimer + dt * freezeScale) * 4f).toInt()) {
                        for (spread in -1..1) {
                            fireProjectile(
                                fromPlayer = false,
                                x = boss.x + spread * 1.2f,
                                y = boss.y + 2.0f,
                                z = boss.z - 2f,
                                vx = spread * 2.5f,
                                vy = -0.8f,
                                vz = forwardSpeed - 22f,
                                damage = 16f,
                                weapon = null
                            )
                        }
                    }
                }
            }
            if (boss.attackTimer <= 0f) {
                boss.activeAttack = 0
                boss.attackCooldown = 2.1f
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        for (p in projectiles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt

            // Energy trail particle
            if (rng.nextFloat() < 0.55f) {
                spawnParticle(p.x, p.y, p.z, 0f, 0f, 0f, if (p.isBeam) 0.42f else 0.24f, 0.16f, p.r, p.g, p.b, 0.9f)
            }

            if (p.fromPlayer) {
                // Check enemies
                var hit = false
                for (e in enemies) {
                    if (!e.active) continue
                    if (abs(p.z - e.z) < 1.5f && abs(p.x - e.x) < p.radius + 0.85f && abs(p.y - (e.y + 0.9f)) < 1.5f) {
                        damageEnemy(e, p.damage)
                        if (p.isFreeze) e.freezeTimer = 2.8f
                        if (p.splashRadius > 0f) applySplashDamage(p.x, p.z, p.splashRadius, p.damage * 0.65f, p.r, p.g, p.b)
                        if (p.isChain) triggerElectricChain(e, p.damage * 0.55f)
                        if (!p.isBeam) {
                            p.active = false
                            hit = true
                            break
                        }
                    }
                }
                // Check Boss
                if (!hit && boss.active && abs(p.z - boss.z) < 3.2f && abs(p.x - boss.x) < 2.6f) {
                    val mult = if (boss.weakPointExposed) 1.35f else 0.8f
                    damageBoss(p.damage * mult)
                    spawnBurst(p.x, p.y, p.z, 8, p.r, p.g, p.b, 4.5f)
                    addPointLight(p.x, p.y, p.z, p.r, p.g, p.b, 3.6f, 8f)
                    if (!p.isBeam) p.active = false
                }
            } else {
                // Enemy projectile vs Player
                if (abs(p.z - playerZ) < 1.0f && abs(p.x - playerX) < p.radius + 0.55f) {
                    val top = playerY + if (slideTimer > 0f) 0.8f else 1.7f
                    if (p.y in (playerY - 0.3f)..top) {
                        applyPlayerDamage(p.damage)
                        p.active = false
                    }
                }
            }
        }
    }

    private fun applySplashDamage(x: Float, z: Float, radius: Float, dmg: Float, r: Float, g: Float, b: Float) {
        addPointLight(x, 1.5f, z, r, g, b, 5.5f, 4.5f)
        spawnBurst(x, 1.0f, z, 26, r, g, b, 9.5f)
        feedback?.onExplosion(x, z, 0.8f)
        for (e in enemies) {
            if (!e.active) continue
            val dx = e.x - x
            val dz = e.z - z
            if (dx * dx + dz * dz <= radius * radius) {
                damageEnemy(e, dmg)
            }
        }
    }

    private fun triggerElectricChain(source: EnemyEntity, dmg: Float) {
        for (e in enemies) {
            if (!e.active || e === source) continue
            val dx = e.x - source.x
            val dz = e.z - source.z
            if (dx * dx + dz * dz < 49f) {
                damageEnemy(e, dmg)
                spawnBurst((e.x + source.x) * 0.5f, 1.2f, (e.z + source.z) * 0.5f, 8, 0.35f, 0.85f, 1f, 3.5f)
                break
            }
        }
    }

    private fun damageEnemy(e: EnemyEntity, dmg: Float) {
        e.hp -= dmg
        e.hitFlash = 1.0f
        spawnBurst(e.x, e.y + 0.9f, e.z, 6, 1f, 0.85f, 0.3f, 3.5f)
        if (e.hp <= 0f) {
            e.active = false
            enemiesDefeatedRun++
            combo++
            comboTimer = 4.0f
            score += 220L * combo.coerceAtLeast(1)
            xpRun += 25
            skillCharge = (skillCharge + 0.14f).coerceAtMost(1f)
            val c = e.type.color
            addPointLight(e.x, e.y + 1.2f, e.z, c[0], c[1], c[2], 5.2f, 4.2f)
            spawnBurst(e.x, e.y + 0.9f, e.z, 24, c[0], c[1], c[2], 8.5f)
            feedback?.onExplosion(e.x, e.z, 0.65f)
            // Drop reward item!
            spawnCollectible(
                if (rng.nextFloat() < 0.25f) ItemType.HEALTH_POTION else ItemType.BLUE_CRYSTAL,
                e.x, 0.85f, e.z
            )
        }
    }

    private fun damageBoss(dmg: Float) {
        if (!boss.active) return
        boss.hp -= dmg
        boss.hitFlash = 1.0f
        if (boss.hp <= 0f) {
            boss.hp = 0f
            boss.active = false
            bossesDefeatedRun++
            bossRushStage++
            score += 3500L
            gemsRun += 12
            coinsRun += 180
            xpRun += 180
            if (!boss.defeatSlowMoDone) {
                slowMoTimer = 1.15f
                boss.defeatSlowMoDone = true
            }
            val gc = boss.type.glowColor
            addPointLight(boss.x, boss.y + 2.5f, boss.z, gc[0], gc[1], gc[2], 9.0f, 2.5f)
            spawnBurst(boss.x, boss.y + 2.2f, boss.z, 68, gc[0], gc[1], gc[2], 14f)
            feedback?.onBossDefeat()

            if (mode == GameMode.ADVENTURE || (mode == GameMode.BOSS_RUSH && bossRushStage >= BossType.entries.size)) {
                isVictory = true
                animState = PlayerAnimState.VICTORY
                feedback?.onVictory()
            } else {
                // Shower celebratory orbs
                for (i in -2..2) {
                    spawnCollectible(ItemType.RAINBOW_CORE, LANES[i + 2], 1.0f, playerZ + 18f + abs(i) * 3f)
                }
            }
        }
    }

    private fun applyPlayerDamage(dmg: Float) {
        if (invulnTimer > 0f || invincibilityTimer > 0f || dashTimer > 0f || ufoTimer > 0f) return
        if (shieldTimer > 0f) {
            shieldTimer = (shieldTimer - 2.5f).coerceAtLeast(0f)
            invulnTimer = 0.45f
            spawnBurst(playerX, playerY + 1f, playerZ, 16, 0.2f, 0.9f, 1f, 6f)
            return
        }
        invulnTimer = 0.65f
        hitReactionTimer = 0.28f
        hitFlash = 1.0f
        combo = 0
        feedback?.onHit()

        var remaining = dmg
        if (armor > 0f) {
            val absorbed = minOf(armor, remaining * 0.72f)
            armor -= absorbed
            remaining -= absorbed
        }
        health = (health - remaining).coerceAtLeast(0f)
        if (health <= 0f) {
            isGameOver = true
            animState = PlayerAnimState.DEFEAT
        }
    }

    private fun spawnChunkContent(z: Float) {
        val r = rng.nextFloat()
        val lane = rng.nextInt(5)
        val laneX = LANES[lane]

        when {
            r < 0.22f -> {
                // Barrier or High Beam + Coin arc
                val kind = if (rng.nextBoolean()) ObstacleKind.LOW_BARRIER else ObstacleKind.HIGH_BEAM
                spawnObstacle(kind, laneX, if (kind == ObstacleKind.HIGH_BEAM) 1.05f else 0f, z)
                for (k in 0..2) {
                    spawnCollectible(ItemType.GOLDEN_ORB, laneX, if (kind == ObstacleKind.LOW_BARRIER) 2.0f else 0.55f, z - 2f + k * 2f)
                }
            }
            r < 0.38f -> {
                // Moving obstacle or laser gate + safe gem lane
                val kind = if (rng.nextBoolean()) ObstacleKind.MOVING_BLOCK else ObstacleKind.LASER_GATE
                val obs = spawnObstacle(kind, laneX, 0f, z)
                if (kind == ObstacleKind.MOVING_BLOCK) obs?.vx = if (rng.nextBoolean()) 3.4f else -3.4f
                val safeLane = (lane + 2) % 5
                spawnCollectible(ItemType.BLUE_CRYSTAL, LANES[safeLane], 0.9f, z)
            }
            r < 0.54f -> {
                // Parkour special: Ramp + Moving Platform or Wall Run + Zipline/Grapple!
                val pick = rng.nextInt(4)
                when (pick) {
                    0 -> {
                        spawnObstacle(ObstacleKind.RAMP, laneX, 0f, z)
                        spawnObstacle(ObstacleKind.MOVING_PLATFORM, laneX, 2.1f, z + 8f)
                        spawnCollectible(ItemType.RAINBOW_CORE, laneX, 3.2f, z + 8f)
                    }
                    1 -> {
                        val sideX = if (rng.nextBoolean()) -3.4f else 3.4f
                        spawnObstacle(ObstacleKind.WALL_RUN_PANEL, sideX, 0.8f, z)
                        spawnCollectible(ItemType.PURPLE_GEM, sideX, 2.3f, z + 2f)
                    }
                    2 -> {
                        spawnObstacle(ObstacleKind.ZIPLINE_RAIL, laneX, 3.6f, z)
                        spawnCollectible(ItemType.BLUE_CRYSTAL, laneX, 3.5f, z + 3f)
                    }
                    else -> {
                        spawnObstacle(ObstacleKind.GRAPPLE_ANCHOR, laneX, 3.4f, z)
                        spawnObstacle(ObstacleKind.FLOOR_TRAP, laneX, 0f, z + 2f)
                        spawnCollectible(ItemType.PURPLE_GEM, laneX, 3.3f, z + 2f)
                    }
                }
            }
            else -> {
                // Coin/gem trail
                val item = when {
                    mode == GameMode.TREASURE_HUNT && rng.nextFloat() < 0.45f -> ItemType.PURPLE_GEM
                    rng.nextFloat() < 0.14f -> ItemType.BLUE_CRYSTAL
                    else -> ItemType.GOLDEN_ORB
                }
                for (k in 0..3) {
                    spawnCollectible(item, laneX, 0.85f, z + k * 2.5f)
                }
            }
        }

        // Spawn Enemies
        val enemyChance = when (mode) {
            GameMode.COMBAT_CHALLENGE -> 0.82f
            GameMode.BOSS_RUSH -> 0.25f
            else -> 0.48f
        }
        if (rng.nextFloat() < enemyChance) {
            val eLane = (lane + 1 + rng.nextInt(3)) % 5
            val eType = EnemyType.entries[rng.nextInt(EnemyType.entries.size)]
            val e = enemies.firstOrNull { !it.active }
            if (e != null) {
                e.active = true
                e.type = eType
                e.x = LANES[eLane]
                e.y = if (eType == EnemyType.DRONE) 1.6f else 0f
                e.z = z + 6f
                e.vx = if (eType == EnemyType.MECH_CREATURE || eType == EnemyType.DRONE) 2.4f else 0f
                e.maxHp = eType.maxHp * (1f + playerZ / 2000f)
                e.hp = e.maxHp
                e.attackTimer = 1.0f + rng.nextFloat() * 1.2f
                e.freezeTimer = 0f
                e.hitFlash = 0f
            }
        }

        // Spawn Power-Ups & Recovery Items
        if (rng.nextFloat() < 0.28f) {
            val pLane = rng.nextInt(5)
            val powerPool = listOf(
                ItemType.HEALTH_POTION, ItemType.ARMOR_CRYSTAL, ItemType.ENERGY_SHIELD,
                ItemType.JETPACK, ItemType.SPEED_SHOES, ItemType.POWER_GLOVES,
                ItemType.REGEN_CORE, ItemType.MINI_DRONE, ItemType.UFO_TRANSFORM,
                ItemType.TIME_FREEZE, ItemType.INVINCIBILITY, ItemType.RAINBOW_CORE
            )
            spawnCollectible(powerPool[rng.nextInt(powerPool.size)], LANES[pLane], 0.95f, z + 4f)
        }
    }

    private fun spawnObstacle(kind: ObstacleKind, x: Float, y: Float, z: Float): ObstacleEntity? {
        val o = obstacles.firstOrNull { !it.active } ?: return null
        o.active = true
        o.kind = kind
        o.x = x; o.baseX = x
        o.y = y; o.z = z
        o.vx = 0f; o.vy = 0f
        when (kind) {
            ObstacleKind.LOW_BARRIER -> { o.width = 1.45f; o.height = 1.05f; o.depth = 0.9f }
            ObstacleKind.HIGH_BEAM -> { o.width = 1.55f; o.height = 1.15f; o.depth = 0.8f }
            ObstacleKind.LASER_GATE -> { o.width = 1.50f; o.height = 2.4f; o.depth = 0.5f }
            ObstacleKind.MOVING_BLOCK -> { o.width = 1.35f; o.height = 1.6f; o.depth = 1.2f }
            ObstacleKind.FALLING_ROCK -> { o.width = 1.35f; o.height = 1.35f; o.depth = 1.35f }
            ObstacleKind.FLOOR_TRAP -> { o.width = 1.45f; o.height = 0.35f; o.depth = 1.6f }
            ObstacleKind.RAMP -> { o.width = 1.55f; o.height = 0.9f; o.depth = 2.8f }
            ObstacleKind.MOVING_PLATFORM -> { o.width = 2.4f; o.height = 0.45f; o.depth = 5.5f }
            ObstacleKind.WALL_RUN_PANEL -> { o.width = 0.6f; o.height = 3.0f; o.depth = 8.0f }
            ObstacleKind.ZIPLINE_RAIL -> { o.width = 0.45f; o.height = 0.45f; o.depth = 9.0f }
            ObstacleKind.GRAPPLE_ANCHOR -> { o.width = 1.2f; o.height = 1.2f; o.depth = 1.2f }
        }
        return o
    }

    private fun spawnCollectible(type: ItemType, x: Float, y: Float, z: Float) {
        val c = collectibles.firstOrNull { !it.active } ?: return
        c.active = true
        c.type = type
        c.x = x; c.y = y; c.z = z
        c.spin = rng.nextFloat() * 6.28f
        c.bobPhase = rng.nextFloat() * 6.28f
    }

    private fun spawnSceneryRow(z: Float) {
        for (side in intArrayOf(-1, 1)) {
            val prop = sceneryProps.firstOrNull { !it.active || it.z < playerZ - 26f } ?: continue
            prop.active = true
            prop.kind = rng.nextInt(3)
            prop.x = side * (7.2f + rng.nextFloat() * 7.5f)
            prop.y = -0.3f
            prop.z = z + rng.nextFloat() * 4f
            prop.sx = 1.2f + rng.nextFloat() * 2.2f
            prop.sy = 3.0f + rng.nextFloat() * 7.5f
            prop.sz = 1.2f + rng.nextFloat() * 2.2f
            prop.rotY = rng.nextFloat() * 3.14f
            val ag = world.accentGlow
            prop.r = ag[0]; prop.g = ag[1]; prop.b = ag[2]
        }
    }

    private fun updateWeatherParticles(dt: Float) {
        if (weather == WeatherType.CLEAR) return
        weatherSpawnTimer += dt
        if (weatherSpawnTimer < 0.03f) return
        weatherSpawnTimer = 0f
        val count = if (weather == WeatherType.RAIN || weather == WeatherType.STORM) 3 else 2
        for (i in 0 until count) {
            val x = playerX + (rng.nextFloat() - 0.5f) * 20f
            val z = playerZ + 4f + rng.nextFloat() * 34f
            when (weather) {
                WeatherType.RAIN, WeatherType.STORM ->
                    spawnParticle(x, 12f, z, -1.2f, -22f, -2f, 0.14f, 0.65f, 0.45f, 0.85f, 1f, 0.65f)
                WeatherType.SNOW ->
                    spawnParticle(x, 10f, z, (rng.nextFloat() - 0.5f) * 2f, -4.5f, -1f, 0.22f, 1.5f, 0.92f, 0.96f, 1f, 0.85f)
                WeatherType.WIND ->
                    spawnParticle(x, 1f + rng.nextFloat() * 6f, z, -10f, 0.4f, -4f, 0.20f, 0.8f, 1f, 0.85f, 0.55f, 0.55f)
                WeatherType.FOG ->
                    spawnParticle(x, 0.6f + rng.nextFloat() * 2.5f, z, 0.5f, 0.2f, 0f, 1.2f, 1.4f, world.fogColor[0], world.fogColor[1], world.fogColor[2], 0.16f)
                else -> {}
            }
        }
    }

    fun spawnBurst(x: Float, y: Float, z: Float, count: Int, r: Float, g: Float, b: Float, speed: Float) {
        for (i in 0 until count) {
            val vx = (rng.nextFloat() - 0.5f) * 2f * speed
            val vy = (rng.nextFloat() * 0.9f + 0.1f) * speed
            val vz = (rng.nextFloat() - 0.5f) * 2f * speed
            spawnParticle(x, y, z, vx, vy, vz, 0.28f + rng.nextFloat() * 0.35f, 0.38f + rng.nextFloat() * 0.25f, r, g, b, 0.95f)
        }
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, count: Int, c: FloatArray, speed: Float) {
        spawnBurst(x, y, z, count, c[0], c[1], c[2], speed)
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        size: Float, maxLife: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        val p = particles.firstOrNull { !it.active } ?: return
        p.active = true
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.size = size; p.life = maxLife; p.maxLife = maxLife
        p.r = r; p.g = g; p.b = b; p.a = a
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.a = (p.life / p.maxLife).coerceIn(0f, 1f)
        }
    }

    private fun addPointLight(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, intensity: Float, decay: Float) {
        val l = pointLights.firstOrNull { !it.active } ?: pointLights.minByOrNull { it.intensity } ?: return
        l.active = true
        l.x = x; l.y = y; l.z = z
        l.r = r; l.g = g; l.b = b
        l.intensity = intensity; l.decay = decay
    }

    private fun updatePointLights(dt: Float) {
        for (l in pointLights) {
            if (!l.active) continue
            l.intensity -= l.decay * dt
            if (l.intensity <= 0.02f) l.active = false
        }
    }

    private fun auraColor(idx: Int): FloatArray =
        if (aura == AuraId.NONE) character.eyeGlowColor else aura.color

    fun snapshot(fps: Int): HudSnapshot {
        val activePower = when {
            ufoTimer > 0f -> "UFO (${ufoTimer.toInt() + 1}s)"
            invincibilityTimer > 0f -> "INVINCIBLE (${invincibilityTimer.toInt() + 1}s)"
            jetpackTimer > 0f -> "JETPACK (${jetpackTimer.toInt() + 1}s)"
            timeFreezeTimer > 0f -> "TIME FREEZE (${timeFreezeTimer.toInt() + 1}s)"
            powerGlovesTimer > 0f -> "POWER x1.5 (${powerGlovesTimer.toInt() + 1}s)"
            speedShoesTimer > 0f -> "TURBO (${speedShoesTimer.toInt() + 1}s)"
            droneTimer > 0f -> "DRONE (${droneTimer.toInt() + 1}s)"
            else -> ""
        }
        return HudSnapshot(
            health = health,
            maxHealth = maxHealth,
            armor = armor,
            maxArmor = maxArmor,
            score = score,
            distanceMeters = (playerZ * 0.5f).toInt().coerceAtLeast(0),
            coinsRun = coinsRun,
            gemsRun = gemsRun,
            xpRun = xpRun,
            combo = combo,
            weapon = currentWeapon,
            skillCharge = skillCharge,
            dashCooldown = dashCooldown,
            activeShieldTime = shieldTimer,
            activePowerLabel = activePower,
            bossActive = boss.active,
            bossName = boss.type.displayName,
            bossHealth = boss.hp,
            bossMaxHealth = boss.maxHp,
            bossPhase = boss.phase,
            world = world,
            timeOfDay = timeOfDay,
            weather = weather,
            aiActive = aiSettings.active,
            aiState = aiDecisionState,
            aiThreatText = aiThreatText,
            manualOverrideActive = aiSettings.active && manualOverrideTimer > 0f,
            slowMoActive = slowMoTimer > 0f,
            fps = fps,
            timeAttackRemaining = timeAttackRemaining,
            gameOver = isGameOver,
            victory = isVictory,
            bossesDefeatedRun = bossesDefeatedRun,
            enemiesDefeatedRun = enemiesDefeatedRun
        )
    }
}
