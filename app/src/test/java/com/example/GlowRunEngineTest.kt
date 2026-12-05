package com.example

import com.example.data.PlayerProgress
import com.example.game.GameWorld
import com.example.game.ai.AiAutopilotEngine
import com.example.game.input.RunnerInputMapper
import com.example.game.input.RunnerVerticalAction
import com.example.game.input.ScreenHorizontalDirection
import com.example.game.input.ScreenVerticalDirection
import com.example.game.model.AiSettings
import com.example.game.model.AiState
import com.example.game.model.BossAttackKind
import com.example.game.model.BossType
import com.example.game.model.CodexCategory
import com.example.game.model.EnemyTier
import com.example.game.model.EnemyType
import com.example.game.model.ItemType
import com.example.game.model.PetId
import com.example.game.model.TimeOfDay
import com.example.game.model.WeaponType
import com.example.game.model.WorldId
import com.example.game.world.BossEntity
import com.example.game.world.CollectibleEntity
import com.example.game.world.EnemyEntity
import com.example.game.world.ObstacleEntity
import com.example.game.world.ObstacleKind
import com.example.game.world.ProjectileEntity
import com.example.game.world.TrackSegmentKind
import com.example.game.world.TrackSpline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GlowRunEngineTest {

    @Test
    fun `screen controls map to visible player directions`() {
        // Camera looks toward +Z, so positive world X is screen-left.
        assertEquals(1, RunnerInputMapper.laneDelta(ScreenHorizontalDirection.LEFT))
        assertEquals(-1, RunnerInputMapper.laneDelta(ScreenHorizontalDirection.RIGHT))
        assertEquals(RunnerVerticalAction.JUMP, RunnerInputMapper.verticalAction(ScreenVerticalDirection.UP))
        assertEquals(RunnerVerticalAction.SLIDE, RunnerInputMapper.verticalAction(ScreenVerticalDirection.DOWN))
    }

    @Test
    fun `dynamic 3d track spline maintains continuity and split route branches`() {
        val spline = TrackSpline()
        spline.ensureGeneratedUpTo(600f)

        val f0 = spline.sample(1f, 1)
        assertTrue(f0.rightX > 0.9f)

        var foundCurve = false
        var foundSplit = false
        var prev = spline.sample(0f, 1)
        var s = 2f
        while (s <= 560f) {
            val cur = spline.sample(s, 1)
            val dx = cur.x - prev.x
            val dy = cur.y - prev.y
            val dz = cur.z - prev.z
            val stepLen = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            assertTrue("Spline step must remain smooth and continuous", stepLen in 1.7f..2.3f)
            if (cur.kind == TrackSegmentKind.CURVE_LEFT || cur.kind == TrackSegmentKind.SPIRAL_UP) {
                foundCurve = true
            }
            if (cur.kind == TrackSegmentKind.SPLIT_ROUTE && cur.splitOffset > 1.5f) {
                foundSplit = true
                val left = spline.sample(s, 0)
                val center = spline.sample(s, 1)
                val right = spline.sample(s, 2)
                val leftDist = kotlin.math.hypot(left.x - center.x, left.z - center.z)
                val rightDist = kotlin.math.hypot(right.x - center.x, right.z - center.z)
                assertTrue(leftDist > 1.4f)
                assertTrue(rightDist > 1.4f)
            }
            prev = cur
            s += 2f
        }
        assertTrue("Spline should produce curved/spiral segments", foundCurve)
        assertTrue("Spline should produce triple split route branches", foundSplit)
    }

    @Test
    fun `catalog contains 10 stages, 17 enemy tiers, and legacy world save compatibility`() {
        assertEquals(10, WorldId.entries.size)
        assertEquals(17, EnemyType.entries.size)
        assertEquals(6, EnemyType.entries.count { it.tier == EnemyTier.LIGHT })
        assertEquals(6, EnemyType.entries.count { it.tier == EnemyTier.HEAVY })
        assertEquals(5, EnemyType.entries.count { it.tier == EnemyTier.ELITE })
        assertEquals(WorldId.NEON_CYBER_CITY, WorldId.fromSavedName("FUTURE_CITY"))
        assertEquals(WorldId.SKY_TEMPLE, WorldId.fromSavedName("SKY_ISLAND"))
        assertEquals(WorldId.DIVINE_DIMENSION, WorldId.fromSavedName("COSMIC_ARENA"))
    }

    @Test
    fun `ai autopilot avoids imminent lane hazard and picks safe lane`() {
        val ai = AiAutopilotEngine()
        val obs = ObstacleEntity().apply {
            active = true
            kind = ObstacleKind.ROTATING_BLADES
            x = 0f
            y = 0f
            z = 10f
            width = 1.5f
        }
        val decision = ai.evaluate(
            dt = 0.016f,
            settings = AiSettings(secretUnlocked = true, active = true, fullAutopilot = true),
            manualOverrideActive = false,
            playerX = 0f, playerY = 0f, playerZ = 0f, playerVelY = 0f,
            forwardSpeed = 16f, isGrounded = true, isSliding = false, canDoubleJump = true,
            dashCooldown = 0f, skillCharge = 0f,
            hp = 100f, maxHp = 100f, armor = 50f, maxArmor = 50f, activeShieldTime = 0f,
            currentWeapon = WeaponType.PLASMA_BLASTER,
            obstacles = listOf(obs),
            collectibles = emptyList(),
            enemies = emptyList(),
            projectiles = emptyList(),
            boss = BossEntity(),
            victoryReached = false
        )
        assertNotEquals(2, decision.desiredLaneIndex)
        assertEquals(AiState.EVADE, decision.state)
    }

    @Test
    fun `ai autopilot enters recovery mode at critical hp and seeks health potion`() {
        val ai = AiAutopilotEngine()
        val potion = CollectibleEntity().apply {
            active = true
            type = ItemType.HEALTH_POTION
            x = -3.2f
            y = 0.9f
            z = 12f
        }
        val decision = ai.evaluate(
            dt = 0.016f,
            settings = AiSettings(secretUnlocked = true, active = true, fullAutopilot = true, autoRecovery = true),
            manualOverrideActive = false,
            playerX = 0f, playerY = 0f, playerZ = 0f, playerVelY = 0f,
            forwardSpeed = 16f, isGrounded = true, isSliding = false, canDoubleJump = true,
            dashCooldown = 0f, skillCharge = 1f,
            hp = 20f, maxHp = 100f, armor = 10f, maxArmor = 50f, activeShieldTime = 0f,
            currentWeapon = WeaponType.PLASMA_BLASTER,
            obstacles = emptyList(),
            collectibles = listOf(potion),
            enemies = emptyList(),
            projectiles = emptyList(),
            boss = BossEntity(),
            victoryReached = false
        )
        assertEquals(AiState.RECOVERY, decision.state)
        assertEquals(0, decision.desiredLaneIndex)
        assertTrue(decision.requestSkill)
    }

    @Test
    fun `ai autopilot locks onto boss weak point and jumps shockwaves`() {
        val ai = AiAutopilotEngine()
        val bossExposed = BossEntity().apply {
            active = true
            type = BossType.TITAN_MECHA
            x = 1.6f
            y = 0f
            z = 34f
            hp = 900f
            maxHp = 1550f
            weakPointExposed = true
            attackKind = BossAttackKind.NONE
        }
        val lockDec = ai.evaluate(
            dt = 0.016f,
            settings = AiSettings(secretUnlocked = true, active = true, fullAutopilot = true, autoAimAndShoot = true),
            manualOverrideActive = false,
            playerX = 0f, playerY = 0f, playerZ = 0f, playerVelY = 0f,
            forwardSpeed = 16f, isGrounded = true, isSliding = false, canDoubleJump = true,
            dashCooldown = 0f, skillCharge = 0f,
            hp = 100f, maxHp = 100f, armor = 50f, maxArmor = 50f, activeShieldTime = 0f,
            currentWeapon = WeaponType.PLASMA_BLASTER,
            obstacles = emptyList(),
            collectibles = emptyList(),
            enemies = emptyList(),
            projectiles = emptyList(),
            boss = bossExposed,
            victoryReached = false
        )
        assertEquals(AiState.LOCK_ON, lockDec.state)
        assertTrue(lockDec.requestShoot)
        assertTrue(lockDec.hasAimTarget)

        val bossSlam = BossEntity().apply {
            active = true
            type = BossType.TITAN_MECHA
            x = 1.6f
            y = 0f
            z = 34f
            hp = 900f
            maxHp = 1550f
            weakPointExposed = true
            attackKind = BossAttackKind.MECHA_GROUND_SLAM
            attackTimer = 0.35f
        }
        val evadeDec = ai.evaluate(
            dt = 0.016f,
            settings = AiSettings(secretUnlocked = true, active = true, fullAutopilot = true, autoAimAndShoot = true),
            manualOverrideActive = false,
            playerX = 0f, playerY = 0f, playerZ = 0f, playerVelY = 0f,
            forwardSpeed = 16f, isGrounded = true, isSliding = false, canDoubleJump = true,
            dashCooldown = 0f, skillCharge = 0f,
            hp = 100f, maxHp = 100f, armor = 50f, maxArmor = 50f, activeShieldTime = 0f,
            currentWeapon = WeaponType.PLASMA_BLASTER,
            obstacles = emptyList(),
            collectibles = emptyList(),
            enemies = emptyList(),
            projectiles = emptyList(),
            boss = bossSlam,
            victoryReached = false
        )
        assertTrue(evadeDec.requestJump)
        assertEquals(AiState.EVADE, evadeDec.state)
    }

    @Test
    fun `ai autopilot selects secret left branch when recovering or right elite branch when healthy`() {
        val ai = AiAutopilotEngine()
        val recoveryDec = ai.evaluate(
            dt = 0.016f,
            settings = AiSettings(secretUnlocked = true, active = true, fullAutopilot = true, autoRecovery = true),
            manualOverrideActive = false,
            playerX = 0f, playerY = 0f, playerZ = 10f, playerVelY = 0f,
            forwardSpeed = 16f, isGrounded = true, isSliding = false, canDoubleJump = true,
            dashCooldown = 0f, skillCharge = 0f,
            hp = 50f, maxHp = 100f, armor = 50f, maxArmor = 50f, activeShieldTime = 0f,
            currentWeapon = WeaponType.PLASMA_BLASTER,
            obstacles = emptyList(),
            collectibles = emptyList(),
            enemies = emptyList(),
            projectiles = emptyList(),
            boss = BossEntity(),
            victoryReached = false,
            upcomingSegment = TrackSegmentKind.SPLIT_ROUTE
        )
        assertEquals(AiState.SECRET_ROUTE, recoveryDec.state)
        assertEquals(0, recoveryDec.desiredLaneIndex)

        val healthyDec = AiAutopilotEngine().evaluate(
            dt = 0.016f,
            settings = AiSettings(secretUnlocked = true, active = true, fullAutopilot = true),
            manualOverrideActive = false,
            playerX = 0f, playerY = 0f, playerZ = 10f, playerVelY = 0f,
            forwardSpeed = 16f, isGrounded = true, isSliding = false, canDoubleJump = true,
            dashCooldown = 0f, skillCharge = 0f,
            hp = 100f, maxHp = 100f, armor = 50f, maxArmor = 50f, activeShieldTime = 0f,
            currentWeapon = WeaponType.PLASMA_BLASTER,
            obstacles = emptyList(),
            collectibles = emptyList(),
            enemies = emptyList(),
            projectiles = emptyList(),
            boss = BossEntity(),
            victoryReached = false,
            upcomingSegment = TrackSegmentKind.SPLIT_ROUTE
        )
        assertEquals(AiState.SECRET_ROUTE, healthyDec.state)
        assertEquals(4, healthyDec.desiredLaneIndex)
    }

    @Test
    fun `ai autopilot engages combat and aims at enemy`() {
        val ai = AiAutopilotEngine()
        val enemy = EnemyEntity().apply {
            active = true
            x = 1.6f
            y = 0f
            z = 22f
            hp = 40f
            maxHp = 40f
            isCharging = true
        }
        val decision = ai.evaluate(
            dt = 0.016f,
            settings = AiSettings(secretUnlocked = true, active = true, fullAutopilot = true, autoAimAndShoot = true),
            manualOverrideActive = false,
            playerX = 0f, playerY = 0f, playerZ = 0f, playerVelY = 0f,
            forwardSpeed = 16f, isGrounded = true, isSliding = false, canDoubleJump = true,
            dashCooldown = 0f, skillCharge = 0f,
            hp = 100f, maxHp = 100f, armor = 50f, maxArmor = 50f, activeShieldTime = 0f,
            currentWeapon = WeaponType.PLASMA_BLASTER,
            obstacles = emptyList(),
            collectibles = emptyList(),
            enemies = listOf(enemy),
            projectiles = emptyList<ProjectileEntity>(),
            boss = BossEntity(),
            victoryReached = false
        )
        assertTrue(decision.requestShoot)
        assertTrue(decision.hasAimTarget)
        assertEquals(1.6f, decision.aimTargetX, 0.01f)
    }

    @Test
    fun `game world advances distance and score cleanly under ai autopilot`() {
        val world = GameWorld()
        world.startRun(
            PlayerProgress(),
            TimeOfDay.NOON,
            AiSettings(secretUnlocked = true, active = true, fullAutopilot = true)
        )
        repeat(180) {
            world.step(0.016f)
        }
        assertTrue(world.playerZ > 30f)
        assertTrue(world.score > 0L)
    }

    @Test
    fun `hoverbike boosts speed while preserving shooting muzzle flash glow`() {
        val world = GameWorld()
        world.startRun(
            PlayerProgress(selectedPet = PetId.SOLAR_DRAGON),
            TimeOfDay.NIGHT,
            AiSettings()
        )
        world.step(0.016f)
        val baseSpeed = world.forwardSpeed

        world.hoverbikeTimer = 8.0f
        world.setFiring(true, fromManual = true)
        world.step(0.016f)

        assertTrue(world.forwardSpeed > baseSpeed * 1.25f)
        assertTrue(world.muzzleFlashTimer > 0f)
        assertTrue(world.projectiles.any { it.active && it.fromPlayer })
        val snap = world.snapshot(60)
        assertTrue(snap.hoverbikeTime > 7.5f)
        assertEquals(PetId.SOLAR_DRAGON.displayName, snap.petName)
        assertTrue(snap.petShieldReady)
    }

    @Test
    fun `3d codex inspection orbits zooms and triggers glowing preview`() {
        val world = GameWorld()
        world.startCodexPreview(PlayerProgress(selectedPet = PetId.MECHA_POD), TimeOfDay.NOON)
        assertTrue(world.isCodexPreview)
        val startYaw = world.codexYaw
        val startZoom = world.codexZoom

        world.codexCategory = CodexCategory.BOSSES
        world.codexBoss = BossType.TITAN_MECHA
        world.rotateCodex(0.75f, 0.15f)
        world.zoomCodex(1.25f)
        world.triggerCodexAction()

        assertEquals(startYaw + 0.75f, world.codexYaw, 0.001f)
        assertTrue(world.codexZoom > startZoom)
        assertTrue(world.codexActionTimer > 1.0f)
        assertTrue(world.muzzleFlashTimer > 0f)
    }
}
