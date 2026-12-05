package com.example.engine

import android.opengl.Matrix
import com.example.game.model.BossAttackKind
import com.example.game.model.BossType
import com.example.game.model.EnemyTier
import com.example.game.model.EnemyType
import com.example.game.world.BossEntity
import com.example.game.world.EnemyEntity
import com.example.game.world.ObstacleEntity
import com.example.game.world.ObstacleKind
import com.example.game.world.TrackSpline
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class BossAndEnemyRenderer(
    private val boxMesh: Mesh,
    private val sphereMesh: Mesh,
    private val capsuleMesh: Mesh,
    private val cylinderMesh: Mesh,
    private val coneMesh: Mesh,
    private val torusMesh: Mesh,
    private val wingMesh: Mesh,
    private val gearMesh: Mesh
) {
    // Sculpted organic lathe silhouettes for Divine Goddess & Elites
    private val goddessTorsoMesh: Mesh = MeshBuilder.createLathe(
        listOf(
            0.22f to -0.50f, // waist
            0.20f to -0.30f, // slim midriff
            0.34f to 0.05f,  // ribcage / bust contour
            0.38f to 0.25f,  // shoulders
            0.16f to 0.45f,  // neck base
            0.14f to 0.56f   // neck top
        ), slices = 24, zSquash = 0.78f
    )
    private val goddessDressMesh: Mesh = MeshBuilder.createLathe(
        listOf(
            0.88f to -0.85f, // wide hem
            0.64f to -0.45f, // flowing fold
            0.42f to -0.10f, // hips
            0.24f to 0.35f   // waist sash
        ), slices = 26, zSquash = 0.88f
    )
    private val goddessHeadMesh: Mesh = MeshBuilder.createLathe(
        listOf(
            0.04f to -0.36f, // chin tip
            0.22f to -0.22f, // jawline
            0.29f to -0.02f, // cheekbones
            0.28f to 0.16f,  // brow
            0.21f to 0.30f,  // crown
            0.02f to 0.36f   // top
        ), slices = 24, zSquash = 0.92f
    )

    private val mRoot = FloatArray(16)
    private val mPart = FloatArray(16)
    private val mTmp = FloatArray(16)

    private val darkSteel = floatArrayOf(0.14f, 0.16f, 0.22f)
    private val silverSteel = floatArrayOf(0.72f, 0.76f, 0.84f)
    private val warmGold = floatArrayOf(0.96f, 0.76f, 0.24f)
    private val ivoryCloth = floatArrayOf(0.96f, 0.94f, 0.88f)
    private val goddessSkin = floatArrayOf(0.94f, 0.76f, 0.64f)
    private val hairCrimsonGold = floatArrayOf(0.88f, 0.72f, 0.42f)
    private val zeroEmissive = floatArrayOf(0f, 0f, 0f)

    fun drawEnemy(e: EnemyEntity, spline: TrackSpline, shader: ShaderProgram, isShadow: Boolean) {
        spline.buildFrameMatrix(mRoot, e.z, e.x, e.y, e.branchIndex)
        Matrix.rotateM(mRoot, 0, 180f, 0f, 1f, 0f)
        if (e.isDying) {
            val sink = (e.deathTimer * 2.2f).coerceIn(0f, 1.4f)
            Matrix.translateM(mRoot, 0, 0f, -sink, 0f)
            Matrix.rotateM(mRoot, 0, e.deathTimer * 220f, 1f, 0f, 0.4f)
        } else {
            val turnDeg = e.turnYaw + sin(e.animPhase * 0.6f) * 6f
            Matrix.rotateM(mRoot, 0, turnDeg, 0f, 1f, 0f)
        }
        val sc = e.type.scale
        Matrix.scaleM(mRoot, 0, sc, sc, sc)

        val c = when {
            e.hitFlash > 0.1f -> floatArrayOf(1f, 0.92f, 0.85f)
            e.freezeTimer > 0f -> floatArrayOf(0.45f, 0.92f, 1f)
            else -> e.type.color
        }
        val accent = if (e.isCharging) floatArrayOf(1f, 0.24f, 0.18f) else e.type.accentColor
        val glowStr = if (e.isCharging) 2.2f else 0.9f
        drawEnemyBody(e.type, e.animPhase, c, accent, glowStr, shader, isShadow)
    }

    fun drawEnemyAtOrigin(
        type: EnemyType,
        animPhase: Float,
        actionTimer: Float,
        shader: ShaderProgram,
        isShadow: Boolean
    ) {
        Matrix.setIdentityM(mRoot, 0)
        val sc = type.scale
        Matrix.scaleM(mRoot, 0, sc, sc, sc)
        if (actionTimer > 0f) {
            Matrix.rotateM(mRoot, 0, sin(actionTimer * 10f) * 8f, 0f, 1f, 0f)
        }
        val isCharging = actionTimer > 0f
        val accent = if (isCharging) floatArrayOf(1f, 0.32f, 0.18f) else type.accentColor
        val glowStr = if (isCharging) 2.8f else 1.15f
        drawEnemyBody(type, animPhase, type.color, accent, glowStr, shader, isShadow)
        if (isCharging && !isShadow) {
            // Live energy attack flare in Codex preview
            val yMuzzle = if (type.isFlying) 0.72f else 1.25f
            drawPart(shader, sphereMesh, 0f, yMuzzle, 0.92f, 0.34f, 0.34f, 0.55f,
                0f, 0f, 0f, floatArrayOf(1f, 1f, 1f), 0.1f, 0.05f, type.accentColor, 3.6f, false)
        }
    }

    private fun drawEnemyBody(
        enemyType: EnemyType,
        p: Float,
        c: FloatArray,
        accent: FloatArray,
        glowStr: Float,
        shader: ShaderProgram,
        isShadow: Boolean
    ) {
        when (enemyType) {
            EnemyType.COMBAT_DRONE, EnemyType.FLYING_HEAVY_MECHA -> {
                val hover = sin(p) * 0.18f
                val isHeavy = enemyType == EnemyType.FLYING_HEAVY_MECHA
                drawPart(shader, sphereMesh, 0f, 0.55f + hover, 0f, 0.95f, 0.58f, 1.05f, 0f, 0f, 0f,
                    c, 0.82f, 0.22f, accent, 0.2f, isShadow)
                drawPart(shader, sphereMesh, 0f, 0.56f + hover, 0.45f, 0.34f, 0.30f, 0.22f, 0f, 0f, 0f,
                    accent, 0.2f, 0.1f, accent, glowStr * 1.4f, isShadow)
                drawPart(shader, torusMesh, 0f, 0.55f + hover, 0f, 1.38f, 0.48f, 1.38f, 10f, p * 85f, 0f,
                    darkSteel, 0.7f, 0.2f, accent, 1.2f, isShadow)
                if (isHeavy) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        drawPart(shader, wingMesh, side * 0.45f, 0.65f + hover, -0.1f, side * 1.1f, 0.9f, 1.0f,
                            0f, 0f, side * sin(p * 1.3f) * 14f, c, 0.75f, 0.28f, accent, 0.5f, isShadow)
                        drawPart(shader, capsuleMesh, side * 0.65f, 0.38f + hover, 0.15f, 0.22f, 0.72f, 0.22f,
                            90f, 0f, 0f, darkSteel, 0.85f, 0.2f, accent, 0.4f, isShadow)
                    }
                }
            }
            EnemyType.ROBOTIC_WOLF, EnemyType.CYBERNETIC_BEAST -> {
                val stride = sin(p * 2.2f) * 28f
                val beastLen = if (enemyType == EnemyType.CYBERNETIC_BEAST) 1.55f else 1.25f
                // Smooth capsule torso
                drawPart(shader, capsuleMesh, 0f, 0.72f, 0f, 0.66f, beastLen, 0.62f, 90f, 0f, 0f,
                    c, 0.72f, 0.26f, accent, 0.12f, isShadow)
                // Head + Snout + Glowing Eyes + Ears
                drawPart(shader, sphereMesh, 0f, 0.94f, 0.66f, 0.48f, 0.42f, 0.58f, 12f, 0f, 0f,
                    c, 0.7f, 0.25f, zeroEmissive, 0f, isShadow)
                for (s in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, sphereMesh, s * 0.13f, 0.98f, 0.90f, 0.10f, 0.08f, 0.06f, 0f, 0f, 0f,
                        accent, 0.1f, 0.1f, accent, glowStr * 1.6f, isShadow)
                    drawPart(shader, coneMesh, s * 0.16f, 1.22f, 0.55f, 0.12f, 0.26f, 0.12f, -15f, 0f, s * -16f,
                        accent, 0.6f, 0.2f, accent, 0.8f, isShadow)
                    // 4 articulated capsule legs
                    drawPart(shader, capsuleMesh, s * 0.26f, 0.34f, 0.40f, 0.16f, 0.68f, 0.16f, stride, 0f, 0f,
                        darkSteel, 0.8f, 0.3f, zeroEmissive, 0f, isShadow)
                    drawPart(shader, capsuleMesh, s * 0.26f, 0.34f, -0.42f, 0.16f, 0.68f, 0.16f, -stride, 0f, 0f,
                        darkSteel, 0.8f, 0.3f, zeroEmissive, 0f, isShadow)
                }
                // Tail
                drawPart(shader, capsuleMesh, 0f, 0.88f, -0.78f, 0.12f, 0.55f, 0.12f, -55f, sin(p * 3f) * 20f, 0f,
                    accent, 0.4f, 0.2f, accent, 0.9f, isShadow)
            }
            EnemyType.MECH_SPIDER -> {
                // Domed carapace + sensor optic
                drawPart(shader, sphereMesh, 0f, 0.56f, 0f, 1.02f, 0.52f, 1.08f, 0f, 0f, 0f,
                    c, 0.82f, 0.24f, zeroEmissive, 0f, isShadow)
                drawPart(shader, sphereMesh, 0f, 0.58f, 0.48f, 0.26f, 0.22f, 0.20f, 0f, 0f, 0f,
                    accent, 0.2f, 0.1f, accent, glowStr * 1.5f, isShadow)
                for (i in 0..2) {
                    val zOff = (i - 1) * 0.32f
                    val legBob = sin(p * 2.5f + i * 1.4f) * 16f
                    for (side in floatArrayOf(-1f, 1f)) {
                        drawPart(shader, capsuleMesh, side * 0.68f, 0.40f, zOff, 0.13f, 0.72f, 0.13f,
                            legBob, 0f, side * -48f, darkSteel, 0.8f, 0.25f, accent, 0.3f, isShadow)
                    }
                }
            }
            EnemyType.CRYSTAL_CREATURE -> {
                val floatY = 0.85f + sin(p) * 0.2f
                drawPart(shader, coneMesh, 0f, floatY + 0.35f, 0f, 0.65f, 1.0f, 0.65f, 0f, p * 40f, 0f,
                    c, 0.45f, 0.12f, accent, 1.1f, isShadow)
                drawPart(shader, coneMesh, 0f, floatY - 0.35f, 0f, 0.65f, 1.0f, 0.65f, 180f, p * 40f, 0f,
                    c, 0.45f, 0.12f, accent, 1.1f, isShadow)
                drawPart(shader, torusMesh, 0f, floatY, 0f, 1.3f, 0.6f, 1.3f, 25f, -p * 75f, 15f,
                    accent, 0.6f, 0.15f, accent, glowStr, isShadow)
            }
            EnemyType.ENERGY_BEAST -> {
                val pulse = 1f + sin(p * 1.8f) * 0.10f
                drawPart(shader, capsuleMesh, 0f, 0.82f, 0f, 0.76f * pulse, 1.15f / pulse, 0.72f * pulse, 8f, 0f, 0f,
                    c, 0.25f, 0.18f, accent, 0.65f, isShadow)
                drawPart(shader, sphereMesh, 0f, 1.42f, 0.15f, 0.56f, 0.48f, 0.56f, 0f, 0f, 0f,
                    c, 0.2f, 0.2f, accent, 0.5f, isShadow)
                for (side in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, coneMesh, side * 0.22f, 1.72f, 0.05f, 0.14f, 0.42f, 0.14f, -18f, 0f, side * -18f,
                        accent, 0.3f, 0.12f, accent, 1.5f, isShadow)
                }
            }
            EnemyType.MECH_CENTAUR -> {
                val stride = sin(p * 2f) * 24f
                // Quad lower chassis
                drawPart(shader, capsuleMesh, 0f, 0.75f, -0.1f, 0.68f, 1.35f, 0.62f, 90f, 0f, 0f,
                    darkSteel, 0.85f, 0.25f, accent, 0.2f, isShadow)
                for (s in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, capsuleMesh, s * 0.28f, 0.36f, 0.38f, 0.17f, 0.70f, 0.17f, stride, 0f, 0f, c, 0.8f, 0.28f, zeroEmissive, 0f, isShadow)
                    drawPart(shader, capsuleMesh, s * 0.28f, 0.36f, -0.44f, 0.17f, 0.70f, 0.17f, -stride, 0f, 0f, c, 0.8f, 0.28f, zeroEmissive, 0f, isShadow)
                }
                // Upper knight torso + visor + lance
                drawPart(shader, capsuleMesh, 0f, 1.35f, 0.28f, 0.62f, 0.82f, 0.50f, 6f, 0f, 0f,
                    c, 0.82f, 0.22f, accent, 0.25f, isShadow)
                drawPart(shader, sphereMesh, 0f, 1.88f, 0.32f, 0.42f, 0.42f, 0.42f, 0f, 0f, 0f,
                    c, 0.85f, 0.2f, zeroEmissive, 0f, isShadow)
                drawPart(shader, cylinderMesh, 0.46f, 1.35f, 0.65f, 0.10f, 1.45f, 0.10f, 82f, 0f, 0f,
                    accent, 0.6f, 0.15f, accent, glowStr * 1.4f, isShadow)
            }
            EnemyType.COMBAT_WALKER -> {
                val walk = sin(p * 1.8f) * 22f
                drawPart(shader, sphereMesh, 0f, 1.25f, 0f, 1.05f, 0.82f, 1.15f, 0f, 0f, 0f,
                    c, 0.85f, 0.24f, zeroEmissive, 0f, isShadow)
                drawPart(shader, sphereMesh, 0f, 1.28f, 0.55f, 0.36f, 0.26f, 0.20f, 0f, 0f, 0f,
                    accent, 0.2f, 0.1f, accent, glowStr * 1.4f, isShadow)
                for (s in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, capsuleMesh, s * 0.48f, 0.58f, 0f, 0.22f, 1.15f, 0.22f, if (s < 0) walk else -walk, 0f, 0f,
                        darkSteel, 0.82f, 0.28f, accent, 0.2f, isShadow)
                    drawPart(shader, cylinderMesh, s * 0.64f, 1.15f, 0.35f, 0.14f, 0.78f, 0.14f, 90f, 0f, 0f,
                        darkSteel, 0.85f, 0.22f, accent, 0.5f, isShadow)
                }
            }
            EnemyType.DIVINE_WARRIOR, EnemyType.CELESTIAL_SENTINEL, EnemyType.WINGED_GUARDIAN -> {
                val isFlying = enemyType.isFlying
                val floatY = if (isFlying) sin(p) * 0.22f + 0.25f else 0f
                val step = sin(p * 1.8f) * 20f
                // Sculpted golden/ivory armored silhouette
                drawPart(shader, goddessTorsoMesh, 0f, 1.08f + floatY, 0f, 0.92f, 0.95f, 0.88f, 0f, 0f, 0f,
                    c, 0.78f, 0.20f, zeroEmissive, 0f, isShadow)
                drawPart(shader, sphereMesh, 0f, 1.66f + floatY, 0.04f, 0.46f, 0.48f, 0.46f, 0f, 0f, 0f,
                    ivoryCloth, 0.5f, 0.24f, zeroEmissive, 0f, isShadow)
                // Glowing visor/eyes + halo
                drawPart(shader, sphereMesh, 0f, 1.68f + floatY, 0.24f, 0.28f, 0.12f, 0.12f, 0f, 0f, 0f,
                    accent, 0.2f, 0.1f, accent, glowStr * 1.5f, isShadow)
                drawPart(shader, torusMesh, 0f, 1.98f + floatY, -0.08f, 0.75f, 0.75f, 0.75f, 70f, p * 60f, 0f,
                    warmGold, 0.85f, 0.15f, accent, 1.4f, isShadow)
                // Wings on Sentinels / Winged Guardians
                if (enemyType != EnemyType.DIVINE_WARRIOR) {
                    val flap = sin(p * 2.2f) * 18f
                    for (s in floatArrayOf(-1f, 1f)) {
                        drawPart(shader, wingMesh, s * 0.30f, 1.25f + floatY, -0.22f, s * 1.45f, 1.15f, 1.15f,
                            0f, s * -16f, s * (16f + flap), ivoryCloth, 0.4f, 0.22f, accent, 0.75f, isShadow)
                    }
                }
                for (s in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, capsuleMesh, s * 0.22f, 0.42f + floatY, 0f, 0.18f, 0.78f, 0.18f,
                        if (isFlying) 12f else (if (s < 0) step else -step), 0f, 0f,
                        silverSteel, 0.82f, 0.22f, zeroEmissive, 0f, isShadow)
                }
                // Radiant blade
                drawPart(shader, capsuleMesh, 0.52f, 1.05f + floatY, 0.48f, 0.10f, 1.15f, 0.16f, 65f, 0f, 0f,
                    accent, 0.5f, 0.15f, accent, glowStr * 1.5f, isShadow)
            }
            else -> {
                // Sculpted humanoid mecha: ARMORED_SOLDIER, HEAVY_MECHA_SOLDIER, ARMORED_GUARDIAN, MECHA_KNIGHT, GIANT_MECH_GUARDIAN
                val isHeavy = enemyType.tier != EnemyTier.LIGHT
                val step = sin(p * 1.9f) * 26f
                // Sculpted capsule torso + chest core
                drawPart(shader, capsuleMesh, 0f, 1.08f, 0f, if (isHeavy) 0.88f else 0.68f, 0.92f, 0.58f, 4f, 0f, 0f,
                    c, 0.82f, 0.24f, zeroEmissive, 0f, isShadow)
                drawPart(shader, sphereMesh, 0f, 1.12f, 0.26f, 0.28f, 0.28f, 0.18f, 0f, 0f, 0f,
                    accent, 0.2f, 0.1f, accent, glowStr * 1.3f, isShadow)
                // Head + visor
                drawPart(shader, sphereMesh, 0f, 1.66f, 0.05f, 0.48f, 0.44f, 0.48f, 0f, 0f, 0f,
                    c, 0.85f, 0.20f, zeroEmissive, 0f, isShadow)
                drawPart(shader, capsuleMesh, 0f, 1.68f, 0.24f, 0.30f, 0.12f, 0.12f, 0f, 0f, 90f,
                    accent, 0.2f, 0.1f, accent, glowStr * 1.5f, isShadow)
                // Shoulder pauldrons + legs + weapon arm
                for (s in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, sphereMesh, s * 0.50f, 1.34f, 0f, if (isHeavy) 0.46f else 0.32f, 0.36f, 0.40f, 0f, 0f, 0f,
                        c, 0.85f, 0.22f, accent, 0.2f, isShadow)
                    drawPart(shader, capsuleMesh, s * 0.22f, 0.42f, 0f, 0.20f, 0.78f, 0.20f,
                        if (s < 0) step else -step, 0f, 0f, darkSteel, 0.82f, 0.26f, zeroEmissive, 0f, isShadow)
                    drawPart(shader, capsuleMesh, s * 0.52f, 0.96f, 0.12f, 0.17f, 0.62f, 0.17f,
                        if (s > 0) -62f else (if (s < 0) -step * 0.5f else 0f), 0f, 0f, c, 0.8f, 0.24f, zeroEmissive, 0f, isShadow)
                }
                if (enemyType == EnemyType.MECHA_KNIGHT) {
                    drawPart(shader, wingMesh, 0f, 1.18f, -0.34f, 0.95f, 1.1f, 0.8f, 10f, 90f, 0f,
                        accent, 0.5f, 0.2f, accent, 0.8f, isShadow)
                }
            }
        }
    }

    private val codexBossDummy = BossEntity()

    fun drawBossAtOrigin(
        type: BossType,
        animTime: Float,
        actionTimer: Float,
        shader: ShaderProgram,
        isShadow: Boolean
    ) {
        codexBossDummy.active = true
        codexBossDummy.type = type
        codexBossDummy.animTime = animTime
        codexBossDummy.armorStage = 0
        codexBossDummy.weakPointExposed = true
        codexBossDummy.hitFlash = 0f
        codexBossDummy.attackKind = if (actionTimer > 0f) {
            if (type == BossType.DIVINE_GODDESS) BossAttackKind.GODDESS_WINGS_EXPLOSION else BossAttackKind.MECHA_SHOULDER_CANNON
        } else BossAttackKind.NONE
        codexBossDummy.attackTimer = actionTimer
        codexBossDummy.shockwaveRadius = if (actionTimer > 0f) (1.6f - actionTimer) * 3.5f else 0f

        Matrix.setIdentityM(mRoot, 0)
        // Scale down towering bosses uniformly so they fit majestically on the Codex dais!
        val codexScale = if (type == BossType.DIVINE_GODDESS || type == BossType.TITAN_MECHA) 0.42f else 0.52f
        Matrix.scaleM(mRoot, 0, codexScale, codexScale, codexScale)
        drawBossInternal(codexBossDummy, shader, isShadow)
    }

    fun drawBoss(boss: BossEntity, spline: TrackSpline, shader: ShaderProgram, isShadow: Boolean) {
        if (!boss.active) return
        spline.buildFrameMatrix(mRoot, boss.z, boss.x, boss.y, 1)
        Matrix.rotateM(mRoot, 0, 180f, 0f, 1f, 0f)
        drawBossInternal(boss, shader, isShadow)
    }

    private fun drawBossInternal(boss: BossEntity, shader: ShaderProgram, isShadow: Boolean) {
        val t = boss.animTime
        val primary = if (boss.hitFlash > 0.1f) floatArrayOf(1f, 0.92f, 0.86f) else boss.type.primaryColor
        val glow = boss.type.glowColor
        val pulse = 1.25f + sin(t * 5.5f) * 0.35f

        when (boss.type) {
            BossType.TITAN_MECHA -> drawTitanMecha(boss, shader, primary, glow, pulse, t, isShadow)
            BossType.DIVINE_GODDESS -> drawDivineGoddess(boss, shader, primary, glow, pulse, t, isShadow)
            BossType.GIANT_SLIME -> {
                val sq = 1f + sin(t * 4f) * 0.12f
                drawPart(shader, sphereMesh, 0f, 2.2f, 0f, 4.6f * sq, 4.2f / sq, 4.4f * sq, 0f, 0f, 0f,
                    primary, 0.15f, 0.10f, glow, 0.55f, isShadow)
                drawPart(shader, sphereMesh, 0f, 2.3f, 1.7f, 1.3f, 1.3f, 0.9f, 0f, 0f, 0f,
                    glow, 0.2f, 0.1f, glow, pulse * 1.4f, isShadow)
            }
            BossType.MECHA_DRAGON -> {
                drawPart(shader, capsuleMesh, 0f, 2.5f, 0f, 2.5f, 4.4f, 2.1f, 90f + sin(t * 3f) * 6f, 0f, 0f,
                    primary, 0.85f, 0.22f, glow, 0.4f, isShadow)
                val flap = sin(t * 5f) * 24f
                for (side in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, wingMesh, side * 1.0f, 2.9f, -0.3f, side * 4.4f, 2.2f, 2.2f, 0f, 0f, side * flap,
                        primary, 0.8f, 0.25f, glow, 0.9f, isShadow)
                }
                drawPart(shader, sphereMesh, 0f, 2.6f, 2.3f, 1.3f, 1.2f, 1.3f, 0f, 0f, 0f,
                    glow, 0.3f, 0.1f, glow, pulse * 1.4f, isShadow)
            }
            BossType.COSMIC_GUARDIAN -> {
                drawPart(shader, goddessTorsoMesh, 0f, 2.9f, 0f, 2.4f, 3.0f, 2.2f, 0f, t * 22f, 0f,
                    primary, 0.85f, 0.16f, glow, 0.7f, isShadow)
                drawPart(shader, torusMesh, 0f, 2.9f, 0f, 5.4f, 1.4f, 5.4f, 28f, t * 90f, 15f,
                    glow, 0.6f, 0.15f, glow, pulse * 1.4f, isShadow)
                drawPart(shader, torusMesh, 0f, 2.9f, 0f, 4.5f, 1.2f, 4.5f, -32f, -t * 110f, 0f,
                    glow, 0.6f, 0.15f, glow, pulse * 1.2f, isShadow)
            }
            else -> {
                drawPart(shader, capsuleMesh, 0f, 2.5f, 0f, 3.1f, 3.8f, 2.4f, 0f, sin(t * 2f) * 8f, 0f,
                    primary, 0.88f, 0.26f, glow, 0.4f, isShadow)
                drawPart(shader, sphereMesh, 0f, 4.5f, 0.2f, 1.7f, 1.5f, 1.6f, 0f, 0f, 0f,
                    primary, 0.8f, 0.22f, glow, 0.5f, isShadow)
                drawPart(shader, sphereMesh, 0f, 2.6f, 1.2f, 1.15f, 1.15f, 0.7f, 0f, 0f, 0f,
                    glow, 0.2f, 0.1f, glow, if (boss.weakPointExposed) pulse * 1.6f else 0.7f, isShadow)
                for (side in floatArrayOf(-1f, 1f)) {
                    drawPart(shader, capsuleMesh, side * 2.2f, 2.3f + sin(t * 4f + side) * 0.35f, 0.5f, 0.9f, 2.6f, 0.9f,
                        -35f, 0f, 0f, primary, 0.85f, 0.25f, glow, 0.5f, isShadow)
                }
            }
        }
    }

    /**
     * TITAN MECHA: 4.5x player height (~7.5m), layered breakable armor, exposed reactor core,
     * shoulder cannons, pistons/cables, and 7 attack animations + ground telegraph!
     */
    private fun drawTitanMecha(
        boss: BossEntity,
        shader: ShaderProgram,
        primary: FloatArray,
        glow: FloatArray,
        pulse: Float,
        t: Float,
        isShadow: Boolean
    ) {
        val hover = sin(t * 2.4f) * 0.16f
        val slamDrop = if (boss.attackKind == BossAttackKind.MECHA_GROUND_SLAM && boss.attackTimer < 0.9f) -0.9f else 0f

        // Heavy Armored Legs + Hydraulic Pistons & Cables
        for (s in floatArrayOf(-1f, 1f)) {
            drawPart(shader, capsuleMesh, s * 1.15f, 1.25f + hover * 0.2f, 0f, 0.95f, 2.5f, 1.05f,
                0f, 0f, 0f, darkSteel, 0.88f, 0.28f, zeroEmissive, 0f, isShadow)
            drawPart(shader, cylinderMesh, s * 1.65f, 1.35f, -0.35f, 0.22f, 1.9f, 0.22f,
                -10f, 0f, 0f, silverSteel, 0.92f, 0.18f, zeroEmissive, 0f, isShadow)
            drawPart(shader, boxMesh, s * 1.15f, 0.28f, 0.35f, 1.25f, 0.52f, 1.75f,
                0f, 0f, 0f, primary, 0.85f, 0.26f, glow, 0.25f, isShadow)
        }

        // Core Torso Frame
        drawPart(shader, capsuleMesh, 0f, 3.65f + hover + slamDrop, 0f, 3.2f, 3.0f, 2.1f,
            4f, 0f, 0f, primary, 0.88f, 0.24f, zeroEmissive, 0f, isShadow)

        // Detachable Layered Chest/Shoulder Armor Plates (detach visibly as HP drops!)
        if (boss.armorStage < 2) {
            drawPart(shader, boxMesh, 0f, 3.85f + hover + slamDrop, 0.92f, 2.4f, 1.6f, 0.45f,
                -8f, 0f, 0f, silverSteel, 0.88f, 0.20f, zeroEmissive, 0f, isShadow)
        }
        if (boss.armorStage < 1) {
            for (s in floatArrayOf(-1f, 1f)) {
                drawPart(shader, sphereMesh, s * 2.35f, 4.75f + hover + slamDrop, 0f, 1.85f, 1.45f, 1.85f,
                    0f, 0f, s * -16f, primary, 0.86f, 0.22f, glow, 0.25f, isShadow)
            }
        }

        // Glowing Chest Reactor Core (Weak Point!)
        drawPart(shader, torusMesh, 0f, 3.75f + hover + slamDrop, 1.05f, 1.45f, 1.45f, 0.7f,
            90f, t * 75f, 0f, darkSteel, 0.85f, 0.2f, glow, 0.9f, isShadow)
        drawPart(shader, sphereMesh, 0f, 3.75f + hover + slamDrop, 1.15f, 1.05f, 1.05f, 0.65f,
            0f, 0f, 0f, glow, 0.2f, 0.1f, glow, if (boss.weakPointExposed) pulse * 1.9f else 0.9f, isShadow)

        // Detailed Sculpted Mecha Head + Crimson Optic Visor + Antenna Crests
        drawPart(shader, sphereMesh, 0f, 5.55f + hover + slamDrop, 0.18f, 1.55f, 1.38f, 1.55f,
            0f, sin(t * 1.6f) * 10f, 0f, primary, 0.88f, 0.20f, zeroEmissive, 0f, isShadow)
        drawPart(shader, capsuleMesh, 0f, 5.58f + hover + slamDrop, 0.88f, 1.05f, 0.34f, 0.35f,
            0f, 0f, 90f, glow, 0.2f, 0.1f, glow, pulse * 1.6f, isShadow)
        for (s in floatArrayOf(-1f, 1f)) {
            drawPart(shader, coneMesh, s * 0.68f, 6.45f + hover + slamDrop, -0.05f, 0.22f, 1.15f, 0.22f,
                -15f, 0f, s * -18f, silverSteel, 0.9f, 0.18f, glow, 0.6f, isShadow)
            // Dual Twin Shoulder Cannons!
            drawPart(shader, cylinderMesh, s * 2.05f, 5.45f + hover + slamDrop, 0.65f, 0.58f, 2.2f, 0.58f,
                82f, 0f, 0f, darkSteel, 0.90f, 0.22f, glow, if (boss.attackKind == BossAttackKind.MECHA_SHOULDER_CANNON) 2.2f else 0.5f, isShadow)
        }

        // Giant Articulated Arms + Pistons + Wrist Energy Blade
        val armSweep = if (boss.attackKind == BossAttackKind.MECHA_ARM_SWEEP) sin(t * 12f) * 48f else sin(t * 3f) * 12f
        val armLift = if (boss.attackKind == BossAttackKind.MECHA_GROUND_SLAM) -65f else -25f
        for (s in floatArrayOf(-1f, 1f)) {
            drawPart(shader, capsuleMesh, s * 2.65f, 3.15f + hover + slamDrop, 0.55f, 0.88f, 2.6f, 0.88f,
                armLift, armSweep, s * -12f, primary, 0.86f, 0.24f, zeroEmissive, 0f, isShadow)
            drawPart(shader, cylinderMesh, s * 2.95f, 2.95f + hover + slamDrop, 0.15f, 0.20f, 1.6f, 0.20f,
                armLift, 0f, 0f, silverSteel, 0.9f, 0.18f, zeroEmissive, 0f, isShadow)
        }
        // Right forearm glowing energy blade
        drawPart(shader, wingMesh, 2.65f, 2.25f + hover + slamDrop, 1.65f, 0.65f, 2.4f, 0.9f,
            78f, 0f, armSweep, glow, 0.35f, 0.12f, glow, pulse * 1.4f, isShadow)

        // Attack Telegraph Shockwave / Core Beam
        if (!isShadow && (boss.attackKind == BossAttackKind.MECHA_GIANT_SHOCKWAVE || boss.attackKind == BossAttackKind.MECHA_GROUND_SLAM) && boss.shockwaveRadius > 0.2f) {
            drawPart(shader, torusMesh, 0f, 0.45f, 0f, boss.shockwaveRadius * 2f, 0.6f, boss.shockwaveRadius * 2f,
                0f, t * 90f, 0f, glow, 0.2f, 0.1f, glow, 2.8f, isShadow)
        }
        if (!isShadow && boss.attackKind == BossAttackKind.MECHA_ENERGY_BEAM && boss.attackTimer < 1.35f) {
            drawPart(shader, cylinderMesh, 0f, 1.35f, 18f, 0.95f, 36f, 0.95f,
                90f, 0f, 0f, glow, 0.1f, 0.1f, glow, 3.0f, isShadow)
        }
    }

    /**
     * THE DIVINE GODDESS: 5.2x player height (~9.0m), opaque warm PBR sculpted female form,
     * expressive facial anatomy (brows, nose, lips, iris, hair), ornate crown, divine armor dress,
     * 6 sculpted wings, floating ring halo & crystal ornaments!
     */
    private fun drawDivineGoddess(
        boss: BossEntity,
        shader: ShaderProgram,
        primary: FloatArray,
        glow: FloatArray,
        pulse: Float,
        t: Float,
        isShadow: Boolean
    ) {
        val hover = 1.15f + sin(t * 2.1f) * 0.24f

        // Flowing Layered Celestial Dress / Skirt (Lathe sculpted silhouette, opaque ivory-gold)
        drawPart(shader, goddessDressMesh, 0f, 2.35f + hover, 0f, 2.85f, 2.85f, 2.55f,
            0f, sin(t * 1.2f) * 5f, 0f, ivoryCloth, 0.22f, 0.36f, zeroEmissive, 0f, isShadow)
        // Golden Waist Sash & Divine Crest Belt
        drawPart(shader, torusMesh, 0f, 3.55f + hover, 0f, 1.65f, 0.48f, 1.35f,
            0f, 0f, 0f, warmGold, 0.86f, 0.18f, glow, 0.45f, isShadow)

        // Sculpted Hourglass Female Torso (opaque warm skin + golden breastplate trim)
        drawPart(shader, goddessTorsoMesh, 0f, 4.45f + hover, 0f, 2.35f, 2.15f, 2.25f,
            0f, 0f, 0f, goddessSkin, 0.02f, 0.44f, zeroEmissive, 0f, isShadow)
        drawPart(shader, goddessTorsoMesh, 0f, 4.48f + hover, 0.06f, 2.42f, 1.35f, 2.30f,
            0f, 0f, 0f, warmGold, 0.85f, 0.20f, zeroEmissive, 0f, isShadow)
        // Chest Sapphire-Gold Weak Point Core Brooch
        drawPart(shader, sphereMesh, 0f, 4.68f + hover, 0.72f, 0.52f, 0.62f, 0.32f,
            0f, 0f, 0f, glow, 0.2f, 0.1f, glow, if (boss.weakPointExposed) pulse * 1.6f else 0.7f, isShadow)

        // Sculpted Female Head & Readable Facial Features (Opaque PBR skin + defined eyes, brows, nose, lips)
        val headY = 6.18f + hover
        drawPart(shader, goddessHeadMesh, 0f, headY, 0.08f, 2.35f, 2.25f, 2.35f,
            0f, 0f, 0f, goddessSkin, 0.02f, 0.42f, zeroEmissive, 0f, isShadow)
        // Nose bridge
        drawPart(shader, capsuleMesh, 0f, headY - 0.02f, 0.64f, 0.13f, 0.28f, 0.16f,
            -12f, 0f, 0f, goddessSkin, 0.02f, 0.42f, zeroEmissive, 0f, isShadow)
        // Defined Lips
        drawPart(shader, sphereMesh, 0f, headY - 0.30f, 0.56f, 0.26f, 0.10f, 0.12f,
            0f, 0f, 0f, floatArrayOf(0.82f, 0.34f, 0.38f), 0.05f, 0.30f, zeroEmissive, 0f, isShadow)

        // Expressive Luminous Eyes + Arched Brows (facing player toward -Z or forward +Z: Goddess faces player at -Z!)
        // Wait: Boss stands at z = playerS + 36 ahead of player, so player views boss's -Z side OR boss faces player (-Z)!
        // Notice Mesh & CharacterRenderer convention: put facial features on BOTH or on -Z facing player so player ALWAYS sees Goddess's face clearly!
        // Let's place Goddess facing -Z (toward camera/player) by rotating mRoot 180 deg around Y!
        for (s in floatArrayOf(-1f, 1f)) {
            // Eye socket shadow & sclera
            drawPart(shader, sphereMesh, s * 0.24f, headY + 0.10f, 0.54f, 0.20f, 0.14f, 0.10f,
                0f, 0f, 0f, floatArrayOf(0.98f, 0.98f, 1f), 0f, 0.18f, zeroEmissive, 0f, isShadow)
            // Golden-cyan glowing iris & dark pupil
            drawPart(shader, sphereMesh, s * 0.24f, headY + 0.10f, 0.59f, 0.12f, 0.11f, 0.06f,
                0f, 0f, 0f, floatArrayOf(0.18f, 0.78f, 0.96f), 0.2f, 0.1f, glow, 0.85f, isShadow)
            drawPart(shader, sphereMesh, s * 0.24f, headY + 0.10f, 0.62f, 0.055f, 0.06f, 0.03f,
                0f, 0f, 0f, floatArrayOf(0.05f, 0.06f, 0.10f), 0.1f, 0.1f, zeroEmissive, 0f, isShadow)
            // Arched Eyebrow
            drawPart(shader, capsuleMesh, s * 0.24f, headY + 0.24f, 0.55f, 0.055f, 0.24f, 0.06f,
                0f, 0f, s * 78f, floatArrayOf(0.35f, 0.22f, 0.12f), 0.05f, 0.5f, zeroEmissive, 0f, isShadow)
        }

        // Long Flowing Animated Hair + Ornate Golden & Crystal Crown
        drawPart(shader, sphereMesh, 0f, headY + 0.26f, -0.05f, 1.42f, 1.05f, 1.38f,
            0f, 0f, 0f, hairCrimsonGold, 0.18f, 0.38f, zeroEmissive, 0f, isShadow)
        for (i in -2..2) {
            val sway = sin(t * 3.2f + i * 0.7f) * 10f
            drawPart(shader, capsuleMesh, i * 0.26f, headY - 0.95f, -0.45f, 0.28f, 2.35f, 0.24f,
                14f, sway, i * -5f, hairCrimsonGold, 0.2f, 0.36f, zeroEmissive, 0f, isShadow)
        }
        // Ornate Crown Ring + 3 Golden Spires + Crystal Jewel
        drawPart(shader, torusMesh, 0f, headY + 0.62f, 0.04f, 1.38f, 0.45f, 1.38f,
            0f, 0f, 0f, warmGold, 0.90f, 0.16f, glow, 0.5f, isShadow)
        for (ci in -1..1) {
            drawPart(shader, coneMesh, ci * 0.32f, headY + 1.02f, 0.28f, 0.20f, 0.75f, 0.20f,
                0f, 0f, ci * -14f, warmGold, 0.92f, 0.15f, glow, 0.7f, isShadow)
        }

        // Smooth Sculpted Female Arms + Golden Bracers
        val armWave = if (boss.attackKind != BossAttackKind.NONE) -42f + sin(t * 7f) * 14f else -14f + sin(t * 2.5f) * 8f
        for (s in floatArrayOf(-1f, 1f)) {
            drawPart(shader, capsuleMesh, s * 1.15f, 4.35f + hover, 0.22f, 0.36f, 2.15f, 0.36f,
                armWave, 0f, s * -22f, goddessSkin, 0.02f, 0.42f, zeroEmissive, 0f, isShadow)
            drawPart(shader, sphereMesh, s * 0.98f, 5.15f + hover, 0f, 0.62f, 0.46f, 0.62f,
                0f, 0f, 0f, warmGold, 0.88f, 0.18f, zeroEmissive, 0f, isShadow)
        }

        // 6 Majestic Sculpted Solid/Energy Wings (3 Pairs) + Floating Halo
        val wingFlap = sin(t * 2.6f) * 12f
        for (pair in 0..2) {
            val scaleW = 4.6f - pair * 0.75f
            val liftDeg = 18f - pair * 22f + wingFlap
            val yW = 4.85f + hover - pair * 0.45f
            for (s in floatArrayOf(-1f, 1f)) {
                drawPart(shader, wingMesh, s * 0.65f, yW, -0.45f - pair * 0.15f,
                    s * scaleW, 2.1f - pair * 0.25f, 1.5f,
                    0f, s * -14f, s * liftDeg,
                    if (pair == 0) ivoryCloth else warmGold,
                    0.45f, 0.22f, glow, if (pair == 2) 1.0f else 0.45f, isShadow)
            }
        }
        drawPart(shader, torusMesh, 0f, headY + 0.55f, -0.58f, 3.6f, 3.6f, 0.8f,
            82f, t * 32f, 0f, warmGold, 0.88f, 0.16f, glow, 1.1f, isShadow)

        // Goddess Celestial Attacks (Spear, Solar Sphere, Circular Wave, Celestial Beam)
        if (!isShadow) {
            if (boss.attackKind == BossAttackKind.GODDESS_CELESTIAL_BEAM && boss.attackTimer < 1.35f) {
                drawPart(shader, cylinderMesh, 0f, 1.6f, 18f, 1.1f, 36f, 1.1f,
                    90f, 0f, 0f, glow, 0.1f, 0.1f, glow, 2.8f, isShadow)
            }
            if ((boss.attackKind == BossAttackKind.GODDESS_CIRCULAR_WAVE || boss.attackKind == BossAttackKind.GODDESS_WINGS_EXPLOSION) && boss.shockwaveRadius > 0.2f) {
                drawPart(shader, torusMesh, 0f, 0.55f, 0f, boss.shockwaveRadius * 2f, 0.7f, boss.shockwaveRadius * 2f,
                    0f, -t * 110f, 0f, glow, 0.3f, 0.1f, glow, 2.6f, isShadow)
            }
        }
    }

    /**
     * Renders any of the 14 Detailed 3D Obstacles + 5 Parkour Obstacles oriented along the 3D spline.
     */
    fun drawObstacle(obs: ObstacleEntity, spline: TrackSpline, worldTime: Float, shader: ShaderProgram, isShadow: Boolean) {
        spline.buildFrameMatrix(mRoot, obs.z, obs.x, obs.y, obs.branchIndex)
        when (obs.kind) {
            ObstacleKind.ROTATING_BLADES -> {
                for (b in floatArrayOf(-0.45f, 0.45f)) {
                    drawPart(shader, gearMesh, b, 0.85f, 0f, 1.35f, 1.35f, 1.8f,
                        0f, 0f, worldTime * 360f * (if (b < 0) 1f else -1f),
                        silverSteel, 0.88f, 0.20f, floatArrayOf(1f, 0.3f, 0.15f), 0.7f, isShadow)
                }
                drawPart(shader, cylinderMesh, 0f, 0.85f, 0f, 0.22f, 1.4f, 0.22f, 0f, 0f, 90f,
                    darkSteel, 0.85f, 0.25f, zeroEmissive, 0f, isShadow)
            }
            ObstacleKind.HYDRAULIC_HAMMER -> {
                val swing = sin(worldTime * 3.8f + obs.phase) * 42f
                Matrix.translateM(mRoot, 0, 0f, 3.6f, 0f)
                Matrix.rotateM(mRoot, 0, swing, 0f, 0f, 1f)
                drawPart(shader, cylinderMesh, 0f, -1.35f, 0f, 0.24f, 2.7f, 0.24f, 0f, 0f, 0f,
                    silverSteel, 0.88f, 0.2f, zeroEmissive, 0f, isShadow)
                drawPart(shader, capsuleMesh, 0f, -2.75f, 0f, 1.35f, 0.95f, 1.1f, 0f, 0f, 90f,
                    darkSteel, 0.85f, 0.24f, floatArrayOf(1f, 0.35f, 0.1f), 1.1f, isShadow)
            }
            ObstacleKind.ROBOTIC_CRUSHER -> {
                val slamY = abs(sin(worldTime * 2.8f + obs.phase)) * 1.9f
                drawPart(shader, boxMesh, 0f, 2.9f, 0f, 1.7f, 0.45f, 1.2f, 0f, 0f, 0f,
                    darkSteel, 0.85f, 0.28f, zeroEmissive, 0f, isShadow)
                drawPart(shader, cylinderMesh, 0f, 1.7f + slamY * 0.5f, 0f, 0.34f, 2.2f - slamY * 0.4f, 0.34f, 0f, 0f, 0f,
                    silverSteel, 0.9f, 0.18f, zeroEmissive, 0f, isShadow)
                drawPart(shader, boxMesh, 0f, 0.55f + slamY, 0f, 1.48f, 0.95f, 1.15f, 0f, 0f, 0f,
                    floatArrayOf(0.88f, 0.28f, 0.18f), 0.78f, 0.25f, floatArrayOf(1f, 0.35f, 0.1f), 0.9f, isShadow)
            }
            ObstacleKind.MECHANICAL_GATE -> {
                drawPart(shader, boxMesh, -0.78f, 1.15f, 0f, 0.25f, 2.3f, 0.55f, 0f, 0f, 0f,
                    darkSteel, 0.85f, 0.25f, floatArrayOf(1f, 0.4f, 0.1f), 0.8f, isShadow)
                drawPart(shader, boxMesh, 0.78f, 1.15f, 0f, 0.25f, 2.3f, 0.55f, 0f, 0f, 0f,
                    darkSteel, 0.85f, 0.25f, floatArrayOf(1f, 0.4f, 0.1f), 0.8f, isShadow)
                drawPart(shader, boxMesh, 0f, 1.05f, 0f, 1.38f, 1.65f, 0.42f, 0f, 0f, 0f,
                    silverSteel, 0.82f, 0.26f, floatArrayOf(1f, 0.25f, 0.2f), 0.5f, isShadow)
            }
            ObstacleKind.INDUSTRIAL_CONTAINER -> {
                drawPart(shader, boxMesh, 0f, 0.62f, 0f, 1.50f, 1.18f, 1.25f, 0f, 0f, 0f,
                    floatArrayOf(0.76f, 0.24f, 0.22f), 0.72f, 0.34f, floatArrayOf(1f, 0.3f, 0.15f), 0.35f, isShadow)
                for (r in floatArrayOf(-0.42f, 0f, 0.42f)) {
                    drawPart(shader, boxMesh, r, 0.62f, 0.64f, 0.12f, 1.12f, 0.08f, 0f, 0f, 0f,
                        darkSteel, 0.85f, 0.25f, zeroEmissive, 0f, isShadow)
                }
            }
            ObstacleKind.LASER_GATE -> {
                for (s in floatArrayOf(-0.7f, 0.7f)) {
                    drawPart(shader, cylinderMesh, s, 1.25f, 0f, 0.18f, 2.5f, 0.18f, 0f, 0f, 0f,
                        darkSteel, 0.88f, 0.22f, zeroEmissive, 0f, isShadow)
                }
                for (yBeam in floatArrayOf(0.55f, 1.15f, 1.75f)) {
                    drawPart(shader, cylinderMesh, 0f, yBeam, 0f, 0.10f, 1.45f, 0.10f, 0f, 0f, 90f,
                        floatArrayOf(1f, 0.2f, 0.45f), 0.2f, 0.1f, floatArrayOf(1f, 0.15f, 0.45f), 2.2f, isShadow)
                }
            }
            ObstacleKind.ENERGY_BARRIER -> {
                for (s in floatArrayOf(-0.75f, 0.75f)) {
                    drawPart(shader, cylinderMesh, s, 1.25f, 0f, 0.18f, 2.5f, 0.18f, 0f, 0f, 0f,
                        darkSteel, 0.85f, 0.22f, zeroEmissive, 0f, isShadow)
                }
                drawPart(shader, capsuleMesh, 0f, 1.65f, 0f, 0.44f, 1.65f, 0.44f, 0f, 0f, 90f,
                    floatArrayOf(1f, 0.22f, 0.55f), 0.4f, 0.15f, floatArrayOf(1f, 0.18f, 0.5f), 1.8f, isShadow)
            }
            ObstacleKind.FALLING_STRUCTURE -> {
                drawPart(shader, sphereMesh, 0f, 0.7f, 0f, 1.42f, 1.25f, 1.38f, worldTime * 45f, worldTime * 60f, 0f,
                    floatArrayOf(0.42f, 0.34f, 0.30f), 0.55f, 0.42f, floatArrayOf(1f, 0.42f, 0.1f), 0.9f, isShadow)
                if (!isShadow && obs.y > 0.2f) {
                    drawPart(shader, torusMesh, 0f, -obs.y + 0.08f, 0f, 1.55f, 0.2f, 1.55f, 0f, 0f, 0f,
                        floatArrayOf(1f, 0.25f, 0.15f), 0.1f, 0.2f, floatArrayOf(1f, 0.2f, 0.1f), 2.0f, isShadow)
                }
            }
            ObstacleKind.COLLAPSING_BRIDGE -> {
                val drop = if (obs.collapseTriggered) -1.2f else 0f
                drawPart(shader, boxMesh, 0f, 0.06f + drop, 0f, 1.48f, 0.28f, 1.75f,
                    if (obs.collapseTriggered) 18f else 0f, 0f, 0f,
                    floatArrayOf(0.88f, 0.42f, 0.12f), 0.65f, 0.3f, floatArrayOf(1f, 0.35f, 0.08f), 1.4f, isShadow)
            }
            ObstacleKind.MECHANICAL_PILLAR -> {
                drawPart(shader, cylinderMesh, 0f, 1.5f, 0f, 1.15f, 3.0f, 1.15f, 0f, 0f, 0f,
                    darkSteel, 0.86f, 0.26f, zeroEmissive, 0f, isShadow)
                drawPart(shader, torusMesh, 0f, 1.5f, 0f, 1.32f, 0.45f, 1.32f, 0f, worldTime * 50f, 0f,
                    silverSteel, 0.85f, 0.2f, floatArrayOf(0f, 0.92f, 1f), 1.1f, isShadow)
            }
            ObstacleKind.ARMORED_WRECKAGE -> {
                drawPart(shader, capsuleMesh, 0f, 0.65f, 0f, 1.1f, 1.45f, 1.1f, 75f, 24f, 15f,
                    floatArrayOf(0.45f, 0.42f, 0.38f), 0.80f, 0.38f, floatArrayOf(1f, 0.45f, 0.1f), 0.6f, isShadow)
            }
            ObstacleKind.FLOATING_CRYSTAL -> {
                val spin = worldTime * 65f + obs.phase
                drawPart(shader, coneMesh, 0f, 1.65f, 0f, 0.95f, 1.55f, 0.95f, 0f, spin, 0f,
                    floatArrayOf(0.35f, 0.92f, 1f), 0.4f, 0.12f, floatArrayOf(0.4f, 0.95f, 1f), 1.4f, isShadow)
                drawPart(shader, coneMesh, 0f, 0.85f, 0f, 0.95f, 1.15f, 0.95f, 180f, spin, 0f,
                    floatArrayOf(0.35f, 0.92f, 1f), 0.4f, 0.12f, floatArrayOf(0.4f, 0.95f, 1f), 1.4f, isShadow)
            }
            ObstacleKind.ENERGY_RING -> {
                drawPart(shader, torusMesh, 0f, 1.25f, 0f, 1.85f, 1.85f, 0.85f, 90f, 0f, worldTime * 110f,
                    floatArrayOf(0.95f, 0.32f, 1f), 0.5f, 0.15f, floatArrayOf(0.95f, 0.32f, 1f), 1.9f, isShadow)
            }
            ObstacleKind.SECURITY_TURRET -> {
                drawPart(shader, cylinderMesh, 0f, 0.45f, 0f, 1.1f, 0.9f, 1.1f, 0f, 0f, 0f,
                    darkSteel, 0.86f, 0.25f, zeroEmissive, 0f, isShadow)
                drawPart(shader, sphereMesh, 0f, 1.05f, 0f, 0.95f, 0.72f, 0.95f, 0f, sin(worldTime * 2f) * 28f, 0f,
                    silverSteel, 0.88f, 0.20f, floatArrayOf(1f, 0.25f, 0.2f), 0.8f, isShadow)
                for (s in floatArrayOf(-0.24f, 0.24f)) {
                    drawPart(shader, cylinderMesh, s, 1.08f, -0.58f, 0.15f, 0.92f, 0.15f, 90f, 0f, 0f,
                        darkSteel, 0.9f, 0.2f, floatArrayOf(1f, 0.2f, 0.2f), 1.1f, isShadow)
                }
            }
            ObstacleKind.GRAPPLE_ANCHOR -> {
                drawPart(shader, torusMesh, 0f, 0.6f, 0f, 1.35f, 1.35f, 1.35f, 90f, 0f, worldTime * 120f,
                    floatArrayOf(0.2f, 0.9f, 1f), 0.5f, 0.15f, floatArrayOf(0f, 0.95f, 1f), 1.6f, isShadow)
            }
            else -> { // RAMP, MOVING_PLATFORM, WALL_RUN_PANEL, ZIPLINE_RAIL
                val rx = if (obs.kind == ObstacleKind.RAMP) -18f else 0f
                drawPart(shader, boxMesh, 0f, obs.height * 0.5f, 0f, obs.width, obs.height, obs.depth, rx, 0f, 0f,
                    floatArrayOf(0.2f, 0.88f, 1f), 0.65f, 0.2f, floatArrayOf(0.0f, 0.95f, 1f), 1.35f, isShadow)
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
            shader.setInt("uHasAlbedoMap", 0)
            shader.setInt("uHasNormalMap", 0)
        }
        mesh.draw()
    }
}
