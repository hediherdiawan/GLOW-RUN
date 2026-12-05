package com.example.game.ai

import com.example.game.model.AiSettings
import com.example.game.model.AiState
import com.example.game.model.BossAttackKind
import com.example.game.model.ItemType
import com.example.game.model.WeaponType
import com.example.game.world.BossEntity
import com.example.game.world.CollectibleEntity
import com.example.game.world.EnemyEntity
import com.example.game.world.ObstacleEntity
import com.example.game.world.ObstacleKind
import com.example.game.world.ProjectileEntity
import com.example.game.world.TrackSegmentKind
import kotlin.math.abs

data class AiDecision(
    val state: AiState = AiState.RUN,
    val desiredLaneIndex: Int = 2,
    val requestJump: Boolean = false,
    val requestSlide: Boolean = false,
    val requestDash: Boolean = false,
    val requestShoot: Boolean = false,
    val requestSkill: Boolean = false,
    val recommendedWeapon: WeaponType? = null,
    val aimTargetX: Float = 0f,
    val aimTargetY: Float = 1.0f,
    val aimTargetZ: Float = 20f,
    val hasAimTarget: Boolean = false,
    val threatDescription: String = ""
)

class AiAutopilotEngine {
    companion object {
        val LANES = floatArrayOf(-3.2f, -1.6f, 0.0f, 1.6f, 3.2f)
    }

    var currentState: AiState = AiState.EXPLORE
        private set

    private val laneRisk = FloatArray(5)
    private val laneBonus = FloatArray(5)
    private var decisionCooldown = 0f
    private var lastChosenLane = 2

    fun evaluate(
        dt: Float,
        settings: AiSettings,
        manualOverrideActive: Boolean,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        playerVelY: Float,
        forwardSpeed: Float,
        isGrounded: Boolean,
        isSliding: Boolean,
        canDoubleJump: Boolean,
        dashCooldown: Float,
        skillCharge: Float,
        hp: Float,
        maxHp: Float,
        armor: Float,
        maxArmor: Float,
        activeShieldTime: Float,
        currentWeapon: WeaponType,
        obstacles: List<ObstacleEntity>,
        collectibles: List<CollectibleEntity>,
        enemies: List<EnemyEntity>,
        projectiles: List<ProjectileEntity>,
        boss: BossEntity,
        victoryReached: Boolean,
        upcomingSegment: TrackSegmentKind = TrackSegmentKind.STRAIGHT
    ): AiDecision {
        if (victoryReached) {
            currentState = AiState.VICTORY
            return AiDecision(state = AiState.VICTORY, threatDescription = "STAGE CLEAR")
        }

        val hpRatio = (hp / maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val armorRatio = (armor / maxArmor.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val isCriticalHealth = settings.autoRecovery && hpRatio < 0.34f
        val needsRecovery = settings.autoRecovery && (hpRatio < 0.58f || armorRatio < 0.30f)

        val currentLane = nearestLaneIndex(playerX)
        laneRisk.fill(0f)
        laneBonus.fill(0f)

        // Spline awareness: on Triple Split Route, prefer Left Secret Route (lane 0) for rare loot/recovery
        // or Right Elite Route (lane 4) when healthy for bonus XP/combo!
        var splitRouteHint = false
        if (upcomingSegment == TrackSegmentKind.SPLIT_ROUTE) {
            splitRouteHint = true
            if (needsRecovery) {
                laneBonus[0] += 1.6f
            } else {
                laneBonus[0] += 0.9f
                laneBonus[4] += 1.1f
            }
        }

        // 1. Predictive Collision Detection across all 14 Obstacles + Parkour Shortcuts
        val lookaheadDist = (forwardSpeed * 1.75f).coerceIn(22f, 54f)
        var immediateObstacleJump = false
        var immediateObstacleSlide = false
        var immediateObstacleDash = false
        var imminentThreatText = ""
        var highestThreatWeight = 0f

        for (obs in obstacles) {
            if (!obs.active) continue
            val dz = obs.z - playerZ
            if (dz < -1.0f || dz > lookaheadDist) continue

            val tti = dz / forwardSpeed.coerceAtLeast(6f)
            val predictedX = if (obs.vx != 0f) {
                (obs.x + obs.vx * tti).coerceIn(-3.5f, 3.5f)
            } else {
                obs.x
            }

            for (li in 0 until 5) {
                val lx = LANES[li]
                val halfSpan = obs.width * 0.5f + 0.62f
                val dx = abs(lx - predictedX)
                if (dx < halfSpan) {
                    val urgency = (1f - (tti / 1.75f)).coerceIn(0.08f, 1f)
                    when (obs.kind) {
                        ObstacleKind.RAMP, ObstacleKind.WALL_RUN_PANEL, ObstacleKind.ZIPLINE_RAIL, ObstacleKind.GRAPPLE_ANCHOR -> {
                            laneBonus[li] += if (isCriticalHealth) 2.5f else 1.4f
                        }
                        ObstacleKind.MOVING_PLATFORM -> {
                            laneBonus[li] += 0.9f
                        }
                        ObstacleKind.ENERGY_BARRIER, ObstacleKind.HYDRAULIC_HAMMER -> {
                            laneRisk[li] += 0.85f * urgency
                            if (li == currentLane && tti < 0.56f && !isSliding) {
                                immediateObstacleSlide = true
                                if (urgency > highestThreatWeight) {
                                    highestThreatWeight = urgency
                                    imminentThreatText = "SLIDE HAZARD"
                                }
                            }
                        }
                        ObstacleKind.INDUSTRIAL_CONTAINER, ObstacleKind.COLLAPSING_BRIDGE, ObstacleKind.ROTATING_BLADES, ObstacleKind.ARMORED_WRECKAGE -> {
                            laneRisk[li] += 1.35f * urgency
                            if (li == currentLane && tti < 0.54f && isGrounded) {
                                immediateObstacleJump = true
                                if (urgency > highestThreatWeight) {
                                    highestThreatWeight = urgency
                                    imminentThreatText = "JUMP HAZARD"
                                }
                            }
                        }
                        else -> {
                            // MECHANICAL_GATE, ROBOTIC_CRUSHER, LASER_GATE, FALLING_STRUCTURE, MECHANICAL_PILLAR, FLOATING_CRYSTAL, ENERGY_RING, SECURITY_TURRET
                            laneRisk[li] += 2.25f * urgency
                            if (li == currentLane && tti < 0.58f && urgency > highestThreatWeight) {
                                highestThreatWeight = urgency
                                imminentThreatText = "EVADE ${obs.kind.name}"
                            }
                        }
                    }
                }
            }
        }

        // 2. Enemy Projectiles & Enemy Bodies Avoidance
        for (p in projectiles) {
            if (!p.active || p.fromPlayer) continue
            val dz = p.z - playerZ
            if (dz < -0.6f || dz > lookaheadDist * 0.85f) continue
            val relSpeed = (forwardSpeed - p.vz).coerceAtLeast(8f)
            val tti = dz / relSpeed
            val predX = p.x + p.vx * tti
            for (li in 0 until 5) {
                if (abs(LANES[li] - predX) < (p.radius + 0.82f)) {
                    val u = (1f - tti / 1.4f).coerceIn(0.1f, 1f)
                    laneRisk[li] += 2.6f * u
                    if (li == currentLane && tti < 0.44f && u > highestThreatWeight) {
                        highestThreatWeight = u
                        imminentThreatText = "DODGE SHOT"
                        if (dashCooldown <= 0f && playerY < 1.2f) immediateObstacleDash = true
                    }
                }
            }
        }

        for (e in enemies) {
            if (!e.active || e.isDying) continue
            val dz = e.z - playerZ
            if (dz < -0.5f || dz > lookaheadDist) continue
            val tti = dz / forwardSpeed.coerceAtLeast(6f)
            for (li in 0 until 5) {
                if (abs(LANES[li] - e.x) < 1.15f) {
                    val risk = (1.6f + (if (e.isCharging) 0.9f else 0f)) * (1f - tti / 1.8f).coerceIn(0.15f, 1f)
                    laneRisk[li] += if (isCriticalHealth) risk * 1.8f else risk
                }
            }
        }

        // 3. Boss Attack Pattern Avoidance (Titan Mecha + Divine Goddess + Classic Bosses)
        if (boss.active) {
            val k = boss.attackKind
            if (k.jumpToDodge && isGrounded && boss.attackTimer < 1.0f) {
                immediateObstacleJump = true
                imminentThreatText = "JUMP ${k.label}"
            }
            when (k) {
                BossAttackKind.MECHA_ENERGY_BEAM, BossAttackKind.GODDESS_CELESTIAL_BEAM -> {
                    for (li in 0 until 5) {
                        if (abs(LANES[li] - boss.x) < 2.0f) {
                            laneRisk[li] += 3.4f
                            imminentThreatText = k.label
                        }
                    }
                }
                BossAttackKind.GODDESS_HOLY_RAIN, BossAttackKind.MECHA_GUIDED_MISSILE, BossAttackKind.GODDESS_LIGHT_SPEAR -> {
                    for (li in 0 until 5) {
                        if (abs(LANES[li] - boss.targetLaneX) < 1.8f) {
                            laneRisk[li] += 3.0f
                            imminentThreatText = k.label
                        }
                    }
                }
                else -> {}
            }
        }

        // 4. Intelligent Item Value & Risk Assessment
        if (settings.autoItemCollection) {
            for (c in collectibles) {
                if (!c.active) continue
                val dz = c.z - playerZ
                if (dz < 0f || dz > lookaheadDist * 0.9f) continue
                val li = nearestLaneIndex(c.x)
                val distWeight = (1f - dz / lookaheadDist).coerceIn(0.15f, 1f)
                val baseVal = when (c.type) {
                    ItemType.HEALTH_POTION, ItemType.REGEN_CORE, ItemType.DIVINE_RELIC ->
                        if (hpRatio < 0.45f) 4.8f else if (hpRatio < 0.80f) 2.5f else 1.8f
                    ItemType.ARMOR_CRYSTAL ->
                        if (armorRatio < 0.35f) 3.4f else 1.2f
                    ItemType.ENERGY_SHIELD, ItemType.INVINCIBILITY ->
                        if (isCriticalHealth) 4.0f else 2.1f
                    ItemType.MISSILE_PACK, ItemType.WEAPON_UPGRADE -> 2.4f
                    ItemType.POWER_GLOVES, ItemType.MINI_DRONE, ItemType.UFO_TRANSFORM, ItemType.TIME_FREEZE, ItemType.MAGNET_CORE -> 2.1f
                    ItemType.HOVERBIKE -> 2.6f
                    ItemType.JETPACK, ItemType.SPEED_SHOES -> if (isCriticalHealth) 2.4f else 1.5f
                    ItemType.RAINBOW_CORE -> 2.3f
                    ItemType.PURPLE_GEM -> 1.3f
                    ItemType.BLUE_CRYSTAL -> 0.95f
                    ItemType.GOLDEN_ORB -> 0.55f
                }
                val riskPenalty = laneRisk[li] * (if (c.type.isRecovery) 0.55f else 1.35f)
                val netUtility = baseVal * distWeight - riskPenalty
                if (netUtility > 0f) {
                    laneBonus[li] += netUtility
                }
            }
        }

        // 5. Choose Best Lane
        decisionCooldown = (decisionCooldown - dt).coerceAtLeast(0f)
        var bestLane = currentLane
        var bestScore = Float.NEGATIVE_INFINITY
        for (li in 0 until 5) {
            val laneTravelPenalty = abs(li - currentLane) * 0.14f
            val stickiness = if (li == lastChosenLane) 0.18f else 0f
            val score = laneBonus[li] - laneRisk[li] * 2.4f - laneTravelPenalty + stickiness
            if (score > bestScore) {
                bestScore = score
                bestLane = li
            }
        }

        if (bestLane != lastChosenLane && laneRisk[lastChosenLane] < 0.45f && decisionCooldown > 0f) {
            bestLane = lastChosenLane
        } else {
            lastChosenLane = bestLane
            decisionCooldown = 0.14f
        }

        val currentRisk = laneRisk[currentLane]
        if (currentRisk > 1.35f && laneRisk[bestLane] > 1.0f) {
            if (isGrounded) immediateObstacleJump = true
            else if (canDoubleJump && playerVelY < 1.5f) immediateObstacleJump = true
            else if (dashCooldown <= 0f) immediateObstacleDash = true
        }

        // 6. Intelligent Target Prioritization & Boss Weak-Point Lock-On
        var bestTargetX = 0f
        var bestTargetY = 1.2f
        var bestTargetZ = playerZ + 28f
        var bestTargetScore = -1f
        var hasTarget = false
        var lockWeakPoint = false
        var desiredWeapon: WeaponType? = null

        if (settings.autoAimAndShoot && (!isCriticalHealth || boss.active)) {
            for (e in enemies) {
                if (!e.active || e.isDying) continue
                val dz = e.z - playerZ
                if (dz < 1.5f || dz > 62f) continue
                val blockingPenalty = if (abs(e.x - LANES[bestLane]) < 1.2f) 1.5f else 0f
                val attackingBonus = if (e.isCharging) 2.2f else 0f
                val finishBonus = if (e.hp < e.maxHp * 0.35f) 1.3f else 0f
                val dmgThreat = e.type.damage * 0.08f
                val distFactor = (1f - dz / 64f).coerceIn(0.1f, 1f)
                val targetScore = (1.5f + blockingPenalty + attackingBonus + finishBonus + dmgThreat) * distFactor
                if (targetScore > bestTargetScore) {
                    bestTargetScore = targetScore
                    bestTargetX = e.x
                    bestTargetY = e.y + 0.9f
                    bestTargetZ = e.z
                    hasTarget = true
                }
            }

            if (boss.active && (!hasTarget || boss.weakPointExposed || bestTargetScore < 2.2f)) {
                bestTargetX = boss.x
                bestTargetY = if (boss.weakPointExposed) boss.y + 3.8f else boss.y + 2.6f
                bestTargetZ = boss.z
                hasTarget = true
                lockWeakPoint = boss.weakPointExposed
                desiredWeapon = if (boss.weakPointExposed) WeaponType.PHOTON_CANNON else WeaponType.MINI_ROCKET
            } else if (hasTarget) {
                val dist = bestTargetZ - playerZ
                desiredWeapon = when {
                    enemies.count { it.active && abs(it.z - bestTargetZ) < 6f } >= 2 -> WeaponType.ELECTRIC_CHAIN
                    dist > 34f -> WeaponType.LASER_RIFLE
                    dist < 14f -> WeaponType.FREEZE_BLASTER
                    else -> WeaponType.PLASMA_BLASTER
                }
            }
        }

        // 7. Skill & Recovery Trigger
        val useSkill = settings.autoRecovery && skillCharge >= 1f && (
            isCriticalHealth && activeShieldTime <= 0f ||
                (boss.active && boss.weakPointExposed) ||
                enemies.count { it.active && it.z - playerZ in 4f..24f } >= 3
            )

        // 8. Finite State Machine
        currentState = when {
            isCriticalHealth -> AiState.RECOVERY
            currentRisk > 0.85f || immediateObstacleJump || immediateObstacleSlide || immediateObstacleDash -> AiState.EVADE
            lockWeakPoint -> AiState.LOCK_ON
            boss.active -> AiState.BOSS_FIGHT
            splitRouteHint && (bestLane == 0 || bestLane == 4) -> AiState.SECRET_ROUTE
            hasTarget -> AiState.COMBAT
            laneBonus[bestLane] > 0.6f -> AiState.COLLECT
            needsRecovery -> AiState.RECOVERY
            else -> AiState.RUN
        }

        if (manualOverrideActive) {
            return AiDecision(
                state = currentState,
                desiredLaneIndex = currentLane,
                requestJump = settings.autoDodgeOnly && immediateObstacleJump,
                requestSlide = settings.autoDodgeOnly && immediateObstacleSlide,
                requestDash = settings.autoDodgeOnly && immediateObstacleDash,
                requestShoot = settings.autoAimAndShoot && hasTarget,
                requestSkill = false,
                recommendedWeapon = if (settings.autoAimAndShoot) desiredWeapon else null,
                aimTargetX = bestTargetX,
                aimTargetY = bestTargetY,
                aimTargetZ = bestTargetZ,
                hasAimTarget = hasTarget,
                threatDescription = "MANUAL OVERRIDE"
            )
        }

        val fullOrDodge = settings.fullAutopilot || settings.autoDodgeOnly
        return AiDecision(
            state = currentState,
            desiredLaneIndex = if (fullOrDodge) bestLane else currentLane,
            requestJump = fullOrDodge && immediateObstacleJump,
            requestSlide = fullOrDodge && immediateObstacleSlide,
            requestDash = fullOrDodge && immediateObstacleDash,
            requestShoot = (settings.fullAutopilot || settings.autoAimAndShoot) && hasTarget,
            requestSkill = (settings.fullAutopilot || settings.autoRecovery) && useSkill,
            recommendedWeapon = if (settings.fullAutopilot && desiredWeapon != currentWeapon) desiredWeapon else null,
            aimTargetX = bestTargetX,
            aimTargetY = bestTargetY,
            aimTargetZ = bestTargetZ,
            hasAimTarget = hasTarget,
            threatDescription = imminentThreatText.ifEmpty { currentState.label }
        )
    }

    private fun nearestLaneIndex(x: Float): Int {
        var best = 2
        var bestD = Float.MAX_VALUE
        for (i in LANES.indices) {
            val d = abs(LANES[i] - x)
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        return best
    }
}
