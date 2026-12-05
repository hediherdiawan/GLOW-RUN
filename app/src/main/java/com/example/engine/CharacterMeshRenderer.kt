package com.example.engine

import android.opengl.Matrix
import com.example.game.GameWorld
import com.example.game.model.AuraId
import com.example.game.model.BossType
import com.example.game.model.CharacterId
import com.example.game.model.EnemyType
import com.example.game.model.PlayerAnimState
import com.example.game.model.WeaponType
import com.example.game.world.BossEntity
import com.example.game.world.EnemyEntity
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class CharacterMeshRenderer(
    private val boxMesh: Mesh,
    private val sphereMesh: Mesh,
    private val cylinderMesh: Mesh,
    private val coneMesh: Mesh,
    private val torusMesh: Mesh
) {
    private val mRoot = FloatArray(16)
    private val mPart = FloatArray(16)
    private val mTmp = FloatArray(16)
    private val mGlbRoot = FloatArray(16)
    private var pipGlbModel: GlbModel? = null

    fun setPipGlbModel(model: GlbModel?) {
        pipGlbModel = model
    }

    fun drawPlayer(
        world: GameWorld,
        shader: ShaderProgram,
        isShadowPass: Boolean
    ) {
        val char = world.character
        val t = world.animTime
        val anim = world.animState
        val isSlide = anim == PlayerAnimState.SLIDING
        val isRun = anim == PlayerAnimState.RUNNING || anim == PlayerAnimState.SHOOTING
        val runCycle = t * 14f

        val pColor = floatArrayOf(
            char.primaryColor[0] * world.costume.tint[0],
            char.primaryColor[1] * world.costume.tint[1],
            char.primaryColor[2] * world.costume.tint[2]
        )
        val sColor = char.secondaryColor
        val eyeColor = char.eyeGlowColor

        // Root character transform
        Matrix.setIdentityM(mRoot, 0)
        Matrix.translateM(mRoot, 0, world.playerX, world.playerY, world.playerZ)

        // Dynamic body lean & flip
        val laneVelLean = ((GameWorld.LANES[world.targetLaneIndex] - world.playerX) * -12f).coerceIn(-28f, 28f)
        Matrix.rotateM(mRoot, 0, laneVelLean, 0f, 0f, 1f)
        if (isSlide) {
            Matrix.translateM(mRoot, 0, 0f, 0.36f, 0f)
            Matrix.rotateM(mRoot, 0, -68f, 1f, 0f, 0f)
        } else if (anim == PlayerAnimState.DOUBLE_JUMP) {
            Matrix.translateM(mRoot, 0, 0f, 0.7f, 0f)
            Matrix.rotateM(mRoot, 0, t * 720f, 1f, 0f, 0f)
            Matrix.translateM(mRoot, 0, 0f, -0.7f, 0f)
        } else if (anim == PlayerAnimState.WALL_RUN) {
            val wallTilt = if (world.playerX < 0f) -35f else 35f
            Matrix.rotateM(mRoot, 0, wallTilt, 0f, 0f, 1f)
        } else if (anim == PlayerAnimState.DASH) {
            Matrix.rotateM(mRoot, 0, 24f, 1f, 0f, 0f)
        } else if (anim == PlayerAnimState.VICTORY) {
            Matrix.translateM(mRoot, 0, 0f, abs(sin(t * 6f)) * 0.4f, 0f)
            Matrix.rotateM(mRoot, 0, t * 90f, 0f, 1f, 0f)
        } else if (anim == PlayerAnimState.DEFEAT) {
            Matrix.rotateM(mRoot, 0, 82f, 1f, 0f, 0f)
        }

        val bob = if (isRun) abs(sin(runCycle)) * 0.08f else sin(t * 2.5f) * 0.04f

        // UFO Transform vehicle
        if (world.ufoTimer > 0f && !isShadowPass) {
            drawPart(shader, torusMesh, 0f, 0.45f, 0f, 1.8f, 0.8f, 1.8f, 0f, 0f, 0f,
                floatArrayOf(0.55f, 0.35f, 1.0f), 0.8f, 0.15f, floatArrayOf(0.3f, 0.9f, 1f), 1.6f, isShadowPass)
            drawPart(shader, sphereMesh, 0f, 0.58f, 0f, 1.3f, 0.55f, 1.3f, 0f, 0f, 0f,
                floatArrayOf(0.2f, 0.85f, 1f), 0.3f, 0.1f, floatArrayOf(0.2f, 0.85f, 1f), 0.7f, isShadowPass)
        }

        val usePipGlb = char == CharacterId.PIP && pipGlbModel != null
        if (usePipGlb) {
            // The GLB supplies the body, head and outer ears. Keep face details
            // as small articulated PBR parts so expressions remain crisp.
            System.arraycopy(mRoot, 0, mGlbRoot, 0, 16)
            Matrix.translateM(mGlbRoot, 0, 0f, bob, 0f)
            pipGlbModel?.draw(shader, mGlbRoot, isShadowPass)

            val headY = 1.34f + bob
            drawPart(shader, sphereMesh, 0f, 0.76f + bob, 0.16f, 0.44f, 0.50f, 0.34f, 8f, 0f, 0f,
                sColor, 0.08f, 0.55f, sColor, 0f, isShadowPass)
            drawPart(shader, sphereMesh, 0f, headY - 0.08f, 0.30f, 0.32f, 0.22f, 0.26f, 0f, 0f, 0f,
                sColor, 0.05f, 0.55f, sColor, 0f, isShadowPass)
            drawPart(shader, sphereMesh, 0f, headY - 0.02f, 0.42f, 0.10f, 0.08f, 0.08f, 0f, 0f, 0f,
                floatArrayOf(0.08f, 0.08f, 0.12f), 0.2f, 0.2f, eyeColor, 0f, isShadowPass)

            for (side in floatArrayOf(-1f, 1f)) {
                // Dark eye mask, glossy eye, pupil and catchlight.
                drawPart(shader, sphereMesh, side * 0.255f, headY + 0.09f, 0.535f, 0.17f, 0.20f, 0.085f, 0f, 0f, 0f,
                    floatArrayOf(0.075f, 0.035f, 0.025f), 0.05f, 0.42f, eyeColor, 0.08f, isShadowPass)
                drawPart(shader, sphereMesh, side * 0.255f, headY + 0.06f, 0.605f, 0.105f, 0.125f, 0.055f, 0f, 0f, 0f,
                    floatArrayOf(1f, 0.94f, 0.82f), 0f, 0.18f, eyeColor, 0.12f, isShadowPass)
                drawPart(shader, sphereMesh, side * 0.235f, headY + 0.055f, 0.652f, 0.05f, 0.073f, 0.03f, 0f, 0f, 0f,
                    floatArrayOf(0.035f, 0.045f, 0.075f), 0.12f, 0.12f, eyeColor, 0.08f, isShadowPass)
                drawPart(shader, sphereMesh, side * 0.218f, headY + 0.095f, 0.676f, 0.022f, 0.029f, 0.014f, 0f, 0f, 0f,
                    floatArrayOf(1f, 1f, 1f), 0f, 0.05f, floatArrayOf(1f, 1f, 1f), 1.1f, isShadowPass)
                // Inner ear detail on top of the GLB outer ear.
                drawPart(shader, sphereMesh, side * 0.40f, headY + 0.45f, 0.17f, 0.11f, 0.22f, 0.055f, 0f, 0f, 0f,
                    sColor, 0.02f, 0.65f, eyeColor, 0.08f, isShadowPass)
            }
            // Small cyan neck ring keeps the signature Glow Run accent.
            drawPart(shader, torusMesh, 0f, 1.04f + bob, 0.03f, 0.36f, 0.36f, 0.36f, 0f, t * 28f, 0f,
                floatArrayOf(0.015f, 0.48f, 0.62f), 0.48f, 0.28f, floatArrayOf(0.015f, 0.48f, 0.62f), 0.42f, isShadowPass)
        } else {
                // Torso
                drawPart(shader, sphereMesh, 0f, 0.78f + bob, 0f, 0.64f, 0.72f, 0.54f, 8f, 0f, 0f,
                    pColor, if (char == CharacterId.BOLT) 0.75f else 0.12f, 0.45f, eyeColor, 0.06f, isShadowPass)
                // Belly patch
                drawPart(shader, sphereMesh, 0f, 0.76f + bob, 0.16f, 0.44f, 0.50f, 0.34f, 8f, 0f, 0f,
                    sColor, 0.08f, 0.55f, sColor, 0f, isShadowPass)

                // Head (large cute stylized proportion!)
                val headY = 1.34f + bob
                val headPitch = if (anim == PlayerAnimState.HIT) -20f else 0f
                drawPart(shader, sphereMesh, 0f, headY, 0.04f, 0.68f, 0.62f, 0.64f, headPitch, world.aimYaw * 25f, 0f,
                    pColor, if (char == CharacterId.BOLT) 0.7f else 0.1f, 0.42f, eyeColor, 0.04f, isShadowPass)

                // Cheek tufts / Snout
                drawPart(shader, sphereMesh, 0f, headY - 0.08f, 0.30f, 0.32f, 0.22f, 0.26f, 0f, 0f, 0f,
                    sColor, 0.05f, 0.55f, sColor, 0f, isShadowPass)
                drawPart(shader, sphereMesh, 0f, headY - 0.02f, 0.42f, 0.10f, 0.08f, 0.08f, 0f, 0f, 0f,
                    floatArrayOf(0.08f, 0.08f, 0.12f), 0.2f, 0.2f, eyeColor, 0f, isShadowPass)

                // Expressive Big Glowing Eyes + Specular Highlights
                for (side in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, sphereMesh, side * 0.14f, headY + 0.04f, 0.29f, 0.14f, 0.17f, 0.10f, 0f, 0f, 0f,
                        floatArrayOf(0.04f, 0.06f, 0.12f), 0.3f, 0.08f, eyeColor, 1.6f, isShadowPass)
                    drawPart(shader, sphereMesh, side * 0.16f, headY + 0.08f, 0.33f, 0.05f, 0.05f, 0.04f, 0f, 0f, 0f,
                        floatArrayOf(1f, 1f, 1f), 0f, 0.05f, floatArrayOf(1f, 1f, 1f), 2.5f, isShadowPass)
                }

                // Character-specific Ears / Horns / Antennae
                val earWiggle = sin(t * 7f) * 6f
                when (char) {
                    CharacterId.LUNA -> {
                        for (side in floatArrayOf(-1f, 1f)) {
                            drawPart(shader, cylinderMesh, side * 0.17f, headY + 0.46f, -0.02f, 0.13f, 0.56f, 0.11f,
                                -15f + earWiggle, 0f, side * -10f, pColor, 0.1f, 0.4f, eyeColor, 0.2f, isShadowPass)
                        }
                    }
                    CharacterId.BOLT -> {
                        drawPart(shader, cylinderMesh, 0f, headY + 0.42f, 0f, 0.05f, 0.32f, 0.05f, 0f, 0f, 0f,
                            sColor, 0.8f, 0.2f, eyeColor, 0.3f, isShadowPass)
                        drawPart(shader, sphereMesh, 0f, headY + 0.60f, 0f, 0.12f, 0.12f, 0.12f, 0f, 0f, 0f,
                            eyeColor, 0.2f, 0.1f, eyeColor, 2.4f, isShadowPass)
                    }
                    CharacterId.NOVA -> {
                        drawPart(shader, torusMesh, 0f, headY + 0.44f, 0f, 0.45f, 0.45f, 0.45f, 0f, t * 80f, 0f,
                            eyeColor, 0.5f, 0.1f, eyeColor, 2.0f, isShadowPass)
                    }
                    else -> {
                        // Articulated pointed/round ears (PIP, SHADOW, KIKO, REX, MOCHI)
                        val earHeight = if (char == CharacterId.KIKO || char == CharacterId.MOCHI) 0.22f else 0.34f
                        for (side in floatArrayOf(-1f, 1f)) {
                            drawPart(shader, coneMesh, side * 0.22f, headY + 0.32f, 0f, 0.20f, earHeight, 0.16f,
                                0f, 0f, side * (-22f + earWiggle), pColor, 0.1f, 0.45f, eyeColor, 0.15f, isShadowPass)
                            drawPart(shader, coneMesh, side * 0.22f, headY + 0.31f, 0.05f, 0.11f, earHeight * 0.65f, 0.08f,
                                0f, 0f, side * (-22f + earWiggle), sColor, 0.05f, 0.5f, eyeColor, 0.35f, isShadowPass)
                        }
                    }
                }
        }

        // Dynamic Multi-Segment Bushy Tail (PIP / REX / SHADOW / etc.)
        val tailWag = sin(t * 8f) * 22f
        val tailCount = if (char == CharacterId.SHADOW) 2 else 1
        for (ti in 0 until tailCount) {
            val sideOff = if (tailCount == 2) (if (ti == 0) -0.14f else 0.14f) else 0f
            drawPart(shader, sphereMesh, sideOff, 0.62f + bob, -0.34f, 0.24f, 0.24f, 0.42f,
                22f, tailWag, 0f, pColor, 0.1f, 0.5f, eyeColor, 0.1f, isShadowPass)
            drawPart(shader, sphereMesh, sideOff * 1.4f, 0.72f + bob, -0.58f, 0.20f, 0.20f, 0.32f,
                28f, tailWag * 1.3f, 0f, sColor, 0.1f, 0.45f, eyeColor, 0.45f, isShadowPass)
        }

        // Backpack / Jetpack Accessory
        val bpColor = world.backpack.color
        drawPart(shader, boxMesh, 0f, 0.84f + bob, -0.30f, 0.36f, 0.42f, 0.22f, 6f, 0f, 0f,
            floatArrayOf(0.18f, 0.22f, 0.32f), 0.75f, 0.25f, bpColor, 0.45f, isShadowPass)
        for (side in floatArrayOf(-1f, 1f)) {
            drawPart(shader, cylinderMesh, side * 0.12f, 0.76f + bob, -0.38f, 0.10f, 0.28f, 0.10f, 12f, 0f, 0f,
                bpColor, 0.6f, 0.2f, bpColor, if (world.jetpackTimer > 0f) 2.5f else 0.8f, isShadowPass)
        }

        // Articulated Legs & Glowing Shoes
        val legSwing = if (isRun) sin(runCycle) * 44f else if (!world.isGrounded) -28f else 0f
        for (side in floatArrayOf(-1f, 1f)) {
            val swing = if (side < 0f) legSwing else -legSwing
            drawPart(shader, cylinderMesh, side * 0.16f, 0.30f, 0f, 0.16f, 0.46f, 0.16f,
                swing, 0f, 0f, pColor, 0.15f, 0.45f, eyeColor, 0f, isShadowPass)
            // Glowing Cyber Shoe
            drawPart(shader, boxMesh, side * 0.16f, 0.09f + (if (swing > 0) 0.06f else 0f), 0.06f, 0.19f, 0.14f, 0.30f,
                swing * 0.5f, 0f, 0f, eyeColor, 0.65f, 0.22f, eyeColor, 0.65f, isShadowPass)
        }

        // Arms & Equipped 3D Weapon
        val armSwing = if (isRun) -legSwing * 0.7f else 0f
        drawPart(shader, cylinderMesh, -0.38f, 0.76f + bob, 0.04f, 0.14f, 0.42f, 0.14f,
            armSwing, 0f, 16f, pColor, 0.15f, 0.45f, eyeColor, 0f, isShadowPass)
        // Right arm aims weapon
        val aimPitchDeg = Math.toDegrees(world.aimPitch.toDouble()).toFloat()
        val aimYawDeg = Math.toDegrees(world.aimYaw.toDouble()).toFloat()
        val recoilZ = -world.recoilTimer * 0.8f
        drawPart(shader, cylinderMesh, 0.38f, 0.82f + bob, 0.14f + recoilZ * 0.4f, 0.14f, 0.42f, 0.14f,
            -75f - aimPitchDeg, aimYawDeg, -10f, pColor, 0.15f, 0.45f, eyeColor, 0.1f, isShadowPass)

        // 3D Weapon Model
        drawWeapon(world.currentWeapon, 0.40f, 0.88f + bob, 0.46f + recoilZ, aimPitchDeg, aimYawDeg, shader, isShadowPass)
        if (world.currentWeapon.isDual) {
            drawWeapon(world.currentWeapon, -0.40f, 0.88f + bob, 0.46f + recoilZ, aimPitchDeg, aimYawDeg, shader, isShadowPass)
        }

        // Mini Drone floating companion
        if (world.droneTimer > 0f && !isShadowPass) {
            val droneY = 1.95f + sin(t * 5f) * 0.16f
            drawPart(shader, sphereMesh, 1.05f, droneY, 0.15f, 0.34f, 0.24f, 0.34f, 0f, t * 140f, 0f,
                floatArrayOf(0.95f, 0.82f, 0.2f), 0.8f, 0.2f, floatArrayOf(0f, 0.95f, 1f), 1.4f, isShadowPass)
        }

        // Energy Shield / Invincibility Bubble + Aura Ring
        if (!isShadowPass && (world.shieldTimer > 0f || world.invincibilityTimer > 0f)) {
            val sc = if (world.invincibilityTimer > 0f) floatArrayOf(1f, 0.85f, 0.2f) else floatArrayOf(0.2f, 0.9f, 1f)
            drawPart(shader, torusMesh, 0f, 0.90f, 0f, 1.9f, 1.9f, 1.9f, 75f, t * 180f, 0f,
                sc, 0.3f, 0.1f, sc, 1.9f, isShadowPass)
        } else if (!isShadowPass && world.aura != AuraId.NONE) {
            drawPart(shader, torusMesh, 0f, 0.08f, 0f, 1.35f, 0.5f, 1.35f, 0f, t * 110f, 0f,
                world.aura.color, 0.4f, 0.15f, world.aura.color, 1.3f, isShadowPass)
        }
    }

    private fun drawWeapon(
        weapon: WeaponType,
        x: Float, y: Float, z: Float,
        pitch: Float, yaw: Float,
        shader: ShaderProgram,
        isShadowPass: Boolean
    ) {
        val c = weapon.color
        val len = when (weapon) {
            WeaponType.LASER_RIFLE, WeaponType.RAINBOW_CANNON -> 0.78f
            WeaponType.PHOTON_CANNON, WeaponType.MINI_ROCKET -> 0.68f
            else -> 0.52f
        }
        val thick = when (weapon) {
            WeaponType.PHOTON_CANNON, WeaponType.MINI_ROCKET -> 0.20f
            else -> 0.13f
        }
        drawPart(shader, boxMesh, x, y, z, thick, thick * 1.1f, len,
            -pitch, yaw, 0f, floatArrayOf(0.18f, 0.22f, 0.30f), 0.85f, 0.22f, c, 0.4f, isShadowPass)
        drawPart(shader, cylinderMesh, x, y + 0.03f, z + len * 0.42f, thick * 0.65f, len * 0.5f, thick * 0.65f,
            90f - pitch, yaw, 0f, c, 0.75f, 0.15f, c, 1.6f, isShadowPass)
    }

    fun drawEnemy(e: EnemyEntity, shader: ShaderProgram, isShadowPass: Boolean) {
        Matrix.setIdentityM(mRoot, 0)
        Matrix.translateM(mRoot, 0, e.x, e.y, e.z)
        val c = if (e.hitFlash > 0.1f) floatArrayOf(1f, 1f, 1f)
        else if (e.freezeTimer > 0f) floatArrayOf(0.45f, 0.92f, 1f)
        else e.type.color
        val glow = if (e.isCharging) floatArrayOf(1f, 0.25f, 0.2f) else c
        val glowStr = if (e.isCharging) 2.4f else 0.9f

        when (e.type) {
            EnemyType.SLIME_MONSTER -> {
                val squash = 1f + sin(e.animPhase) * 0.14f
                drawPart(shader, sphereMesh, 0f, 0.6f, 0f, 1.25f * squash, 1.15f / squash, 1.25f * squash,
                    0f, 0f, 0f, c, 0.15f, 0.12f, glow, glowStr, isShadowPass)
            }
            EnemyType.DRONE -> {
                drawPart(shader, sphereMesh, 0f, 0.3f, 0f, 0.9f, 0.55f, 0.9f, 0f, e.animPhase * 45f, 0f,
                    c, 0.8f, 0.2f, glow, glowStr, isShadowPass)
                drawPart(shader, torusMesh, 0f, 0.3f, 0f, 1.35f, 0.6f, 1.35f, 0f, e.animPhase * 90f, 0f,
                    glow, 0.5f, 0.2f, glow, 1.5f, isShadowPass)
            }
            EnemyType.ARMORED_BOT -> {
                drawPart(shader, boxMesh, 0f, 1.05f, 0f, 1.45f, 1.65f, 1.15f, 0f, 0f, 0f,
                    c, 0.85f, 0.28f, glow, glowStr, isShadowPass)
                drawPart(shader, sphereMesh, 0f, 1.35f, 0.58f, 0.42f, 0.42f, 0.25f, 0f, 0f, 0f,
                    glow, 0.2f, 0.1f, glow, 2.2f, isShadowPass)
            }
            else -> {
                drawPart(shader, boxMesh, 0f, 0.85f, 0f, 0.95f, 1.10f, 0.85f, 0f, sin(e.animPhase) * 8f, 0f,
                    c, 0.72f, 0.32f, glow, glowStr * 0.7f, isShadowPass)
                drawPart(shader, sphereMesh, 0f, 1.52f, 0.1f, 0.62f, 0.55f, 0.62f, 0f, 0f, 0f,
                    c, 0.6f, 0.25f, glow, glowStr, isShadowPass)
            }
        }
    }

    fun drawBoss(boss: BossEntity, shader: ShaderProgram, isShadowPass: Boolean) {
        if (!boss.active) return
        Matrix.setIdentityM(mRoot, 0)
        Matrix.translateM(mRoot, 0, boss.x, boss.y, boss.z)
        val t = boss.animTime
        val primary = if (boss.hitFlash > 0.1f) floatArrayOf(1f, 0.95f, 0.9f) else boss.type.primaryColor
        val glow = boss.type.glowColor
        val pulse = 1.4f + sin(t * 6f) * 0.4f

        when (boss.type) {
            BossType.GIANT_SLIME -> {
                val sq = 1f + sin(t * 4f) * 0.12f
                drawPart(shader, sphereMesh, 0f, 2.2f, 0f, 4.6f * sq, 4.2f / sq, 4.4f * sq, 0f, 0f, 0f,
                    primary, 0.15f, 0.10f, glow, 0.8f, isShadowPass)
                drawPart(shader, sphereMesh, 0f, 2.3f, 1.7f, 1.3f, 1.3f, 0.9f, 0f, 0f, 0f,
                    glow, 0.2f, 0.1f, glow, pulse * 1.4f, isShadowPass)
            }
            BossType.MECHA_DRAGON -> {
                drawPart(shader, boxMesh, 0f, 2.4f, 0f, 2.6f, 2.0f, 4.2f, sin(t * 3f) * 6f, 0f, 0f,
                    primary, 0.85f, 0.22f, glow, 0.7f, isShadowPass)
                // Articulated Mech Wings
                val flap = sin(t * 5f) * 24f
                for (side in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, boxMesh, side * 3.1f, 2.8f, -0.3f, 3.8f, 0.25f, 1.8f, 0f, 0f, side * flap,
                        primary, 0.8f, 0.25f, glow, 1.1f, isShadowPass)
                }
                // Dragon Core
                drawPart(shader, sphereMesh, 0f, 2.4f, 2.2f, 1.2f, 1.2f, 1.2f, 0f, 0f, 0f,
                    glow, 0.3f, 0.1f, glow, pulse * 1.6f, isShadowPass)
            }
            BossType.COSMIC_GUARDIAN -> {
                drawPart(shader, sphereMesh, 0f, 2.8f, 0f, 2.6f, 3.2f, 2.6f, 0f, t * 40f, 0f,
                    primary, 0.85f, 0.15f, glow, 1.2f, isShadowPass)
                drawPart(shader, torusMesh, 0f, 2.8f, 0f, 5.2f, 1.4f, 5.2f, 28f, t * 90f, 15f,
                    glow, 0.6f, 0.15f, glow, pulse * 1.5f, isShadowPass)
                drawPart(shader, torusMesh, 0f, 2.8f, 0f, 4.4f, 1.2f, 4.4f, -32f, -t * 110f, 0f,
                    glow, 0.6f, 0.15f, glow, pulse * 1.3f, isShadowPass)
            }
            else -> { // TITAN_ROBOT, SHADOW_BEAST
                drawPart(shader, boxMesh, 0f, 2.4f, 0f, 3.4f, 3.6f, 2.4f, 0f, sin(t * 2f) * 8f, 0f,
                    primary, 0.88f, 0.26f, glow, 0.6f, isShadowPass)
                drawPart(shader, sphereMesh, 0f, 4.4f, 0.2f, 1.8f, 1.6f, 1.6f, 0f, 0f, 0f,
                    primary, 0.8f, 0.22f, glow, 0.8f, isShadowPass)
                // Glowing Weak Point Core
                drawPart(shader, sphereMesh, 0f, 2.5f, 1.25f, 1.15f, 1.15f, 0.7f, 0f, 0f, 0f,
                    glow, 0.2f, 0.1f, glow, if (boss.weakPointExposed) pulse * 1.8f else 0.7f, isShadowPass)
                // Giant Arms
                for (side in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, cylinderMesh, side * 2.4f, 2.2f + sin(t * 4f + side) * 0.35f, 0.5f, 0.9f, 2.6f, 0.9f,
                        -35f, 0f, 0f, primary, 0.85f, 0.25f, glow, 0.9f, isShadowPass)
                }
            }
        }
    }

    private fun drawPart(
        shader: ShaderProgram,
        mesh: Mesh,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        rx: Float, ry: Float, rz: Float,
        albedo: FloatArray,
        metallic: Float,
        roughness: Float,
        emissive: FloatArray,
        emissiveStrength: Float,
        isShadowPass: Boolean
    ) {
        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, lx, ly, lz)
        if (ry != 0f) Matrix.rotateM(mPart, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(mPart, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(mPart, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(mPart, 0, sx, sy, sz)
        Matrix.multiplyMM(mTmp, 0, mRoot, 0, mPart, 0)

        shader.setMat4("uModel", mTmp)
        if (!isShadowPass) {
            shader.setVec3("uAlbedo", albedo)
            shader.setFloat("uMetallic", metallic)
            shader.setFloat("uRoughness", roughness)
            shader.setVec3("uEmissive", emissive)
            shader.setFloat("uEmissiveStrength", emissiveStrength)
            shader.setInt("uMaterialMode", 0)
            shader.setVec4("uColorTint", 1f, 1f, 1f, 1f)
        }
        mesh.draw()
    }
}
