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
import com.example.game.model.ItemType
import com.example.game.model.TimeOfDay
import com.example.game.model.WeaponType
import com.example.game.world.BossEntity
import com.example.game.world.CollectibleEntity
import com.example.game.world.EnemyEntity
import com.example.game.world.ObstacleEntity
import com.example.game.world.ObstacleKind
import com.example.game.world.ProjectileEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `ai autopilot avoids imminent lane hazard and picks safe lane`() {
        val ai = AiAutopilotEngine()
        val obs = ObstacleEntity().apply {
            active = true
            kind = ObstacleKind.LASER_GATE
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
        repeat(120) {
            world.step(0.016f)
        }
        assertTrue(world.playerZ > 20f)
        assertTrue(world.score > 0L)
    }
}
