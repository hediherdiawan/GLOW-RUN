package com.example.engine

import android.opengl.Matrix
import com.example.game.GameWorld
import com.example.game.model.AuraId
import com.example.game.model.CharacterId
import com.example.game.model.PetId
import com.example.game.model.PlayerAnimState
import com.example.game.model.WeaponType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class CharacterMeshRenderer(
    private val boxMesh: Mesh,
    private val sphereMesh: Mesh,
    private val capsuleMesh: Mesh,
    private val cylinderMesh: Mesh,
    private val coneMesh: Mesh,
    private val torusMesh: Mesh,
    private val wingMesh: Mesh,
    private val hoverbikeBodyMesh: Mesh,
    private val muzzleStarMesh: Mesh,
    private val crystalClusterMesh: Mesh
) {
    private val mRoot = FloatArray(16)
    private val mPetRoot = FloatArray(16)
    private val mPart = FloatArray(16)
    private val mTmp = FloatArray(16)
    private val mGlbRoot = FloatArray(16)
    private var pipGlbModel: GlbModel? = null

    private val darkMetal = floatArrayOf(0.14f, 0.17f, 0.24f)
    private val cyberArmor = floatArrayOf(0.20f, 0.26f, 0.36f)
    private val cyanGlow = floatArrayOf(0.0f, 0.96f, 1.0f)
    private val warmWhite = floatArrayOf(1f, 0.97f, 0.90f)
    private val zeroEmissive = floatArrayOf(0f, 0f, 0f)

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
        val isHoverbike = world.hoverbikeTimer > 0f

        // Root character transform aligned smoothly along 3D spline track surface
        world.trackSpline.buildFrameMatrix(mRoot, world.playerZ, world.playerX, world.playerY, world.activeBranchIndex)

        // Dynamic body lean & flip
        val laneVelLean = ((GameWorld.LANES[world.targetLaneIndex] - world.playerX) * -13f).coerceIn(-30f, 30f)
        Matrix.rotateM(mRoot, 0, laneVelLean, 0f, 0f, 1f)
        if (isSlide && !isHoverbike) {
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

        // Render UFO or 3D Hoverbike underneath rider
        if (world.ufoTimer > 0f && !isShadowPass) {
            drawPart(shader, torusMesh, 0f, 0.45f, 0f, 1.8f, 0.8f, 1.8f, 0f, 0f, 0f,
                floatArrayOf(0.55f, 0.35f, 1.0f), 0.8f, 0.15f, floatArrayOf(0.3f, 0.9f, 1f), 1.6f, isShadowPass)
            drawPart(shader, sphereMesh, 0f, 0.58f, 0f, 1.3f, 0.55f, 1.3f, 0f, 0f, 0f,
                floatArrayOf(0.2f, 0.85f, 1f), 0.3f, 0.1f, floatArrayOf(0.2f, 0.85f, 1f), 0.7f, isShadowPass)
        }
        if (isHoverbike) {
            drawHoverbikeChassis(t, world.muzzleFlashTimer, world.currentWeapon.color, shader, isShadowPass)
            Matrix.translateM(mRoot, 0, 0f, 0.42f, -0.10f)
            Matrix.rotateM(mRoot, 0, 12f, 1f, 0f, 0f)
        }

        drawCharacterBodyAndWeapon(
            world = world,
            char = char,
            isRiding = isHoverbike,
            shader = shader,
            isShadowPass = isShadowPass
        )

        // Draw active 3D Companion Pet hovering alongside the runner
        if (world.pet != PetId.NONE) {
            val petHover = sin(world.petAnimPhase) * 0.15f
            world.trackSpline.buildFrameMatrix(
                mPetRoot,
                world.playerZ + 0.15f,
                world.playerX - 1.10f,
                world.playerY + 1.85f + petHover,
                world.activeBranchIndex
            )
            drawPet(
                pet = world.pet,
                rootMatrix = mPetRoot,
                animPhase = world.petAnimPhase,
                actionFlash = if (world.muzzleFlashTimer > 0f) 1f else 0f,
                shader = shader,
                isShadowPass = isShadowPass
            )
        }
    }

    fun drawHeroCodex(world: GameWorld, shader: ShaderProgram, isShadowPass: Boolean) {
        Matrix.setIdentityM(mRoot, 0)
        drawCharacterBodyAndWeapon(
            world = world,
            char = world.codexCharacter,
            isRiding = false,
            shader = shader,
            isShadowPass = isShadowPass
        )
    }

    fun drawHoverbikeCodex(world: GameWorld, shader: ShaderProgram, isShadowPass: Boolean) {
        Matrix.setIdentityM(mRoot, 0)
        Matrix.translateM(mRoot, 0, 0f, 0.25f + sin(world.worldTime * 2.6f) * 0.08f, 0f)
        drawHoverbikeChassis(world.worldTime, world.muzzleFlashTimer, world.currentWeapon.color, shader, isShadowPass)
    }

    fun drawPetCodex(world: GameWorld, shader: ShaderProgram, isShadowPass: Boolean) {
        Matrix.setIdentityM(mPetRoot, 0)
        Matrix.translateM(mPetRoot, 0, 0f, 0.95f + sin(world.petAnimPhase) * 0.12f, 0f)
        Matrix.scaleM(mPetRoot, 0, 1.85f, 1.85f, 1.85f)
        drawPet(
            pet = world.codexPet,
            rootMatrix = mPetRoot,
            animPhase = world.petAnimPhase,
            actionFlash = if (world.codexActionTimer > 0f) 1f else 0f,
            shader = shader,
            isShadowPass = isShadowPass
        )
    }

    private fun drawCharacterBodyAndWeapon(
        world: GameWorld,
        char: CharacterId,
        isRiding: Boolean,
        shader: ShaderProgram,
        isShadowPass: Boolean
    ) {
        val t = world.animTime
        val anim = world.animState
        val isRun = !isRiding && (anim == PlayerAnimState.RUNNING || anim == PlayerAnimState.SHOOTING)
        val runCycle = t * 14f

        val pColor = floatArrayOf(
            char.primaryColor[0] * world.costume.tint[0],
            char.primaryColor[1] * world.costume.tint[1],
            char.primaryColor[2] * world.costume.tint[2]
        )
        val sColor = char.secondaryColor
        val eyeColor = char.eyeGlowColor
        val bob = if (isRun) abs(sin(runCycle)) * 0.08f else sin(t * 2.5f) * 0.03f

        val usePipGlb = char == CharacterId.PIP && pipGlbModel != null
        if (usePipGlb) {
            System.arraycopy(mRoot, 0, mGlbRoot, 0, 16)
            Matrix.translateM(mGlbRoot, 0, 0f, bob, 0f)
            pipGlbModel?.draw(shader, mGlbRoot, isShadowPass)

            val headY = 1.34f + bob
            drawPart(shader, sphereMesh, 0f, 0.76f + bob, 0.50f, 0.43f, 0.48f, 0.075f, 8f, 0f, 0f,
                sColor, 0.08f, 0.55f, sColor, 0f, isShadowPass)
            drawPart(shader, sphereMesh, 0f, headY - 0.08f, 0.75f, 0.32f, 0.22f, 0.16f, 0f, 0f, 0f,
                sColor, 0.05f, 0.55f, sColor, 0f, isShadowPass)
            drawPart(shader, sphereMesh, 0f, headY - 0.02f, 0.93f, 0.10f, 0.08f, 0.07f, 0f, 0f, 0f,
                floatArrayOf(0.08f, 0.08f, 0.12f), 0.2f, 0.2f, eyeColor, 0f, isShadowPass)

            for (side in floatArrayOf(-1f, 1f)) {
                drawPart(shader, sphereMesh, side * 0.255f, headY + 0.09f, 0.70f, 0.17f, 0.20f, 0.085f, 0f, 0f, 0f,
                    floatArrayOf(0.075f, 0.035f, 0.025f), 0.05f, 0.42f, eyeColor, 0.08f, isShadowPass)
                drawPart(shader, sphereMesh, side * 0.255f, headY + 0.06f, 0.765f, 0.105f, 0.125f, 0.055f, 0f, 0f, 0f,
                    floatArrayOf(1f, 0.94f, 0.82f), 0f, 0.18f, eyeColor, 0.12f, isShadowPass)
                drawPart(shader, sphereMesh, side * 0.235f, headY + 0.055f, 0.82f, 0.05f, 0.073f, 0.03f, 0f, 0f, 0f,
                    floatArrayOf(0.035f, 0.045f, 0.075f), 0.12f, 0.12f, eyeColor, 0.08f, isShadowPass)
                drawPart(shader, sphereMesh, side * 0.218f, headY + 0.095f, 0.85f, 0.022f, 0.029f, 0.014f, 0f, 0f, 0f,
                    floatArrayOf(1f, 1f, 1f), 0f, 0.05f, floatArrayOf(1f, 1f, 1f), 1.1f, isShadowPass)
                drawPart(shader, sphereMesh, side * 0.40f, headY + 0.45f, 0.17f, 0.11f, 0.22f, 0.055f, 0f, 0f, 0f,
                    sColor, 0.02f, 0.65f, eyeColor, 0.08f, isShadowPass)
            }
            drawPart(shader, torusMesh, 0f, 1.04f + bob, 0.03f, 0.36f, 0.36f, 0.36f, 0f, t * 28f, 0f,
                floatArrayOf(0.015f, 0.48f, 0.62f), 0.48f, 0.28f, floatArrayOf(0.015f, 0.48f, 0.62f), 0.42f, isShadowPass)
        } else {
            // Sculpted Capsule Torso + Belly Patch
            drawPart(shader, capsuleMesh, 0f, 0.78f + bob, 0f, 0.60f, 0.74f, 0.50f, 8f, 0f, 0f,
                pColor, if (char == CharacterId.BOLT) 0.75f else 0.12f, 0.42f, eyeColor, 0.06f, isShadowPass)
            drawPart(shader, sphereMesh, 0f, 0.76f + bob, 0.16f, 0.44f, 0.50f, 0.34f, 8f, 0f, 0f,
                sColor, 0.08f, 0.55f, sColor, 0f, isShadowPass)

            val headY = 1.34f + bob
            val headPitch = if (anim == PlayerAnimState.HIT) -20f else 0f
            drawPart(shader, sphereMesh, 0f, headY, 0.04f, 0.68f, 0.62f, 0.64f, headPitch, world.aimYaw * 25f, 0f,
                pColor, if (char == CharacterId.BOLT) 0.7f else 0.1f, 0.42f, eyeColor, 0.04f, isShadowPass)

            drawPart(shader, sphereMesh, 0f, headY - 0.08f, 0.30f, 0.32f, 0.22f, 0.26f, 0f, 0f, 0f,
                sColor, 0.05f, 0.55f, sColor, 0f, isShadowPass)
            drawPart(shader, sphereMesh, 0f, headY - 0.02f, 0.42f, 0.10f, 0.08f, 0.08f, 0f, 0f, 0f,
                floatArrayOf(0.08f, 0.08f, 0.12f), 0.2f, 0.2f, eyeColor, 0f, isShadowPass)

            for (side in floatArrayOf(-1f, 1f)) {
                drawPart(shader, sphereMesh, side * 0.14f, headY + 0.04f, 0.29f, 0.14f, 0.17f, 0.10f, 0f, 0f, 0f,
                    floatArrayOf(0.04f, 0.06f, 0.12f), 0.3f, 0.08f, eyeColor, 1.6f, isShadowPass)
                drawPart(shader, sphereMesh, side * 0.16f, headY + 0.08f, 0.33f, 0.05f, 0.05f, 0.04f, 0f, 0f, 0f,
                    floatArrayOf(1f, 1f, 1f), 0f, 0.05f, floatArrayOf(1f, 1f, 1f), 2.5f, isShadowPass)
            }

            val earWiggle = sin(t * 7f) * 6f
            when (char) {
                CharacterId.LUNA -> {
                    for (side in floatArrayOf(-1f, 1f)) {
                        drawPart(shader, capsuleMesh, side * 0.17f, headY + 0.46f, -0.02f, 0.14f, 0.56f, 0.12f,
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

        // Dynamic Multi-Segment Bushy Tail
        val tailWag = sin(t * 8f) * 22f
        val tailCount = if (char == CharacterId.SHADOW) 2 else 1
        for (ti in 0 until tailCount) {
            val sideOff = if (tailCount == 2) (if (ti == 0) -0.14f else 0.14f) else 0f
            drawPart(shader, capsuleMesh, sideOff, 0.62f + bob, -0.34f, 0.22f, 0.44f, 0.22f,
                55f, tailWag, 0f, pColor, 0.1f, 0.5f, eyeColor, 0.1f, isShadowPass)
            drawPart(shader, sphereMesh, sideOff * 1.4f, 0.72f + bob, -0.58f, 0.20f, 0.20f, 0.32f,
                28f, tailWag * 1.3f, 0f, sColor, 0.1f, 0.45f, eyeColor, 0.45f, isShadowPass)
        }

        // Sculpted Capsule Backpack / Jetpack
        val bpColor = world.backpack.color
        drawPart(shader, capsuleMesh, 0f, 0.84f + bob, -0.30f, 0.36f, 0.44f, 0.24f, 6f, 0f, 0f,
            floatArrayOf(0.18f, 0.22f, 0.32f), 0.78f, 0.22f, bpColor, 0.45f, isShadowPass)
        for (side in floatArrayOf(-1f, 1f)) {
            drawPart(shader, cylinderMesh, side * 0.12f, 0.76f + bob, -0.38f, 0.10f, 0.28f, 0.10f, 12f, 0f, 0f,
                bpColor, 0.6f, 0.2f, bpColor, if (world.jetpackTimer > 0f) 2.5f else 0.8f, isShadowPass)
        }

        // Articulated Capsule Legs & Rounded Cyber Shoes
        val legSwing = when {
            isRiding -> -42f
            isRun -> sin(runCycle) * 44f
            !world.isGrounded -> -28f
            else -> 0f
        }
        for (side in floatArrayOf(-1f, 1f)) {
            val swing = if (isRiding) legSwing else if (side < 0f) legSwing else -legSwing
            drawPart(shader, capsuleMesh, side * (if (isRiding) 0.24f else 0.16f), 0.30f, 0f, 0.17f, 0.46f, 0.17f,
                swing, 0f, 0f, pColor, 0.15f, 0.42f, eyeColor, 0f, isShadowPass)
            drawPart(shader, capsuleMesh, side * (if (isRiding) 0.26f else 0.16f), 0.09f + (if (!isRiding && swing > 0) 0.06f else 0f), 0.07f,
                0.18f, 0.28f, 0.14f, 90f + swing * 0.5f, 0f, 0f, eyeColor, 0.65f, 0.22f, eyeColor, 0.75f, isShadowPass)
        }

        // Sculpted Capsule Arms & Equipped 3D Weapon + Bright Muzzle Flash Glow!
        val armSwing = if (isRun) -legSwing * 0.7f else if (isRiding) -36f else 0f
        drawPart(shader, capsuleMesh, -0.38f, 0.76f + bob, 0.06f, 0.15f, 0.42f, 0.15f,
            armSwing, 0f, 16f, pColor, 0.15f, 0.42f, eyeColor, 0f, isShadowPass)

        val aimPitchDeg = Math.toDegrees(world.aimPitch.toDouble()).toFloat()
        val aimYawDeg = Math.toDegrees(world.aimYaw.toDouble()).toFloat()
        val recoilZ = -world.recoilTimer * 0.8f
        drawPart(shader, capsuleMesh, 0.38f, 0.82f + bob, 0.14f + recoilZ * 0.4f, 0.15f, 0.42f, 0.15f,
            -75f - aimPitchDeg, aimYawDeg, -10f, pColor, 0.15f, 0.42f, eyeColor, 0.1f, isShadowPass)

        val weaponZ = 0.46f + recoilZ
        drawWeapon(world.currentWeapon, 0.40f, 0.88f + bob, weaponZ, aimPitchDeg, aimYawDeg, world.muzzleFlashTimer, world.worldTime, shader, isShadowPass)
        if (world.currentWeapon.isDual) {
            drawWeapon(world.currentWeapon, -0.40f, 0.88f + bob, weaponZ, aimPitchDeg, aimYawDeg, world.muzzleFlashTimer, world.worldTime, shader, isShadowPass)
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

    private fun drawHoverbikeChassis(
        t: Float,
        muzzleFlashTimer: Float,
        weaponColor: FloatArray,
        shader: ShaderProgram,
        isShadowPass: Boolean
    ) {
        // Sculpted Aerodynamic 3D Hoverbike Fairing Body
        drawPart(shader, hoverbikeBodyMesh, 0f, 0.04f, 0.06f, 1.08f, 1.06f, 1.12f, 0f, 0f, 0f,
            cyberArmor, 0.86f, 0.20f, cyanGlow, 0.38f, isShadowPass)
        // Glowing Windshield Visor
        drawPart(shader, sphereMesh, 0f, 0.66f, 0.48f, 0.42f, 0.22f, 0.48f, -22f, 0f, 0f,
            cyanGlow, 0.35f, 0.10f, cyanGlow, 1.45f, isShadowPass)
        // Swept Cyber Side Stabilizer Wings
        for (s in floatArrayOf(-1f, 1f)) {
            drawPart(shader, wingMesh, s * 0.36f, 0.42f, -0.15f, s * 0.72f, 0.35f, 0.55f,
                8f, s * -15f, s * 10f, darkMetal, 0.88f, 0.22f, cyanGlow, 0.55f, isShadowPass)
            // Twin Front-Mounted Bike Plasma Cannons
            drawPart(shader, cylinderMesh, s * 0.34f, 0.44f, 0.88f, 0.09f, 0.54f, 0.09f,
                90f, 0f, 0f, darkMetal, 0.90f, 0.18f, weaponColor, 1.2f, isShadowPass)
            if (muzzleFlashTimer > 0f && !isShadowPass) {
                val fScale = (muzzleFlashTimer / 0.12f).coerceIn(0.35f, 1.35f) * 0.32f
                drawPart(shader, muzzleStarMesh, s * 0.34f, 0.44f, 1.16f, fScale, fScale, fScale * 1.4f,
                    0f, 0f, t * 720f, warmWhite, 0.1f, 0.05f, weaponColor, 4.0f, false)
            }
        }
        // Twin Repulsor Anti-Gravity Rings (Front & Rear)
        for (zOff in floatArrayOf(-0.78f, 0.76f)) {
            drawPart(shader, torusMesh, 0f, 0.14f, zOff, 0.94f, 0.22f, 0.94f,
                0f, t * 180f, 0f, darkMetal, 0.75f, 0.18f, cyanGlow, 1.9f, isShadowPass)
        }
        // Dual Rear HDR Plasma Jet Thruster Cones
        val flamePulse = 1.0f + sin(t * 28f) * 0.20f
        for (s in floatArrayOf(-1f, 1f)) {
            drawPart(shader, cylinderMesh, s * 0.16f, 0.36f, -1.06f, 0.18f, 0.32f, 0.18f,
                90f, 0f, 0f, darkMetal, 0.90f, 0.20f, cyanGlow, 0.6f, isShadowPass)
            if (!isShadowPass) {
                drawPart(shader, coneMesh, s * 0.16f, 0.36f, -1.38f * flamePulse, 0.16f, 0.56f * flamePulse, 0.16f,
                    -90f, 0f, 0f, cyanGlow, 0.1f, 0.05f, cyanGlow, 3.2f, false)
            }
        }
    }

    fun drawPet(
        pet: PetId,
        rootMatrix: FloatArray,
        animPhase: Float,
        actionFlash: Float,
        shader: ShaderProgram,
        isShadowPass: Boolean
    ) {
        if (pet == PetId.NONE) return
        val prevRoot = FloatArray(16)
        System.arraycopy(mRoot, 0, prevRoot, 0, 16)
        System.arraycopy(rootMatrix, 0, mRoot, 0, 16)

        val pCol = pet.primaryColor
        val glow = pet.glowColor
        val glowBoost = 1.3f + actionFlash * 2.2f

        when (pet) {
            PetId.CYBER_OWL -> {
                val flap = sin(animPhase * 2.4f) * 20f
                drawPart(shader, capsuleMesh, 0f, 0f, 0f, 0.36f, 0.46f, 0.32f, 8f, 0f, 0f,
                    pCol, 0.72f, 0.26f, glow, 0.25f, isShadowPass)
                drawPart(shader, sphereMesh, 0f, 0.28f, 0.04f, 0.34f, 0.30f, 0.32f, 0f, 0f, 0f,
                    pCol, 0.68f, 0.24f, zeroEmissive, 0f, isShadowPass)
                for (s in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, sphereMesh, s * 0.08f, 0.30f, 0.17f, 0.09f, 0.09f, 0.05f, 0f, 0f, 0f,
                        warmWhite, 0.1f, 0.08f, glow, glowBoost * 1.5f, isShadowPass)
                    drawPart(shader, coneMesh, s * 0.11f, 0.45f, 0.02f, 0.08f, 0.16f, 0.08f, 0f, 0f, s * -18f,
                        pCol, 0.6f, 0.25f, glow, 0.5f, isShadowPass)
                    drawPart(shader, wingMesh, s * 0.16f, 0.06f, -0.04f, s * 0.55f, 0.36f, 0.38f, 0f, s * -12f, s * flap,
                        pCol, 0.78f, 0.22f, glow, 0.85f, isShadowPass)
                }
            }
            PetId.SOLAR_DRAGON -> {
                val flap = sin(animPhase * 2.8f) * 26f
                drawPart(shader, capsuleMesh, 0f, 0f, 0f, 0.34f, 0.54f, 0.30f, 68f, 0f, 0f,
                    pCol, 0.45f, 0.28f, glow, 0.35f, isShadowPass)
                drawPart(shader, sphereMesh, 0f, 0.18f, 0.26f, 0.30f, 0.26f, 0.36f, 10f, 0f, 0f,
                    pCol, 0.45f, 0.26f, zeroEmissive, 0f, isShadowPass)
                drawPart(shader, capsuleMesh, 0f, -0.05f, -0.36f, 0.12f, 0.36f, 0.12f, 75f, sin(animPhase * 3f) * 18f, 0f,
                    glow, 0.5f, 0.2f, glow, 1.1f, isShadowPass)
                for (s in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, coneMesh, s * 0.09f, 0.36f, 0.20f, 0.07f, 0.18f, 0.07f, -20f, 0f, s * -15f,
                        glow, 0.7f, 0.18f, glow, glowBoost, isShadowPass)
                    drawPart(shader, wingMesh, s * 0.14f, 0.10f, -0.02f, s * 0.68f, 0.42f, 0.45f, 6f, 0f, s * flap,
                        pCol, 0.55f, 0.25f, glow, 1.0f, isShadowPass)
                }
            }
            PetId.STAR_SPRITE -> {
                drawPart(shader, crystalClusterMesh, 0f, 0.02f, 0f, 0.45f, 0.48f, 0.45f, 0f, animPhase * 55f, 0f,
                    pCol, 0.4f, 0.12f, glow, glowBoost * 1.15f, isShadowPass)
                drawPart(shader, torusMesh, 0f, 0.02f, 0f, 0.72f, 0.22f, 0.72f, 28f, animPhase * 110f, 15f,
                    glow, 0.6f, 0.15f, glow, glowBoost * 1.3f, isShadowPass)
                drawPart(shader, torusMesh, 0f, 0.02f, 0f, 0.58f, 0.20f, 0.58f, -34f, -animPhase * 130f, 0f,
                    warmWhite, 0.5f, 0.15f, glow, glowBoost, isShadowPass)
            }
            PetId.MECHA_POD -> {
                drawPart(shader, capsuleMesh, 0f, 0f, 0f, 0.42f, 0.48f, 0.42f, 90f, 0f, 0f,
                    pCol, 0.88f, 0.20f, glow, 0.3f, isShadowPass)
                drawPart(shader, sphereMesh, 0f, 0.02f, 0.24f, 0.18f, 0.18f, 0.12f, 0f, 0f, 0f,
                    glow, 0.2f, 0.1f, glow, glowBoost * 1.6f, isShadowPass)
                for (s in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, cylinderMesh, s * 0.26f, 0.02f, 0.02f, 0.11f, 0.42f, 0.11f, 90f, 0f, 0f,
                        darkMetal, 0.90f, 0.18f, glow, 0.9f, isShadowPass)
                    drawPart(shader, wingMesh, s * 0.20f, 0.12f, -0.06f, s * 0.42f, 0.24f, 0.30f, 0f, 0f, s * 24f,
                        pCol, 0.85f, 0.22f, glow, 0.6f, isShadowPass)
                }
            }
            PetId.NONE -> {}
        }

        if (actionFlash > 0.1f && !isShadowPass) {
            drawPart(shader, muzzleStarMesh, 0f, 0f, 0.38f, 0.32f, 0.32f, 0.48f, 0f, 0f, animPhase * 200f,
                warmWhite, 0.1f, 0.05f, glow, 3.8f, false)
        }

        System.arraycopy(prevRoot, 0, mRoot, 0, 16)
    }

    private fun drawWeapon(
        weapon: WeaponType,
        x: Float, y: Float, z: Float,
        pitch: Float, yaw: Float,
        muzzleFlashTimer: Float,
        worldTime: Float,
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
            -pitch, yaw, 0f, floatArrayOf(0.18f, 0.22f, 0.30f), 0.85f, 0.22f, c, 0.45f, isShadowPass)
        drawPart(shader, cylinderMesh, x, y + 0.03f, z + len * 0.42f, thick * 0.65f, len * 0.5f, thick * 0.65f,
            90f - pitch, yaw, 0f, c, 0.75f, 0.15f, c, 1.8f, isShadowPass)

        // Bright 3D Volumetric Muzzle Flash Glow + Plasma Core!
        if (muzzleFlashTimer > 0f && !isShadowPass) {
            val flashNorm = (muzzleFlashTimer / 0.14f).coerceIn(0.35f, 1.35f)
            val mScale = (0.36f + thick * 1.1f) * flashNorm
            val muzzleZ = z + len * 0.74f
            drawPart(shader, muzzleStarMesh, x, y + 0.03f, muzzleZ, mScale, mScale, mScale * 1.35f,
                -pitch, yaw, worldTime * 960f, warmWhite, 0.05f, 0.05f, c, 4.2f, false)
            drawPart(shader, sphereMesh, x, y + 0.03f, muzzleZ + 0.05f, mScale * 0.45f, mScale * 0.45f, mScale * 0.45f,
                0f, 0f, 0f, warmWhite, 0.05f, 0.05f, c, 4.6f, false)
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
            shader.setInt("uHasAlbedoMap", 0)
            shader.setInt("uHasNormalMap", 0)
        }
        mesh.draw()
    }
}
