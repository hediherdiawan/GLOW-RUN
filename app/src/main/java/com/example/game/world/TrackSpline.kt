package com.example.game.world

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class TrackSegmentKind(val label: String) {
    STRAIGHT("Straight"),
    CURVE_LEFT("Curved Left"),
    CURVE_RIGHT("Curved Right"),
    SPIRAL_UP("Ascending Spiral"),
    SPIRAL_DOWN("Descending Spiral"),
    ELEVATED_BRIDGE("Elevated Sky Bridge"),
    SPLIT_ROUTE("Triple Split Route"),
    LOOP_DROP("Loop & Drop")
}

data class TrackSample(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val fwdX: Float = 0f,
    val fwdY: Float = 0f,
    val fwdZ: Float = 1f,
    val rightX: Float = 1f,
    val rightY: Float = 0f,
    val rightZ: Float = 0f,
    val upX: Float = 0f,
    val upY: Float = 1f,
    val upZ: Float = 0f,
    val bankAngleDeg: Float = 0f,
    val kind: TrackSegmentKind = TrackSegmentKind.STRAIGHT,
    val splitOffset: Float = 0f,
    val isElevated: Boolean = false
)

/**
 * Continuous 3D parametric spline track system supporting curves, helical spirals,
 * elevated sky bridges, split 3-branch routes, and loop/drop sections.
 *
 * Integration step preserves C1 position & tangent continuity and keeps +X
 * aligned with screen-left when forward is +Z so RunnerInputMapper stays intuitive.
 */
class TrackSpline {
    private data class Knot(
        val s: Float,
        val x: Float,
        val y: Float,
        val z: Float,
        val yaw: Float,
        val pitch: Float,
        val bankDeg: Float,
        val kind: TrackSegmentKind,
        val splitPhase: Float
    )

    private val knots = ArrayList<Knot>(2048)
    private val stepDist = 2.0f
    private var curS = 0f
    private var curX = 0f
    private var curY = 0f
    private var curZ = 0f
    private var curYaw = 0f
    private var curPitch = 0f
    private var curBank = 0f

    private var segStartS = 0f
    private var segEndS = 36f
    private var curKind = TrackSegmentKind.STRAIGHT
    private var segIndex = 0
    private var targetYawRate = 0f
    private var targetPitch = 0f
    private var targetBank = 0f
    var bossArenaFlatten = false

    init {
        reset()
    }

    fun reset() {
        knots.clear()
        curS = 0f
        curX = 0f
        curY = 0f
        curZ = 0f
        curYaw = 0f
        curPitch = 0f
        curBank = 0f
        curKind = TrackSegmentKind.STRAIGHT
        segIndex = 0
        segStartS = 0f
        segEndS = 36f
        targetYawRate = 0f
        targetPitch = 0f
        targetBank = 0f
        bossArenaFlatten = false
        knots += Knot(0f, 0f, 0f, 0f, 0f, 0f, 0f, TrackSegmentKind.STRAIGHT, 0f)
        ensureGeneratedUpTo(260f)
    }

    fun ensureGeneratedUpTo(targetS: Float) {
        while (curS < targetS) {
            if (curS >= segEndS) {
                advanceSegment()
            }
            val yawRate = if (bossArenaFlatten) 0f else targetYawRate
            val desiredPitch = if (bossArenaFlatten) 0f else targetPitch
            val desiredBank = if (bossArenaFlatten) 0f else targetBank

            curYaw += yawRate * stepDist
            curPitch += (desiredPitch - curPitch) * 0.10f
            curBank += (desiredBank - curBank) * 0.12f

            val cosP = cos(curPitch)
            val fx = sin(curYaw) * cosP
            val fy = sin(curPitch)
            val fz = cos(curYaw) * cosP

            curX += fx * stepDist
            curY += fy * stepDist
            curZ += fz * stepDist
            curS += stepDist

            val splitPhase = if (curKind == TrackSegmentKind.SPLIT_ROUTE && !bossArenaFlatten) {
                ((curS - segStartS) / (segEndS - segStartS).coerceAtLeast(1f)).coerceIn(0f, 1f)
            } else {
                0f
            }
            knots += Knot(curS, curX, curY, curZ, curYaw, curPitch, curBank, curKind, splitPhase)
        }
    }

    private fun advanceSegment() {
        segIndex++
        segStartS = curS
        if (bossArenaFlatten) {
            curKind = TrackSegmentKind.STRAIGHT
            segEndS = curS + 64f
            targetYawRate = 0f
            targetPitch = 0f
            targetBank = 0f
            return
        }
        val pattern = arrayOf(
            TrackSegmentKind.CURVE_LEFT,
            TrackSegmentKind.ELEVATED_BRIDGE,
            TrackSegmentKind.CURVE_RIGHT,
            TrackSegmentKind.SPLIT_ROUTE,
            TrackSegmentKind.SPIRAL_UP,
            TrackSegmentKind.LOOP_DROP,
            TrackSegmentKind.SPIRAL_DOWN,
            TrackSegmentKind.CURVE_LEFT
        )
        curKind = pattern[(segIndex - 1) % pattern.size]
        when (curKind) {
            TrackSegmentKind.STRAIGHT -> {
                segEndS = curS + 48f
                targetYawRate = 0f; targetPitch = 0f; targetBank = 0f
            }
            TrackSegmentKind.CURVE_LEFT -> {
                segEndS = curS + 64f
                targetYawRate = 0.015f; targetPitch = 0.02f; targetBank = -14f
            }
            TrackSegmentKind.CURVE_RIGHT -> {
                segEndS = curS + 64f
                targetYawRate = -0.015f; targetPitch = -0.02f; targetBank = 14f
            }
            TrackSegmentKind.SPIRAL_UP -> {
                segEndS = curS + 84f
                targetYawRate = 0.025f; targetPitch = 0.16f; targetBank = -20f
            }
            TrackSegmentKind.SPIRAL_DOWN -> {
                segEndS = curS + 80f
                targetYawRate = -0.023f; targetPitch = -0.15f; targetBank = 18f
            }
            TrackSegmentKind.ELEVATED_BRIDGE -> {
                segEndS = curS + 72f
                targetYawRate = 0.004f; targetPitch = 0.07f; targetBank = 0f
            }
            TrackSegmentKind.SPLIT_ROUTE -> {
                segEndS = curS + 72f
                targetYawRate = 0f; targetPitch = 0f; targetBank = 0f
            }
            TrackSegmentKind.LOOP_DROP -> {
                segEndS = curS + 76f
                targetYawRate = 0.006f; targetPitch = -0.22f; targetBank = 12f
            }
        }
    }

    fun sample(s: Float, branchIndex: Int = 1): TrackSample {
        val clampedS = s.coerceAtLeast(0f)
        if (clampedS + 40f > curS) ensureGeneratedUpTo(clampedS + 200f)

        val idxFloat = clampedS / stepDist
        val i0 = idxFloat.toInt().coerceIn(0, knots.size - 2)
        val i1 = (i0 + 1).coerceAtMost(knots.size - 1)
        val frac = (idxFloat - i0).coerceIn(0f, 1f)

        val k0 = knots[i0]
        val k1 = knots[i1]

        val x = k0.x + (k1.x - k0.x) * frac
        val y = k0.y + (k1.y - k0.y) * frac
        val z = k0.z + (k1.z - k0.z) * frac
        val yaw = k0.yaw + (k1.yaw - k0.yaw) * frac
        val pitch = k0.pitch + (k1.pitch - k0.pitch) * frac
        val bankDeg = k0.bankDeg + (k1.bankDeg - k0.bankDeg) * frac
        val splitPhase = k0.splitPhase + (k1.splitPhase - k0.splitPhase) * frac

        val cosP = cos(pitch)
        val fx = sin(yaw) * cosP
        val fy = sin(pitch)
        val fz = cos(yaw) * cosP

        val rLen = sqrt(fz * fz + fx * fx).coerceAtLeast(0.0001f)
        val rx0 = fz / rLen
        val rz0 = -fx / rLen

        val bankRad = Math.toRadians(bankDeg.toDouble()).toFloat()
        val cb = cos(bankRad)
        val sb = sin(bankRad)

        val ux0 = fy * rz0
        val uy0 = fz * rx0 - fx * rz0
        val uz0 = -fy * rx0

        val rightX = rx0 * cb + ux0 * sb
        val rightY = uy0 * sb
        val rightZ = rz0 * cb + uz0 * sb

        val upX = ux0 * cb - rx0 * sb
        val upY = uy0 * cb
        val upZ = uz0 * cb - rz0 * sb

        val splitSpread = if (splitPhase > 0.001f && splitPhase < 0.999f) {
            sin(splitPhase * PI.toFloat()) * 4.8f
        } else 0f

        val branchOffset = when (branchIndex) {
            0 -> +splitSpread // Left split (+X = screen-left)
            2 -> -splitSpread // Right split (-X = screen-right)
            else -> 0f
        }

        return TrackSample(
            x = x + rightX * branchOffset,
            y = y + rightY * branchOffset,
            z = z + rightZ * branchOffset,
            fwdX = fx, fwdY = fy, fwdZ = fz,
            rightX = rightX, rightY = rightY, rightZ = rightZ,
            upX = upX, upY = upY, upZ = upZ,
            bankAngleDeg = bankDeg,
            kind = k0.kind,
            splitOffset = splitSpread,
            isElevated = k0.kind == TrackSegmentKind.ELEVATED_BRIDGE || k0.kind == TrackSegmentKind.SPIRAL_UP
        )
    }

    fun toWorldPos(s: Float, laneX: Float, heightY: Float, branchIndex: Int = 1): FloatArray {
        val f = sample(s, branchIndex)
        return floatArrayOf(
            f.x + f.rightX * laneX + f.upX * heightY,
            f.y + f.rightY * laneX + f.upY * heightY,
            f.z + f.rightZ * laneX + f.upZ * heightY
        )
    }

    /**
     * Builds a 4x4 column-major model matrix oriented along the spline tangent/right/up frame at (s, laneX, heightY).
     */
    fun buildFrameMatrix(out: FloatArray, s: Float, laneX: Float, heightY: Float, branchIndex: Int = 1) {
        val f = sample(s, branchIndex)
        out[0] = f.rightX; out[1] = f.rightY; out[2] = f.rightZ; out[3] = 0f
        out[4] = f.upX;    out[5] = f.upY;    out[6] = f.upZ;    out[7] = 0f
        out[8] = f.fwdX;   out[9] = f.fwdY;   out[10] = f.fwdZ;  out[11] = 0f
        out[12] = f.x + f.rightX * laneX + f.upX * heightY
        out[13] = f.y + f.rightY * laneX + f.upY * heightY
        out[14] = f.z + f.rightZ * laneX + f.upZ * heightY
        out[15] = 1f
    }
}
