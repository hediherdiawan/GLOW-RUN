package com.example.game

import com.example.data.PlayerProgress
import com.example.game.ai.AiAutopilotEngine
import com.example.game.model.AiSettings
import com.example.game.model.AiState
import com.example.game.model.AuraId
import com.example.game.model.BackpackId
import com.example.game.model.BossAttackKind
import com.example.game.model.BossType
import com.example.game.model.CharacterId
import com.example.game.model.CodexCategory
import com.example.game.model.CostumeId
import com.example.game.model.EnemyTier
import com.example.game.model.EnemyType
import com.example.game.model.GameMode
import com.example.game.model.GameplayEvent
import com.example.game.model.HudSnapshot
import com.example.game.model.ItemType
import com.example.game.model.PetId
import com.example.game.model.PlayerAnimState
import com.example.game.model.SpecialSection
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
import com.example.game.world.TrackSegmentKind
import com.example.game.world.TrackSpline
import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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
    fun onWorldChanged(world: WorldId) {}
}

class GameWorld(private val feedback: GameFeedbackListener? = null) {
    companion object {
        val LANES = AiAutopilotEngine.LANES
        const val TRACK_CHUNK_LEN = 24f
    }

    val trackSpline = TrackSpline()
    var activeBranchIndex = 1 // 0=Left Split, 1=Center, 2=Right Split

    // Pools
    val obstacles = List(56) { ObstacleEntity() }
    val collectibles = List(110) { CollectibleEntity() }
    val enemies = List(28) { EnemyEntity() }
    val projectiles = List(84) { ProjectileEntity() }
    val particles = List(320) { ParticleEntity() }
    val pointLights = List(16) { PointLightEntity() }
    val sceneryProps = List(96) { SceneryProp() }
    val boss = BossEntity()

    // Track anchor s-positions for scenery chunks
    val trackChunkZs = FloatArray(8) { it * TRACK_CHUNK_LEN }

    // Player physical state (x=lane offset, y=height above spline, z=spline distance s)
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
    var pet = PetId.CYBER_OWL
    var petAnimPhase = 0f
    var petAttackTimer = 1.2f
    var petShieldCooldown = 0f
    var petHealTimer = 6.0f
    var currentWeapon = WeaponType.PLASMA_BLASTER
    var weaponLevels = List(WeaponType.entries.size) { 1 }
    var tempWeaponBoost = 0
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
    var critCountRun = 0
    var lastCritTimer = 0f
    var enemiesDefeatedRun = 0
    var bossesDefeatedRun = 0
    val runEnemyKills = mutableMapOf<EnemyType, Int>()
    val runBossKills = mutableMapOf<BossType, Int>()
    var bossRushStage = 0

    // Power-up timers
    var shieldTimer = 0f
    var jetpackTimer = 0f
    var hoverbikeTimer = 0f
    var muzzleFlashTimer = 0f
    var speedShoesTimer = 0f
    var powerGlovesTimer = 0f
    var regenTimer = 0f
    var droneTimer = 0f
    var droneShootTimer = 0f
    var ufoTimer = 0f
    var timeFreezeTimer = 0f
    var invincibilityTimer = 0f
    var magnetTimer = 0f
    var slowMoTimer = 0f
    var hitFlash = 0f
    var lightningFlash = 0f
    var cameraShake = 0f

    // Combat lock-on, events & special sections
    var lockOnActive = false
    var weakPointLocked = false
    var activeEvent = GameplayEvent.NONE
    var eventTimer = 0f
    var nextEventS = 95f
    var specialSection = SpecialSection.STANDARD

    // World & Mode
    var world = WorldId.NEON_CYBER_CITY
    var mode = GameMode.ENDLESS_RUN
    var timeOfDay = TimeOfDay.AUTO_CYCLE
    var weather = WeatherType.CLEAR
    var worldTime = 0f
    var timeAttackRemaining = 90f
    var isPaused = false
    var isHubPreview = true
    var isCodexPreview = false
    var isGameOver = false
    var isVictory = false

    // 3D Codex Inspection State
    var codexCategory = CodexCategory.HEROES
    var codexCharacter = CharacterId.PIP
    var codexPet = PetId.CYBER_OWL
    var codexEnemy = EnemyType.COMBAT_DRONE
    var codexBoss = BossType.TITAN_MECHA
    var codexShowHoverbike = false
    var codexYaw = 0.40f
    var codexPitch = 0.16f
    var codexZoom = 1.0f
    var codexActionTimer = 0f

    // Combat & Input
    private var fireCooldown = 0f
    private var isManualFiring = false
    private var footstepTimer = 0f
    private var spawnAheadZ = 20f
    private var nextBossZ = 240f
    private var lastHoverbikeSegmentS = -999f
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
        isCodexPreview = false
        isPaused = false
        isGameOver = false
        isVictory = false
        trackSpline.reset()
        applyProgress(progress, timeChoice)
        clearAllPools()
        resetPlayerTransforms()
        populateInitialScenery()
        animState = PlayerAnimState.IDLE
    }

    fun startCodexPreview(progress: PlayerProgress, timeChoice: TimeOfDay) {
        isHubPreview = false
        isCodexPreview = true
        isPaused = false
        isGameOver = false
        isVictory = false
        applyProgress(progress, timeChoice)
        clearAllPools()
        resetPlayerTransforms()
        codexCharacter = progress.selectedCharacter
        codexPet = if (progress.selectedPet == PetId.NONE) PetId.CYBER_OWL else progress.selectedPet
        codexYaw = 0.40f
        codexPitch = 0.16f
        codexZoom = 1.0f
        codexActionTimer = 0f
        animState = PlayerAnimState.IDLE
    }

    fun rotateCodex(dYaw: Float, dPitch: Float) {
        codexYaw += dYaw
        codexPitch = (codexPitch + dPitch).coerceIn(-0.32f, 0.78f)
    }

    fun zoomCodex(factorDelta: Float) {
        codexZoom = (codexZoom * factorDelta).coerceIn(0.55f, 2.2f)
    }

    fun triggerCodexAction() {
        codexActionTimer = 1.6f
        muzzleFlashTimer = 0.18f
        recoilTimer = 0.20f
        val (lx, ly, lz, col) = when (codexCategory) {
            CodexCategory.HEROES -> {
                val c = currentWeapon.color
                feedback?.onShoot(currentWeapon)
                arrayOf(0.42f, 1.05f, 0.95f, c)
            }
            CodexCategory.VEHICLES_PETS -> {
                val c = if (codexShowHoverbike) currentWeapon.color else codexPet.glowColor
                feedback?.onShoot(currentWeapon)
                arrayOf(0f, 1.15f, 0.85f, c)
            }
            CodexCategory.ENEMIES -> {
                feedback?.onShoot(WeaponType.PLASMA_BLASTER)
                arrayOf(0f, 1.35f, 0.85f, codexEnemy.accentColor)
            }
            CodexCategory.BOSSES -> {
                feedback?.onExplosion(0f, 0f, 0.8f)
                arrayOf(0f, 3.2f, 1.5f, codexBoss.glowColor)
            }
        }
        val c = col as FloatArray
        addPointLight(lx as Float, ly as Float, lz as Float, c[0], c[1], c[2], 6.5f, 4.0f)
        spawnBurstWorld(lx, ly, lz, 26, c[0], c[1], c[2], 5.5f)
    }

    fun startRun(progress: PlayerProgress, timeChoice: TimeOfDay, ai: AiSettings) {
        isHubPreview = false
        isCodexPreview = false
        isPaused = false
        isGameOver = false
        isVictory = false
        aiSettings = ai
        trackSpline.reset()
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
        critCountRun = 0
        lastCritTimer = 0f
        enemiesDefeatedRun = 0
        bossesDefeatedRun = 0
        runEnemyKills.clear()
        runBossKills.clear()
        bossRushStage = 0
        lastHoverbikeSegmentS = -999f
        tempWeaponBoost = 0
        timeAttackRemaining = 90f
        skillCharge = 1f
        slowMoTimer = 0f
        hitFlash = 0f
        lightningFlash = 0f
        cameraShake = 0f
        manualOverrideTimer = 0f
        activeEvent = GameplayEvent.NONE
        eventTimer = 0f
        nextEventS = 95f
        specialSection = SpecialSection.STANDARD
        spawnAheadZ = 28f
        nextBossZ = when (mode) {
            GameMode.BOSS_RUSH -> 70f
            GameMode.ADVENTURE -> 220f
            GameMode.COMBAT_CHALLENGE -> 185f
            else -> 260f
        }
        forwardSpeed = when (mode) {
            GameMode.TIME_ATTACK -> 20f
            GameMode.BOSS_RUSH -> 15.5f
            else -> 16.5f
        } * character.speedBonus

        populateInitialScenery()
        while (spawnAheadZ < 140f) {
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
        pet = progress.selectedPet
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
        feedback?.onWorldChanged(world)
    }

    private fun resetPlayerTransforms() {
        playerX = 0f
        playerY = 0f
        playerZ = 0f
        activeBranchIndex = 1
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
        hoverbikeTimer = 0f
        muzzleFlashTimer = 0f
        petAttackTimer = 1.0f
        petShieldCooldown = 0f
        petHealTimer = 6.0f
        speedShoesTimer = 0f
        powerGlovesTimer = 0f
        regenTimer = 0f
        droneTimer = 0f
        ufoTimer = 0f
        timeFreezeTimer = 0f
        invincibilityTimer = 0f
        magnetTimer = 0f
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
        while (z < 160f) {
            spawnSceneryRow(z)
            z += 12f
        }
    }

    fun moveLane(delta: Int, fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview || isCodexPreview) return
        if (fromManual) triggerManualOverride()
        targetLaneIndex = (targetLaneIndex + delta).coerceIn(0, 4)
    }

    fun jump(fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview || isCodexPreview) return
        if (fromManual) triggerManualOverride()
        if (isGrounded || wallRunTimer > 0f) {
            velY = 12.8f
            isGrounded = false
            canDoubleJump = true
            slideTimer = 0f
            wallRunTimer = 0f
            animState = PlayerAnimState.JUMPING
            feedback?.onJump(false)
            spawnBurstTrack(playerZ, playerX, playerY + 0.1f, 8, auraColor(), 2.5f)
        } else if (canDoubleJump) {
            velY = 11.6f
            canDoubleJump = false
            slideTimer = 0f
            animState = PlayerAnimState.DOUBLE_JUMP
            feedback?.onJump(true)
            spawnBurstTrack(playerZ, playerX, playerY, 12, 0.2f, 0.95f, 1f, 3.8f)
        }
    }

    fun slide(fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview || isCodexPreview) return
        if (fromManual) triggerManualOverride()
        if (!isGrounded && velY > -14f) {
            velY = -16f
        }
        slideTimer = 0.72f
        animState = PlayerAnimState.SLIDING
        feedback?.onSlide()
    }

    fun dash(fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview || isCodexPreview) return
        if (fromManual) triggerManualOverride()
        if (dashCooldown <= 0f) {
            dashTimer = 0.34f
            dashCooldown = 1.5f
            invulnTimer = maxOf(invulnTimer, 0.38f)
            cameraShake = maxOf(cameraShake, 0.22f)
            animState = PlayerAnimState.DASH
            feedback?.onDash()
            spawnBurstTrack(playerZ, playerX, playerY + 0.7f, 16, 0f, 0.95f, 1f, 5.5f)
        }
    }

    fun setFiring(firing: Boolean, fromManual: Boolean = true) {
        if (fromManual && firing) triggerManualOverride()
        isManualFiring = firing
    }

    fun triggerSkill(fromManual: Boolean = true) {
        if (isPaused || isGameOver || isVictory || isHubPreview || isCodexPreview) return
        if (fromManual) triggerManualOverride()
        if (skillCharge < 1f) return
        skillCharge = 0f
        shieldTimer = maxOf(shieldTimer, 5.5f)
        slowMoTimer = 0.75f
        cameraShake = maxOf(cameraShake, 0.65f)
        val wp = trackSpline.toWorldPos(playerZ, playerX, playerY + 1.5f, activeBranchIndex)
        addPointLight(wp[0], wp[1], wp[2], 0.2f, 0.95f, 1f, 6.5f, 3.0f)
        spawnBurstWorld(wp[0], wp[1], wp[2], 44, 0.1f, 0.95f, 1f, 12f)
        feedback?.onExplosion(playerX, playerZ, 1.0f)
        for (e in enemies) {
            if (e.active && !e.isDying && abs(e.z - playerZ) < 30f) {
                damageEnemy(e, 120f, isCrit = true)
            }
        }
        if (boss.active && abs(boss.z - playerZ) < 44f) {
            damageBoss(180f, isWeakHit = true)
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

        if (isCodexPreview) {
            animTime += cappedDt
            petAnimPhase += cappedDt * 3.8f
            muzzleFlashTimer = (muzzleFlashTimer - cappedDt).coerceAtLeast(0f)
            recoilTimer = (recoilTimer - cappedDt).coerceAtLeast(0f)
            codexActionTimer = (codexActionTimer - cappedDt).coerceAtLeast(0f)
            boss.animTime += cappedDt
            updateParticles(cappedDt)
            updatePointLights(cappedDt)
            animState = if (recoilTimer > 0f) PlayerAnimState.SHOOTING else PlayerAnimState.IDLE
            return
        }
        if (isHubPreview) {
            animTime += cappedDt
            petAnimPhase += cappedDt * 3.4f
            animState = PlayerAnimState.IDLE
            return
        }
        if (isPaused || isGameOver || isVictory) {
            updateParticles(cappedDt * 0.4f)
            updatePointLights(cappedDt)
            return
        }

        val timeScale = if (slowMoTimer > 0f) {
            slowMoTimer = (slowMoTimer - cappedDt).coerceAtLeast(0f)
            0.36f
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
        muzzleFlashTimer = (muzzleFlashTimer - cappedDt).coerceAtLeast(0f)
        hitReactionTimer = (hitReactionTimer - dt).coerceAtLeast(0f)
        invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        hitFlash = (hitFlash - cappedDt * 2.4f).coerceAtLeast(0f)
        lightningFlash = (lightningFlash - cappedDt * 3.5f).coerceAtLeast(0f)
        cameraShake = (cameraShake - cappedDt * 2.6f).coerceAtLeast(0f)
        lastCritTimer = (lastCritTimer - cappedDt).coerceAtLeast(0f)
        manualOverrideTimer = (manualOverrideTimer - cappedDt).coerceAtLeast(0f)
        if (eventTimer > 0f) {
            eventTimer = (eventTimer - cappedDt).coerceAtLeast(0f)
            if (eventTimer <= 0f) activeEvent = GameplayEvent.NONE
        }

        shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
        jetpackTimer = (jetpackTimer - dt).coerceAtLeast(0f)
        hoverbikeTimer = (hoverbikeTimer - dt).coerceAtLeast(0f)
        petAnimPhase += dt * 4.2f
        petAttackTimer = (petAttackTimer - dt).coerceAtLeast(0f)
        petShieldCooldown = (petShieldCooldown - dt).coerceAtLeast(0f)
        petHealTimer = (petHealTimer - dt).coerceAtLeast(0f)
        speedShoesTimer = (speedShoesTimer - dt).coerceAtLeast(0f)
        powerGlovesTimer = (powerGlovesTimer - dt).coerceAtLeast(0f)
        regenTimer = (regenTimer - dt).coerceAtLeast(0f)
        droneTimer = (droneTimer - dt).coerceAtLeast(0f)
        ufoTimer = (ufoTimer - dt).coerceAtLeast(0f)
        timeFreezeTimer = (timeFreezeTimer - dt).coerceAtLeast(0f)
        invincibilityTimer = (invincibilityTimer - dt).coerceAtLeast(0f)
        magnetTimer = (magnetTimer - dt).coerceAtLeast(0f)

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

        // Dynamic World Transitions across all 10 Stages in Endless Run
        if (mode == GameMode.ENDLESS_RUN) {
            val worldIdx = ((playerZ / 360f).toInt()) % WorldId.entries.size
            val nextWorld = WorldId.entries[worldIdx]
            if (nextWorld != world) {
                world = nextWorld
                weather = nextWorld.defaultWeather
                feedback?.onWorldChanged(nextWorld)
            }
        }

        if (weather == WeatherType.STORM && rng.nextFloat() < 0.008f) {
            lightningFlash = 1.0f
        }

        val curSample = trackSpline.sample(playerZ, activeBranchIndex)
        val aheadSample = trackSpline.sample(playerZ + 18f, activeBranchIndex)
        trackSpline.bossArenaFlatten = boss.active

        // Scenic automatic 3D Hoverbike Sprint on Loop & Drop coaster sections!
        if (curSample.kind == TrackSegmentKind.LOOP_DROP && playerZ - lastHoverbikeSegmentS > 45f) {
            lastHoverbikeSegmentS = playerZ
            hoverbikeTimer = maxOf(hoverbikeTimer, 6.0f)
            spawnBurstTrack(playerZ, playerX, playerY + 0.5f, 16, 0f, 0.96f, 1f, 6f)
        }

        // Update Special Section indicator
        specialSection = when {
            boss.active -> SpecialSection.BOSS_PURSUIT
            activeEvent == GameplayEvent.TRACK_COLLAPSE -> SpecialSection.FALLING_TRACK_ESCAPE
            ufoTimer > 0f || jetpackTimer > 0f -> SpecialSection.AERIAL_COMBAT
            speedShoesTimer > 0f || hoverbikeTimer > 0f -> SpecialSection.HIGH_SPEED_CHASE
            enemies.count { it.active && !it.isDying && it.z - playerZ in 2f..45f } >= 3 -> SpecialSection.COMBAT_ARENA
            else -> SpecialSection.STANDARD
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
                victoryReached = isVictory,
                upcomingSegment = aheadSample.kind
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
                aimYaw = atan2(dx, dz)
                aimPitch = atan2(dy, dz)
            }
        }

        // Auto Lock-On & Weak Point Targeting
        lockOnActive = false
        weakPointLocked = false
        if (!hasAiAim) {
            var nearEnemy: EnemyEntity? = null
            var bestDz = 48f
            for (e in enemies) {
                if (e.active && !e.isDying && e.z > playerZ && e.z - playerZ < bestDz) {
                    bestDz = e.z - playerZ
                    nearEnemy = e
                }
            }
            if (nearEnemy != null) {
                lockOnActive = true
                aimYaw = atan2(nearEnemy.x - playerX, bestDz)
                aimPitch = atan2(nearEnemy.y + 0.9f - (playerY + 1.0f), bestDz)
            } else if (boss.active) {
                lockOnActive = true
                weakPointLocked = boss.weakPointExposed
                val bdz = (boss.z - playerZ).coerceAtLeast(4f)
                val weakY = if (boss.type == BossType.DIVINE_GODDESS) 4.6f else 3.7f
                aimYaw = atan2(boss.x - playerX, bdz)
                aimPitch = atan2(boss.y + weakY - (playerY + 1.0f), bdz)
            } else {
                aimYaw *= 0.85f
                aimPitch *= 0.85f
            }
        } else {
            lockOnActive = true
            weakPointLocked = boss.active && boss.weakPointExposed
        }

        // 2. Forward & Lateral Movement along 3D Spline + Split Route Branch Selection
        val distBoost = (playerZ / 1600f).coerceAtMost(0.45f)
        val baseSpeed = (16.5f * character.speedBonus) * (1f + distBoost)
        val mult = (if (speedShoesTimer > 0f) 1.35f else 1f) *
            (if (hoverbikeTimer > 0f) 1.38f else 1f) *
            (if (dashTimer > 0f) 1.65f else 1f) *
            (if (ufoTimer > 0f) 1.28f else 1f)
        forwardSpeed = baseSpeed * mult
        playerZ += forwardSpeed * dt
        score += (forwardSpeed * dt * (1f + combo * 0.1f)).toLong()

        activeBranchIndex = if (curSample.splitOffset > 0.35f) {
            when (targetLaneIndex) {
                0 -> 0 // Left Secret Branch
                4 -> 2 // Right Elite Branch
                else -> 1 // Center Branch
            }
        } else {
            1
        }
        val targetX = if (activeBranchIndex != 1) 0f else LANES[targetLaneIndex]
        playerX += (targetX - playerX) * (14f * dt).coerceAtMost(1f)

        // 3. Vertical & Parkour Physics
        var floorY = 0f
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
            spawnBurstTrack(playerZ - 0.3f, playerX, playerY + 0.1f, 1, 1f, 0.55f, 0.12f, 1.8f)
        } else if (ziplineTimer > 0f) {
            playerY += (3.8f - playerY) * (10f * dt).coerceAtMost(1f)
            velY = 0f
            isGrounded = false
            spawnBurstTrack(playerZ, playerX, playerY + 1.5f, 1, 0f, 0.95f, 1f, 1.6f)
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

        if (isGrounded && slideTimer <= 0f) {
            footstepTimer -= dt * (forwardSpeed / 16f)
            if (footstepTimer <= 0f) {
                footstepTimer = 0.24f
                feedback?.onFootstep()
            }
        }

        // 4. Shooting, Mini Drone & Active 3D Companion Pet
        if (isManualFiring || aiShoot) {
            tryShoot()
        }
        if (droneTimer > 0f) {
            droneShootTimer -= dt
            if (droneShootTimer <= 0f) {
                droneShootTimer = 0.30f
                fireProjectile(
                    fromPlayer = true,
                    x = playerX + 1.1f, y = playerY + 1.9f, z = playerZ + 0.5f,
                    vx = sin(aimYaw) * 72f, vy = sin(aimPitch) * 72f, vz = forwardSpeed + 72f,
                    damage = 20f, weapon = WeaponType.DUAL_PISTOLS
                )
            }
        }
        if (pet != PetId.NONE) {
            if (pet == PetId.STAR_SPRITE && petHealTimer <= 0f && mode != GameMode.SURVIVAL) {
                petHealTimer = 7.5f
                health = (health + 8f).coerceAtMost(maxHealth)
                armor = (armor + 6f).coerceAtMost(maxArmor)
                val gc = pet.glowColor
                spawnBurstTrack(playerZ, playerX - 0.9f, playerY + 1.7f, 10, gc[0], gc[1], gc[2], 3.5f)
            }
            if (petAttackTimer <= 0f) {
                val targetEnemy = enemies.filter { it.active && !it.isDying && it.z - playerZ in 3f..46f }
                    .minByOrNull { it.z - playerZ }
                val hasTarget = targetEnemy != null || (boss.active && boss.z - playerZ in 4f..52f)
                if (hasTarget) {
                    petAttackTimer = pet.fireInterval
                    val tx = targetEnemy?.x ?: boss.x
                    val ty = if (targetEnemy != null) targetEnemy.y + 0.9f else boss.y + 3.2f
                    val tz = targetEnemy?.z ?: boss.z
                    val dz = (tz - playerZ).coerceAtLeast(3f)
                    val petX = playerX - 1.05f
                    val petY = playerY + 1.85f + sin(petAnimPhase) * 0.14f
                    val shotSpeed = 76f
                    val yawP = atan2(tx - petX, dz)
                    val pitchP = atan2(ty - petY, dz)
                    val gc = pet.glowColor
                    val isMechDual = pet == PetId.MECHA_POD
                    fireProjectile(
                        fromPlayer = true,
                        x = petX, y = petY, z = playerZ + 0.4f,
                        vx = sin(yawP) * shotSpeed, vy = sin(pitchP) * shotSpeed, vz = forwardSpeed + shotSpeed,
                        damage = if (pet == PetId.SOLAR_DRAGON) 28f else 20f,
                        weapon = if (isMechDual) WeaponType.LASER_RIFLE else WeaponType.PLASMA_BLASTER,
                        isCrit = pet == PetId.SOLAR_DRAGON && rng.nextFloat() < 0.35f,
                        customColor = gc
                    )
                    val wp = trackSpline.toWorldPos(playerZ + 0.6f, petX, petY, activeBranchIndex)
                    addPointLight(wp[0], wp[1], wp[2], gc[0], gc[1], gc[2], 3.2f, 8.5f)
                    spawnBurstWorld(wp[0], wp[1], wp[2], 5, gc[0], gc[1], gc[2], 2.8f)
                }
            }
        }

        // 5. Scroll Track Chunks, Random Events & Boss Spawns
        for (i in trackChunkZs.indices) {
            if (trackChunkZs[i] < playerZ - TRACK_CHUNK_LEN * 1.5f) {
                val maxZ = trackChunkZs.max()
                trackChunkZs[i] = maxZ + TRACK_CHUNK_LEN
                spawnSceneryRow(trackChunkZs[i])
            }
        }

        if (!boss.active && playerZ >= nextEventS) {
            triggerRandomGameplayEvent()
            nextEventS = playerZ + 75f + rng.nextFloat() * 45f
        }

        while (spawnAheadZ < playerZ + 135f) {
            if (!boss.active && playerZ >= nextBossZ) {
                spawnBoss()
                nextBossZ += if (mode == GameMode.BOSS_RUSH) 160f else 330f
            } else {
                spawnChunkContent(spawnAheadZ)
            }
            spawnAheadZ += 18f
        }

        // 6. Update Entities
        updateObstacles(dt)
        updateCollectibles(dt)
        updateEnemies(dt)
        updateBoss(dt)
        updateProjectiles(dt)
        updateWeatherParticles(dt)
        updateParticles(dt)
        updatePointLights(cappedDt)

        val inCombat = boss.active || enemies.any { it.active && !it.isDying && it.z - playerZ in 0f..55f }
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

    private fun triggerRandomGameplayEvent() {
        val pool = GameplayEvent.entries.filter { it != GameplayEvent.NONE }
        val ev = pool[rng.nextInt(pool.size)]
        activeEvent = ev
        eventTimer = 5.0f
        when (ev) {
            GameplayEvent.DRONE_SWARM -> {
                for (li in 0..4 step 2) spawnEnemy(EnemyType.COMBAT_DRONE, LANES[li], playerZ + 44f + li * 4f)
            }
            GameplayEvent.AMBUSH -> {
                spawnEnemy(EnemyType.ROBOTIC_WOLF, LANES[1], playerZ + 36f)
                spawnEnemy(EnemyType.ROBOTIC_WOLF, LANES[3], playerZ + 38f)
            }
            GameplayEvent.FALLING_DEBRIS -> {
                for (k in 0..2) {
                    spawnObstacle(ObstacleKind.FALLING_STRUCTURE, LANES[rng.nextInt(5)], 9f, playerZ + 30f + k * 7f)
                }
            }
            GameplayEvent.TRACK_COLLAPSE -> {
                for (k in 0..2) {
                    spawnObstacle(ObstacleKind.COLLAPSING_BRIDGE, LANES[(k * 2) % 5], 0f, playerZ + 28f + k * 6f)
                }
            }
            GameplayEvent.ENEMY_CONVOY -> {
                spawnEnemy(EnemyType.HEAVY_MECHA_SOLDIER, LANES[2], playerZ + 48f)
                spawnEnemy(EnemyType.ARMORED_SOLDIER, LANES[1], playerZ + 52f)
                spawnEnemy(EnemyType.ARMORED_SOLDIER, LANES[3], playerZ + 52f)
            }
            GameplayEvent.GIANT_ROBOT -> {
                spawnEnemy(EnemyType.GIANT_MECH_GUARDIAN, LANES[2], playerZ + 52f)
            }
            GameplayEvent.ENERGY_STORM -> {
                lightningFlash = 0.9f
                spawnObstacle(ObstacleKind.ENERGY_RING, LANES[rng.nextInt(5)], 0f, playerZ + 38f)
            }
            GameplayEvent.BONUS_ZONE -> {
                for (k in 0..4) spawnCollectible(ItemType.BLUE_CRYSTAL, LANES[k], 0.9f, playerZ + 26f + k * 3f)
            }
            GameplayEvent.SECRET_ROUTE -> {
                spawnObstacle(ObstacleKind.RAMP, LANES[0], 0f, playerZ + 30f)
                spawnCollectible(ItemType.DIVINE_RELIC, LANES[0], 3.0f, playerZ + 38f)
            }
            GameplayEvent.MINI_BOSS -> {
                spawnEnemy(
                    if (world.bossType == BossType.DIVINE_GODDESS) EnemyType.WINGED_GUARDIAN else EnemyType.MECHA_KNIGHT,
                    LANES[2], playerZ + 48f
                )
            }
            GameplayEvent.NONE -> {}
        }
    }

    private fun tryShoot() {
        if (fireCooldown > 0f) return
        val lvl = weaponLevels.getOrElse(currentWeapon.ordinal) { 1 } + tempWeaponBoost
        val petCritBonus = if (pet == PetId.SOLAR_DRAGON) 0.12f else 0f
        val isCrit = rng.nextFloat() < (0.20f + petCritBonus) || weakPointLocked
        val dmgMult = (1f + (lvl - 1) * 0.16f) *
            (if (powerGlovesTimer > 0f) 2.0f else 1f) *
            (if (isCrit) 1.65f else 1f)
        val dmg = currentWeapon.baseDamage * dmgMult
        fireCooldown = currentWeapon.fireInterval
        recoilTimer = 0.16f
        muzzleFlashTimer = 0.12f

        val speed = forwardSpeed + currentWeapon.projectileSpeed
        val vx = sin(aimYaw) * currentWeapon.projectileSpeed
        val vy = sin(aimPitch) * currentWeapon.projectileSpeed
        val muzzleY = playerY + if (hoverbikeTimer > 0f) 1.38f else 1.04f

        val c = currentWeapon.color
        if (currentWeapon.isDual) {
            fireProjectile(true, playerX - 0.42f, muzzleY, playerZ + 0.9f, vx, vy, speed, dmg, currentWeapon, isCrit)
            fireProjectile(true, playerX + 0.42f, muzzleY, playerZ + 0.9f, vx, vy, speed, dmg, currentWeapon, isCrit)
            val wpL = trackSpline.toWorldPos(playerZ + 1.2f, playerX - 0.42f, muzzleY, activeBranchIndex)
            val wpR = trackSpline.toWorldPos(playerZ + 1.2f, playerX + 0.42f, muzzleY, activeBranchIndex)
            addPointLight(wpR[0], wpR[1], wpR[2], c[0], c[1], c[2], 5.2f, 9f)
            spawnBurstWorld(wpL[0], wpL[1], wpL[2], 5, c[0], c[1], c[2], 3.8f)
            spawnBurstWorld(wpR[0], wpR[1], wpR[2], 5, c[0], c[1], c[2], 3.8f)
        } else {
            fireProjectile(true, playerX + 0.38f, muzzleY, playerZ + 1.0f, vx, vy, speed, dmg, currentWeapon, isCrit)
            val wp = trackSpline.toWorldPos(playerZ + 1.2f, playerX + 0.38f, muzzleY, activeBranchIndex)
            addPointLight(wp[0], wp[1], wp[2], c[0], c[1], c[2], 5.0f, 8.5f)
            spawnBurstWorld(wp[0], wp[1], wp[2], 8, c[0], c[1], c[2], 4.0f)
        }
        feedback?.onShoot(currentWeapon)
    }

    private fun fireProjectile(
        fromPlayer: Boolean,
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        damage: Float,
        weapon: WeaponType?,
        isCrit: Boolean = false,
        customColor: FloatArray? = null
    ) {
        val p = projectiles.firstOrNull { !it.active } ?: return
        p.active = true
        p.fromPlayer = fromPlayer
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.damage = damage
        p.isCrit = isCrit
        p.homingBoss = false
        p.life = if (fromPlayer) 1.6f else 3.2f
        if (weapon != null) {
            p.radius = weapon.beamWidth * 2.2f
            p.splashRadius = weapon.splashRadius
            p.isFreeze = weapon.isFreeze
            p.isChain = weapon.isChain
            p.isBeam = weapon.isBeam
            p.isMissile = weapon.isMissile
            val col = customColor ?: weapon.color
            p.r = col[0]; p.g = col[1]; p.b = col[2]
        } else {
            p.radius = 0.48f
            p.splashRadius = 0f
            p.isFreeze = false; p.isChain = false; p.isBeam = false; p.isMissile = false
            p.r = 1f; p.g = 0.22f; p.b = 0.44f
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
            if (obs.kind == ObstacleKind.FALLING_STRUCTURE && obs.z - playerZ < 24f && obs.y > 0f) {
                obs.y = (obs.y - 14f * dt * freezeScale).coerceAtLeast(0f)
            }
            if (obs.kind == ObstacleKind.COLLAPSING_BRIDGE && obs.z - playerZ < 10f) {
                obs.collapseTriggered = true
            }
            if (obs.kind == ObstacleKind.SECURITY_TURRET && obs.z - playerZ in 10f..48f) {
                obs.turretCooldown -= dt * freezeScale
                if (obs.turretCooldown <= 0f) {
                    obs.turretCooldown = 1.6f
                    fireProjectile(false, obs.x, 1.1f, obs.z - 0.8f, (playerX - obs.x) * 0.6f, 0f, forwardSpeed - 20f, 15f, null)
                }
            }

            if (obs.branchIndex != activeBranchIndex && trackSpline.sample(obs.z).splitOffset > 0.35f) continue

            val dz = abs(obs.z - playerZ)
            val dx = abs(obs.x - playerX)
            if (dz < obs.depth * 0.5f + 0.45f && dx < obs.width * 0.5f + 0.42f) {
                when (obs.kind) {
                    ObstacleKind.RAMP -> {
                        if (playerY < 2.2f) {
                            velY = 14.5f; isGrounded = false; canDoubleJump = true
                            feedback?.onJump(true)
                        }
                    }
                    ObstacleKind.WALL_RUN_PANEL -> {
                        if (wallRunTimer <= 0f) { wallRunTimer = 1.4f; canDoubleJump = true }
                    }
                    ObstacleKind.ZIPLINE_RAIL -> {
                        if (playerY > 1.4f && ziplineTimer <= 0f) ziplineTimer = 1.7f
                    }
                    ObstacleKind.GRAPPLE_ANCHOR -> {
                        if (grappleTimer <= 0f) { grappleTimer = 0.65f; canDoubleJump = true }
                    }
                    ObstacleKind.MOVING_PLATFORM -> {}
                    ObstacleKind.ENERGY_BARRIER, ObstacleKind.HYDRAULIC_HAMMER -> {
                        val playerTop = playerY + if (slideTimer > 0f) 0.72f else 1.65f
                        if (playerTop > obs.y && playerY < obs.y + obs.height) {
                            applyPlayerDamage(16f)
                            spawnBurstTrack(obs.z, obs.x, 1.0f, 14, 1f, 0.4f, 0.15f, 5f)
                            obs.active = false
                        }
                    }
                    else -> {
                        val playerTop = playerY + if (slideTimer > 0f) 0.72f else 1.65f
                        if (playerTop > obs.y && playerY < obs.y + obs.height - 0.15f) {
                            applyPlayerDamage(18f)
                            spawnBurstTrack(obs.z, obs.x, 0.9f, 18, 1f, 0.45f, 0.12f, 6.5f)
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

            if (c.branchIndex != activeBranchIndex && trackSpline.sample(c.z).splitOffset > 0.35f) continue

            val dx = playerX - c.x
            val dy = (playerY + 0.85f) - c.y
            val dz = playerZ - c.z
            val distSq = dx * dx + dy * dy + dz * dz
            val magnetRadius = when {
                magnetTimer > 0f -> 56f
                ufoTimer > 0f || jetpackTimer > 0f -> 36f
                hoverbikeTimer > 0f -> 28f
                else -> 11.0f
            } + pet.magnetBonus * pet.magnetBonus
            if (distSq < magnetRadius) {
                val pull = 12f * dt
                c.x += dx * pull; c.y += dy * pull; c.z += dz * pull
            }
            if (distSq < 1.65f) {
                collectItem(c.type)
                spawnBurstTrack(c.z, c.x, c.y, 10, c.type.color[0], c.type.color[1], c.type.color[2], 4f)
                c.active = false
            }
        }
    }

    private fun collectItem(item: ItemType) {
        feedback?.onPickup(item)
        xpRun += 10
        when (item) {
            ItemType.GOLDEN_ORB -> { coinsRun += 6; score += 60L }
            ItemType.BLUE_CRYSTAL -> { gemsRun += 1; score += 150L }
            ItemType.PURPLE_GEM -> { gemsRun += 3; score += 280L }
            ItemType.RAINBOW_CORE -> { gemsRun += 6; coinsRun += 25; score += 650L; skillCharge = (skillCharge + 0.4f).coerceAtMost(1f) }
            ItemType.JETPACK -> { jetpackTimer = 6.0f }
            ItemType.ENERGY_SHIELD -> { shieldTimer = 8.0f }
            ItemType.SPEED_SHOES -> { speedShoesTimer = 7.0f }
            ItemType.POWER_GLOVES -> { powerGlovesTimer = 10.0f }
            ItemType.HEALTH_POTION -> { health = (health + 42f).coerceAtMost(maxHealth) }
            ItemType.ARMOR_CRYSTAL -> { armor = (armor + 38f).coerceAtMost(maxArmor) }
            ItemType.REGEN_CORE -> { regenTimer = 10.0f }
            ItemType.MINI_DRONE -> { droneTimer = 12.0f }
            ItemType.UFO_TRANSFORM -> { ufoTimer = 7.5f; invulnTimer = maxOf(invulnTimer, 7.5f) }
            ItemType.TIME_FREEZE -> {
                timeFreezeTimer = 6.5f
                if (mode == GameMode.TIME_ATTACK) timeAttackRemaining += 8f
            }
            ItemType.INVINCIBILITY -> { invincibilityTimer = 6.5f }
            ItemType.MISSILE_PACK -> { currentWeapon = WeaponType.MINI_ROCKET; skillCharge = (skillCharge + 0.3f).coerceAtMost(1f) }
            ItemType.WEAPON_UPGRADE -> { tempWeaponBoost = (tempWeaponBoost + 1).coerceAtMost(4); score += 320L }
            ItemType.MAGNET_CORE -> { magnetTimer = 12.0f }
            ItemType.DIVINE_RELIC -> {
                health = maxHealth
                armor = maxArmor
                gemsRun += 10
                coinsRun += 120
                score += 1200L
                invincibilityTimer = maxOf(invincibilityTimer, 5.0f)
            }
            ItemType.HOVERBIKE -> {
                hoverbikeTimer = 9.0f
                shieldTimer = maxOf(shieldTimer, 2.5f)
                score += 250L
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val freezeScale = if (timeFreezeTimer > 0f) 0.25f else 1.0f
        for (e in enemies) {
            if (!e.active) continue
            if (e.isDying) {
                e.deathTimer += dt
                if (e.deathTimer >= 0.45f) e.active = false
                continue
            }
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
            e.turnYaw = atan2((playerX - e.x), (e.z - playerZ).coerceAtLeast(3f)) * 45f
            if (e.type.isFlying) {
                e.y = 1.6f + sin(e.animPhase) * 0.35f
            }

            val distZ = e.z - playerZ
            if (distZ in 8f..54f) {
                e.attackTimer -= dt * eScale
                e.isCharging = e.attackTimer < 0.45f
                if (e.attackTimer <= 0f) {
                    e.attackTimer = 1.85f + rng.nextFloat() * 1.1f
                    val dx = playerX - e.x
                    val dy = (playerY + 0.9f) - (e.y + 0.9f)
                    val len = sqrt(dx * dx + dy * dy + distZ * distZ).coerceAtLeast(1f)
                    val pSpeed = 24f
                    fireProjectile(
                        fromPlayer = false,
                        x = e.x, y = e.y + 0.9f, z = e.z - 0.8f,
                        vx = (dx / len) * pSpeed, vy = (dy / len) * pSpeed, vz = forwardSpeed - 18f,
                        damage = e.type.damage, weapon = null
                    )
                }
            }

            if (e.branchIndex != activeBranchIndex && trackSpline.sample(e.z).splitOffset > 0.35f) continue

            if (abs(e.z - playerZ) < 1.0f && abs(e.x - playerX) < 1.0f && abs(e.y - playerY) < 1.6f) {
                if (dashTimer > 0f || invincibilityTimer > 0f) {
                    damageEnemy(e, 180f, isCrit = true)
                } else {
                    applyPlayerDamage(e.type.damage)
                    damageEnemy(e, 90f, isCrit = false)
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
        boss.introTimer = 2.2f
        boss.armorStage = 0
        boss.x = 0f
        boss.y = if (bType == BossType.MECHA_DRAGON || bType == BossType.COSMIC_GUARDIAN) 2.2f else 0f
        boss.z = playerZ + 40f
        boss.attackCooldown = 2.2f
        boss.activeAttack = 0
        boss.attackKind = BossAttackKind.NONE
        boss.attackTimer = 0f
        boss.shockwaveRadius = 0f
        boss.weakPointExposed = true
        boss.defeatSlowMoDone = false
        cameraShake = 0.65f
        feedback?.onBossSpawn(bType)
        val wp = trackSpline.toWorldPos(boss.z, boss.x, boss.y + 3.5f, 1)
        addPointLight(wp[0], wp[1], wp[2], bType.glowColor[0], bType.glowColor[1], bType.glowColor[2], 7.0f, 1.5f)
    }

    private fun updateBoss(dt: Float) {
        if (!boss.active) return
        boss.animTime += dt
        boss.hitFlash = (boss.hitFlash - dt * 5f).coerceAtLeast(0f)
        boss.introTimer = (boss.introTimer - dt).coerceAtLeast(0f)

        val desiredZ = playerZ + 35f
        boss.z += (desiredZ - boss.z) * (10f * dt).coerceAtMost(1f)
        boss.x += (sin(boss.animTime * 1.15f) * 2.8f - boss.x) * (2.5f * dt).coerceAtMost(1f)

        val hpRatio = boss.hp / boss.maxHp.coerceAtLeast(1f)
        boss.phase = when {
            hpRatio < 0.35f -> 3
            hpRatio < 0.70f -> 2
            else -> 1
        }
        val newArmorStage = when {
            hpRatio < 0.35f -> 2
            hpRatio < 0.70f -> 1
            else -> 0
        }
        if (newArmorStage > boss.armorStage) {
            boss.armorStage = newArmorStage
            cameraShake = maxOf(cameraShake, 0.55f)
            spawnBurstTrack(boss.z, boss.x, boss.y + 3.8f, 28, 1f, 0.65f, 0.2f, 9f)
            feedback?.onExplosion(boss.x, boss.z, 0.85f)
        }

        val freezeScale = if (timeFreezeTimer > 0f) 0.35f else 1.0f
        if (boss.attackKind == BossAttackKind.NONE) {
            boss.weakPointExposed = true
            boss.shockwaveRadius = 0f
            boss.attackCooldown -= dt * freezeScale * (1f + (boss.phase - 1) * 0.28f)
            if (boss.attackCooldown <= 0f && boss.introTimer <= 0f) {
                val attackPool = when (boss.type) {
                    BossType.DIVINE_GODDESS -> listOf(
                        BossAttackKind.GODDESS_CELESTIAL_BEAM,
                        BossAttackKind.GODDESS_HOLY_RAIN,
                        BossAttackKind.GODDESS_ENERGY_SPHERE,
                        BossAttackKind.GODDESS_WINGS_EXPLOSION,
                        BossAttackKind.GODDESS_SUMMON_GUARDIANS,
                        BossAttackKind.GODDESS_CIRCULAR_WAVE,
                        BossAttackKind.GODDESS_LIGHT_SPEAR
                    )
                    else -> listOf(
                        BossAttackKind.MECHA_GROUND_SLAM,
                        BossAttackKind.MECHA_SHOULDER_CANNON,
                        BossAttackKind.MECHA_GUIDED_MISSILE,
                        BossAttackKind.MECHA_ENERGY_BEAM,
                        BossAttackKind.MECHA_ARM_SWEEP,
                        BossAttackKind.MECHA_SUMMON_DRONE,
                        BossAttackKind.MECHA_GIANT_SHOCKWAVE
                    )
                }
                boss.attackKind = attackPool[rng.nextInt(attackPool.size)]
                boss.activeAttack = boss.attackKind.ordinal
                boss.attackTimer = 2.2f
                boss.shockwaveRadius = 0.5f
                boss.targetLaneX = LANES[rng.nextInt(5)]
                boss.weakPointExposed = boss.attackKind != BossAttackKind.MECHA_ENERGY_BEAM &&
                    boss.attackKind != BossAttackKind.GODDESS_CELESTIAL_BEAM

                if (boss.attackKind == BossAttackKind.MECHA_SUMMON_DRONE) {
                    spawnEnemy(EnemyType.COMBAT_DRONE, -1.6f, playerZ + 40f)
                    spawnEnemy(EnemyType.COMBAT_DRONE, 1.6f, playerZ + 42f)
                } else if (boss.attackKind == BossAttackKind.GODDESS_SUMMON_GUARDIANS) {
                    spawnEnemy(EnemyType.CELESTIAL_SENTINEL, -1.6f, playerZ + 42f)
                    spawnEnemy(EnemyType.DIVINE_WARRIOR, 1.6f, playerZ + 44f)
                }
            }
        } else {
            boss.attackTimer -= dt * freezeScale
            when (boss.attackKind) {
                BossAttackKind.MECHA_ENERGY_BEAM, BossAttackKind.GODDESS_CELESTIAL_BEAM -> {
                    if (boss.attackTimer < 1.0f && abs(playerX - boss.x) < 1.45f && playerY < 1.8f) {
                        applyPlayerDamage(20f * dt * 4f)
                    }
                }
                BossAttackKind.MECHA_GROUND_SLAM, BossAttackKind.MECHA_GIANT_SHOCKWAVE,
                BossAttackKind.GODDESS_WINGS_EXPLOSION, BossAttackKind.GODDESS_CIRCULAR_WAVE -> {
                    boss.shockwaveRadius += 16f * dt * freezeScale
                    if (boss.attackTimer < 0.7f && playerY < 0.65f && abs(boss.z - playerZ - boss.shockwaveRadius) < 3.5f) {
                        applyPlayerDamage(16f)
                    }
                    if (boss.attackKind == BossAttackKind.MECHA_GROUND_SLAM && boss.attackTimer > 1.8f) {
                        cameraShake = maxOf(cameraShake, 0.35f)
                    }
                }
                BossAttackKind.GODDESS_HOLY_RAIN -> {
                    if (rng.nextFloat() < 0.16f) {
                        spawnObstacle(ObstacleKind.FALLING_STRUCTURE, boss.targetLaneX, 9.0f, playerZ + 22f)
                    }
                }
                else -> {
                    // Shoulder cannons, guided missiles, energy spheres, light spears, arm sweep
                    if ((boss.attackTimer * 3.5f).toInt() != ((boss.attackTimer + dt * freezeScale) * 3.5f).toInt()) {
                        for (spread in -1..1) {
                            fireProjectile(
                                fromPlayer = false,
                                x = boss.x + spread * 1.4f,
                                y = boss.y + 2.4f,
                                z = boss.z - 2f,
                                vx = spread * 2.4f + (if (boss.attackKind == BossAttackKind.MECHA_GUIDED_MISSILE) (playerX - boss.x) * 0.45f else 0f),
                                vy = -0.85f,
                                vz = forwardSpeed - 22f,
                                damage = 17f,
                                weapon = null
                            )
                        }
                    }
                }
            }
            if (boss.attackTimer <= 0f) {
                boss.attackKind = BossAttackKind.NONE
                boss.activeAttack = 0
                boss.shockwaveRadius = 0f
                boss.attackCooldown = 2.0f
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

            if (rng.nextFloat() < 0.55f) {
                val wp = trackSpline.toWorldPos(p.z, p.x, p.y, activeBranchIndex)
                spawnParticle(wp[0], wp[1], wp[2], 0f, 0f, 0f, if (p.isBeam) 0.42f else 0.24f, 0.16f, p.r, p.g, p.b, 0.9f)
            }

            if (p.fromPlayer) {
                var hit = false
                // Allow destroying Armored Wreckage & Mines!
                for (obs in obstacles) {
                    if (!obs.active || !obs.destructible) continue
                    if (abs(p.z - obs.z) < 1.5f && abs(p.x - obs.x) < p.radius + 0.9f) {
                        obs.hp -= p.damage
                        if (obs.hp <= 0f) {
                            obs.active = false
                            score += 120L
                            spawnBurstTrack(obs.z, obs.x, 0.8f, 16, 1f, 0.5f, 0.2f, 6f)
                        }
                        if (!p.isBeam) { p.active = false; hit = true; break }
                    }
                }
                if (!hit) {
                    for (e in enemies) {
                        if (!e.active || e.isDying) continue
                        if (abs(p.z - e.z) < 1.6f && abs(p.x - e.x) < p.radius + 0.95f && abs(p.y - (e.y + 0.9f)) < 1.7f) {
                            damageEnemy(e, p.damage, p.isCrit)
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
                }
                if (!hit && boss.active && abs(p.z - boss.z) < 3.6f && abs(p.x - boss.x) < 3.2f) {
                    val mult = if (boss.weakPointExposed) 1.40f else 0.8f
                    damageBoss(p.damage * mult, isWeakHit = boss.weakPointExposed)
                    val wp = trackSpline.toWorldPos(p.z, p.x, p.y, 1)
                    spawnBurstWorld(wp[0], wp[1], wp[2], 8, p.r, p.g, p.b, 4.5f)
                    addPointLight(wp[0], wp[1], wp[2], p.r, p.g, p.b, 3.6f, 8f)
                    if (!p.isBeam) p.active = false
                }
            } else {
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
        val wp = trackSpline.toWorldPos(z, x, 1.2f, activeBranchIndex)
        addPointLight(wp[0], wp[1], wp[2], r, g, b, 5.5f, 4.5f)
        spawnBurstWorld(wp[0], wp[1], wp[2], 26, r, g, b, 9.5f)
        cameraShake = maxOf(cameraShake, 0.25f)
        feedback?.onExplosion(x, z, 0.8f)
        for (e in enemies) {
            if (!e.active || e.isDying) continue
            val dx = e.x - x
            val dz = e.z - z
            if (dx * dx + dz * dz <= radius * radius) {
                damageEnemy(e, dmg, isCrit = false)
            }
        }
    }

    private fun triggerElectricChain(source: EnemyEntity, dmg: Float) {
        for (e in enemies) {
            if (!e.active || e.isDying || e === source) continue
            val dx = e.x - source.x
            val dz = e.z - source.z
            if (dx * dx + dz * dz < 49f) {
                damageEnemy(e, dmg, isCrit = false)
                spawnBurstTrack((e.z + source.z) * 0.5f, (e.x + source.x) * 0.5f, 1.2f, 8, 0.35f, 0.85f, 1f, 3.5f)
                break
            }
        }
    }

    private fun damageEnemy(e: EnemyEntity, dmg: Float, isCrit: Boolean) {
        e.hp -= dmg
        e.hitFlash = 1.0f
        if (isCrit) {
            critCountRun++
            lastCritTimer = 0.7f
            spawnBurstTrack(e.z, e.x, e.y + 1.1f, 10, 1f, 0.88f, 0.2f, 4.8f)
        } else {
            spawnBurstTrack(e.z, e.x, e.y + 0.9f, 6, 1f, 0.85f, 0.3f, 3.5f)
        }
        if (e.hp <= 0f && !e.isDying) {
            e.isDying = true
            e.deathTimer = 0f
            enemiesDefeatedRun++
            runEnemyKills[e.type] = (runEnemyKills[e.type] ?: 0) + 1
            combo++
            comboTimer = 4.0f
            val tierBonus = when (e.type.tier) {
                EnemyTier.LIGHT -> 220L
                EnemyTier.HEAVY -> 420L
                EnemyTier.ELITE -> 780L
            }
            score += tierBonus * combo.coerceAtLeast(1)
            xpRun += if (e.type.tier == EnemyTier.ELITE) 55 else 25
            skillCharge = (skillCharge + 0.14f).coerceAtMost(1f)
            val c = e.type.color
            val wp = trackSpline.toWorldPos(e.z, e.x, e.y + 1.1f, e.branchIndex)
            addPointLight(wp[0], wp[1], wp[2], c[0], c[1], c[2], 5.2f, 4.2f)
            spawnBurstWorld(wp[0], wp[1], wp[2], 24, c[0], c[1], c[2], 8.5f)
            feedback?.onExplosion(e.x, e.z, 0.65f)
            val drop = when {
                e.type.tier == EnemyTier.ELITE -> ItemType.DIVINE_RELIC
                rng.nextFloat() < 0.28f -> ItemType.HEALTH_POTION
                else -> ItemType.BLUE_CRYSTAL
            }
            spawnCollectible(drop, e.x, 0.85f, e.z, e.branchIndex)
        }
    }

    private fun damageBoss(dmg: Float, isWeakHit: Boolean) {
        if (!boss.active) return
        boss.hp -= dmg
        boss.hitFlash = 1.0f
        if (isWeakHit) {
            critCountRun++
            lastCritTimer = 0.6f
        }
        if (boss.hp <= 0f) {
            boss.hp = 0f
            boss.active = false
            bossesDefeatedRun++
            runBossKills[boss.type] = (runBossKills[boss.type] ?: 0) + 1
            bossRushStage++
            score += 4500L
            gemsRun += 15
            coinsRun += 220
            xpRun += 220
            cameraShake = 0.9f
            if (!boss.defeatSlowMoDone) {
                slowMoTimer = 1.25f
                boss.defeatSlowMoDone = true
            }
            val gc = boss.type.glowColor
            val wp = trackSpline.toWorldPos(boss.z, boss.x, boss.y + 3.2f, 1)
            addPointLight(wp[0], wp[1], wp[2], gc[0], gc[1], gc[2], 9.0f, 2.5f)
            spawnBurstWorld(wp[0], wp[1], wp[2], 72, gc[0], gc[1], gc[2], 14f)
            feedback?.onBossDefeat()

            if (mode == GameMode.ADVENTURE || (mode == GameMode.BOSS_RUSH && bossRushStage >= 5)) {
                isVictory = true
                animState = PlayerAnimState.VICTORY
                feedback?.onVictory()
            } else {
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
            cameraShake = maxOf(cameraShake, 0.25f)
            spawnBurstTrack(playerZ, playerX, playerY + 1f, 16, 0.2f, 0.9f, 1f, 6f)
            return
        }
        if (pet != PetId.NONE && petShieldCooldown <= 0f) {
            petShieldCooldown = pet.shieldCooldown
            invulnTimer = 0.7f
            cameraShake = maxOf(cameraShake, 0.2f)
            spawnBurstTrack(playerZ, playerX, playerY + 1.2f, 20, pet.glowColor, 6.5f)
            return
        }
        invulnTimer = 0.65f
        hitReactionTimer = 0.28f
        hitFlash = 1.0f
        cameraShake = maxOf(cameraShake, 0.55f)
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
        val sample = trackSpline.sample(z)
        if (sample.kind == TrackSegmentKind.SPLIT_ROUTE && sample.splitOffset > 0.4f) {
            // Left Secret Route (branch 0): Rare Divine Items & Rainbow Cores!
            spawnCollectible(ItemType.DIVINE_RELIC, 0f, 1.0f, z + 3f, branch = 0)
            spawnCollectible(ItemType.PURPLE_GEM, 0f, 1.0f, z + 7f, branch = 0)
            // Right Elite Route (branch 2): Elite/Heavy enemy + Bonus Gems!
            val elite = if (world.bossType == BossType.DIVINE_GODDESS) EnemyType.CELESTIAL_SENTINEL else EnemyType.MECHA_KNIGHT
            spawnEnemy(elite, 0f, z + 5f, branch = 2)
            spawnCollectible(ItemType.RAINBOW_CORE, 0f, 1.0f, z + 10f, branch = 2)
        }

        val r = rng.nextFloat()
        val lane = rng.nextInt(5)
        val laneX = LANES[lane]

        when {
            r < 0.30f -> {
                // Spawn among all 14 core obstacles!
                val obsPool = listOf(
                    ObstacleKind.INDUSTRIAL_CONTAINER,
                    ObstacleKind.ENERGY_BARRIER,
                    ObstacleKind.MECHANICAL_GATE,
                    ObstacleKind.ROBOTIC_CRUSHER,
                    ObstacleKind.HYDRAULIC_HAMMER,
                    ObstacleKind.ROTATING_BLADES,
                    ObstacleKind.LASER_GATE,
                    ObstacleKind.FALLING_STRUCTURE,
                    ObstacleKind.COLLAPSING_BRIDGE,
                    ObstacleKind.MECHANICAL_PILLAR,
                    ObstacleKind.ARMORED_WRECKAGE,
                    ObstacleKind.FLOATING_CRYSTAL,
                    ObstacleKind.ENERGY_RING,
                    ObstacleKind.SECURITY_TURRET
                )
                val kind = obsPool[rng.nextInt(obsPool.size)]
                val yOff = if (kind == ObstacleKind.FALLING_STRUCTURE) 8.5f else if (kind == ObstacleKind.ENERGY_BARRIER) 1.05f else 0f
                val obs = spawnObstacle(kind, laneX, yOff, z)
                if (kind == ObstacleKind.MECHANICAL_GATE || kind == ObstacleKind.LASER_GATE) {
                    obs?.vx = if (rng.nextBoolean()) 3.0f else -3.0f
                }
                spawnCollectible(ItemType.GOLDEN_ORB, LANES[(lane + 2) % 5], 0.85f, z)
            }
            r < 0.48f -> {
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
                        spawnObstacle(ObstacleKind.COLLAPSING_BRIDGE, laneX, 0f, z + 2f)
                        spawnCollectible(ItemType.PURPLE_GEM, laneX, 3.3f, z + 2f)
                    }
                }
            }
            else -> {
                val item = when {
                    mode == GameMode.TREASURE_HUNT && rng.nextFloat() < 0.45f -> ItemType.PURPLE_GEM
                    rng.nextFloat() < 0.16f -> ItemType.BLUE_CRYSTAL
                    else -> ItemType.GOLDEN_ORB
                }
                for (k in 0..3) {
                    spawnCollectible(item, laneX, 0.85f, z + k * 2.5f)
                }
            }
        }

        // Spawn Enemies (all 17 Tiers scaling smoothly with distance!)
        val enemyChance = when (mode) {
            GameMode.COMBAT_CHALLENGE -> 0.85f
            GameMode.BOSS_RUSH -> 0.25f
            else -> 0.50f
        }
        if (rng.nextFloat() < enemyChance) {
            val eLane = (lane + 1 + rng.nextInt(3)) % 5
            val tierBias = (rng.nextFloat() * 0.72f + (playerZ / 1400f).coerceAtMost(0.30f)).coerceIn(0f, 0.99f)
            val eType = EnemyType.forDifficulty(tierBias, world)
            spawnEnemy(eType, LANES[eLane], z + 6f)
        }

        // Spawn Power-Ups, Recovery & Rare Items
        if (rng.nextFloat() < 0.30f) {
            val pLane = rng.nextInt(5)
            val powerPool = listOf(
                ItemType.HEALTH_POTION, ItemType.ARMOR_CRYSTAL, ItemType.ENERGY_SHIELD,
                ItemType.JETPACK, ItemType.SPEED_SHOES, ItemType.POWER_GLOVES,
                ItemType.REGEN_CORE, ItemType.MINI_DRONE, ItemType.UFO_TRANSFORM,
                ItemType.TIME_FREEZE, ItemType.INVINCIBILITY, ItemType.RAINBOW_CORE,
                ItemType.MISSILE_PACK, ItemType.WEAPON_UPGRADE, ItemType.MAGNET_CORE,
                ItemType.DIVINE_RELIC, ItemType.HOVERBIKE
            )
            spawnCollectible(powerPool[rng.nextInt(powerPool.size)], LANES[pLane], 0.95f, z + 4f)
        }
    }

    private fun spawnEnemy(type: EnemyType, laneX: Float, sPos: Float, branch: Int = 1) {
        val e = enemies.firstOrNull { !it.active } ?: return
        e.active = true
        e.isDying = false
        e.deathTimer = 0f
        e.type = type
        e.branchIndex = branch
        e.x = laneX
        e.y = if (type.isFlying) 1.6f else 0f
        e.z = sPos
        e.vx = if (type.isFlying || type == EnemyType.ROBOTIC_WOLF || type == EnemyType.CYBERNETIC_BEAST) 2.2f else 0f
        e.maxHp = type.maxHp * (1f + playerZ / 2000f)
        e.hp = e.maxHp
        e.attackTimer = 1.0f + rng.nextFloat() * 1.2f
        e.freezeTimer = 0f
        e.hitFlash = 0f
    }

    private fun spawnObstacle(kind: ObstacleKind, x: Float, y: Float, z: Float, branch: Int = 1): ObstacleEntity? {
        val o = obstacles.firstOrNull { !it.active } ?: return null
        o.active = true
        o.kind = kind
        o.branchIndex = branch
        o.x = x; o.baseX = x
        o.y = y; o.z = z
        o.vx = 0f; o.vy = 0f
        o.phase = rng.nextFloat() * 6.28f
        o.turretCooldown = 1.2f
        o.collapseTriggered = false
        o.destructible = kind == ObstacleKind.ARMORED_WRECKAGE
        o.hp = 55f
        when (kind) {
            ObstacleKind.INDUSTRIAL_CONTAINER -> { o.width = 1.50f; o.height = 1.18f; o.depth = 1.25f }
            ObstacleKind.ENERGY_BARRIER -> { o.width = 1.55f; o.height = 1.15f; o.depth = 0.8f }
            ObstacleKind.LASER_GATE, ObstacleKind.MECHANICAL_GATE -> { o.width = 1.55f; o.height = 2.4f; o.depth = 0.6f }
            ObstacleKind.ROBOTIC_CRUSHER, ObstacleKind.HYDRAULIC_HAMMER -> { o.width = 1.45f; o.height = 1.8f; o.depth = 1.1f }
            ObstacleKind.ROTATING_BLADES, ObstacleKind.ENERGY_RING -> { o.width = 1.5f; o.height = 1.5f; o.depth = 0.8f }
            ObstacleKind.FALLING_STRUCTURE -> { o.width = 1.4f; o.height = 1.4f; o.depth = 1.4f }
            ObstacleKind.COLLAPSING_BRIDGE -> { o.width = 1.48f; o.height = 0.4f; o.depth = 1.75f }
            ObstacleKind.MECHANICAL_PILLAR, ObstacleKind.FLOATING_CRYSTAL -> { o.width = 1.2f; o.height = 2.8f; o.depth = 1.2f }
            ObstacleKind.ARMORED_WRECKAGE, ObstacleKind.SECURITY_TURRET -> { o.width = 1.3f; o.height = 1.3f; o.depth = 1.3f }
            ObstacleKind.RAMP -> { o.width = 1.55f; o.height = 0.9f; o.depth = 2.8f }
            ObstacleKind.MOVING_PLATFORM -> { o.width = 2.4f; o.height = 0.45f; o.depth = 5.5f }
            ObstacleKind.WALL_RUN_PANEL -> { o.width = 0.6f; o.height = 3.0f; o.depth = 8.0f }
            ObstacleKind.ZIPLINE_RAIL -> { o.width = 0.45f; o.height = 0.45f; o.depth = 9.0f }
            ObstacleKind.GRAPPLE_ANCHOR -> { o.width = 1.2f; o.height = 1.2f; o.depth = 1.2f }
        }
        return o
    }

    private fun spawnCollectible(type: ItemType, x: Float, y: Float, z: Float, branch: Int = 1) {
        val c = collectibles.firstOrNull { !it.active } ?: return
        c.active = true
        c.type = type
        c.branchIndex = branch
        c.x = x; c.y = y; c.z = z
        c.spin = rng.nextFloat() * 6.28f
        c.bobPhase = rng.nextFloat() * 6.28f
    }

    private fun spawnSceneryRow(z: Float) {
        for (side in intArrayOf(-1, 1)) {
            val prop = sceneryProps.firstOrNull { !it.active || it.z < playerZ - 26f } ?: continue
            prop.active = true
            prop.kind = rng.nextInt(4)
            prop.x = side * (8.5f + rng.nextFloat() * 8.5f)
            prop.y = -0.3f
            prop.z = z + rng.nextFloat() * 4f
            prop.sx = 1.3f + rng.nextFloat() * 2.4f
            prop.sy = 3.5f + rng.nextFloat() * 8.5f
            prop.sz = 1.3f + rng.nextFloat() * 2.4f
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
            val lx = playerX + (rng.nextFloat() - 0.5f) * 20f
            val ls = playerZ + 4f + rng.nextFloat() * 34f
            val wp = trackSpline.toWorldPos(ls, lx, 11f, activeBranchIndex)
            when (weather) {
                WeatherType.RAIN, WeatherType.STORM ->
                    spawnParticle(wp[0], wp[1], wp[2], -1.2f, -22f, -2f, 0.14f, 0.65f, 0.45f, 0.85f, 1f, 0.65f)
                WeatherType.SNOW ->
                    spawnParticle(wp[0], wp[1], wp[2], (rng.nextFloat() - 0.5f) * 2f, -4.5f, -1f, 0.22f, 1.5f, 0.92f, 0.96f, 1f, 0.85f)
                WeatherType.WIND ->
                    spawnParticle(wp[0], wp[1] - 6f, wp[2], -10f, 0.4f, -4f, 0.20f, 0.8f, 1f, 0.85f, 0.55f, 0.55f)
                WeatherType.FOG ->
                    spawnParticle(wp[0], wp[1] - 8f, wp[2], 0.5f, 0.2f, 0f, 1.2f, 1.4f, world.fogColor[0], world.fogColor[1], world.fogColor[2], 0.16f)
                else -> {}
            }
        }
    }

    private fun spawnBurstTrack(s: Float, laneX: Float, heightY: Float, count: Int, c: FloatArray, speed: Float) {
        val wp = trackSpline.toWorldPos(s, laneX, heightY, activeBranchIndex)
        spawnBurstWorld(wp[0], wp[1], wp[2], count, c[0], c[1], c[2], speed)
    }

    private fun spawnBurstTrack(s: Float, laneX: Float, heightY: Float, count: Int, r: Float, g: Float, b: Float, speed: Float) {
        val wp = trackSpline.toWorldPos(s, laneX, heightY, activeBranchIndex)
        spawnBurstWorld(wp[0], wp[1], wp[2], count, r, g, b, speed)
    }

    fun spawnBurstWorld(wx: Float, wy: Float, wz: Float, count: Int, r: Float, g: Float, b: Float, speed: Float) {
        for (i in 0 until count) {
            val vx = (rng.nextFloat() - 0.5f) * 2f * speed
            val vy = (rng.nextFloat() * 0.9f + 0.1f) * speed
            val vz = (rng.nextFloat() - 0.5f) * 2f * speed
            spawnParticle(wx, wy, wz, vx, vy, vz, 0.28f + rng.nextFloat() * 0.35f, 0.38f + rng.nextFloat() * 0.25f, r, g, b, 0.95f)
        }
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
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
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

    private fun auraColor(): FloatArray =
        if (aura == AuraId.NONE) character.eyeGlowColor else aura.color

    fun snapshot(fps: Int): HudSnapshot {
        val activePower = when {
            ufoTimer > 0f -> "UFO (${ufoTimer.toInt() + 1}s)"
            hoverbikeTimer > 0f -> "HOVERBIKE (${hoverbikeTimer.toInt() + 1}s)"
            invincibilityTimer > 0f -> "INVINCIBLE (${invincibilityTimer.toInt() + 1}s)"
            jetpackTimer > 0f -> "JETPACK (${jetpackTimer.toInt() + 1}s)"
            timeFreezeTimer > 0f -> "TIME FREEZE (${timeFreezeTimer.toInt() + 1}s)"
            powerGlovesTimer > 0f -> "2x DMG (${powerGlovesTimer.toInt() + 1}s)"
            speedShoesTimer > 0f -> "TURBO (${speedShoesTimer.toInt() + 1}s)"
            magnetTimer > 0f -> "MAGNET (${magnetTimer.toInt() + 1}s)"
            droneTimer > 0f -> "DRONE (${droneTimer.toInt() + 1}s)"
            else -> ""
        }
        val curTrack = trackSpline.sample(playerZ, activeBranchIndex)
        val trackLabel = if (curTrack.splitOffset > 0.35f) {
            when (activeBranchIndex) {
                0 -> "SECRET LEFT ROUTE"
                2 -> "ELITE RIGHT ROUTE"
                else -> "SPLIT CENTER ROUTE"
            }
        } else curTrack.kind.label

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
            critCountRun = critCountRun,
            lastCritTimer = lastCritTimer,
            weapon = currentWeapon,
            skillCharge = skillCharge,
            dashCooldown = dashCooldown,
            activeShieldTime = shieldTimer,
            hoverbikeTime = hoverbikeTimer,
            petName = if (pet == PetId.NONE) "" else pet.displayName,
            petShieldReady = pet != PetId.NONE && petShieldCooldown <= 0f,
            activePowerLabel = activePower,
            bossActive = boss.active,
            bossName = boss.type.displayName,
            bossSubtitle = boss.type.subtitle,
            bossHealth = boss.hp,
            bossMaxHealth = boss.maxHp,
            bossPhase = boss.phase,
            bossAttackWarning = if (boss.active) boss.attackKind.label else "",
            bossIntroBanner = if (boss.active && boss.introTimer > 0f) "${boss.type.displayName} — ${boss.type.subtitle}" else "",
            lockOnActive = lockOnActive,
            weakPointLock = weakPointLocked,
            trackSectionLabel = trackLabel,
            activeEventLabel = if (eventTimer > 0f) activeEvent.title else "",
            specialSectionLabel = specialSection.title,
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
