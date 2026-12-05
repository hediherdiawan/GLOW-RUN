package com.example.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object MeshBuilder {

    private class Builder {
        val verts = ArrayList<Float>(1024)
        val inds = ArrayList<Int>(1024)

        fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float, tx: Float, ty: Float, tz: Float): Int {
            val idx = verts.size / 11
            verts.add(x); verts.add(y); verts.add(z)
            verts.add(nx); verts.add(ny); verts.add(nz)
            verts.add(u); verts.add(v)
            verts.add(tx); verts.add(ty); verts.add(tz)
            return idx
        }

        fun addTri(a: Int, b: Int, c: Int) {
            inds.add(a); inds.add(b); inds.add(c)
        }

        fun build(instanced: Boolean = false): Mesh {
            return Mesh(verts.toFloatArray(), inds.toIntArray(), instanced)
        }
    }

    fun createBox(instanced: Boolean = false): Mesh {
        val b = Builder()
        val faces = arrayOf(
            floatArrayOf(0f, 0f, 1f, 1f, 0f, 0f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f),
            floatArrayOf(0f, 0f, -1f, -1f, 0f, 0f, 0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f),
            floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f),
            floatArrayOf(-1f, 0f, 0f, 0f, 0f, 1f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, -0.5f),
            floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f),
            floatArrayOf(0f, -1f, 0f, 1f, 0f, 0f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f)
        )
        for (f in faces) {
            val nx = f[0]; val ny = f[1]; val nz = f[2]
            val tx = f[3]; val ty = f[4]; val tz = f[5]
            val i0 = b.addVertex(f[6], f[7], f[8], nx, ny, nz, 0f, 0f, tx, ty, tz)
            val i1 = b.addVertex(f[9], f[10], f[11], nx, ny, nz, 1f, 0f, tx, ty, tz)
            val i2 = b.addVertex(f[12], f[13], f[14], nx, ny, nz, 1f, 1f, tx, ty, tz)
            val i3 = b.addVertex(f[15], f[16], f[17], nx, ny, nz, 0f, 1f, tx, ty, tz)
            b.addTri(i0, i1, i2)
            b.addTri(i0, i2, i3)
        }
        return b.build(instanced)
    }

    fun createSphere(stacks: Int = 14, slices: Int = 20, instanced: Boolean = false): Mesh {
        val b = Builder()
        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            val phi = v * PI.toFloat()
            val y = cos(phi) * 0.5f
            val r = sin(phi) * 0.5f
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * (2f * PI.toFloat())
                val x = cos(theta) * r
                val z = sin(theta) * r
                val len = sqrt(x * x + y * y + z * z).coerceAtLeast(0.0001f)
                b.addVertex(
                    x, y, z,
                    x / len, y / len, z / len,
                    u, v,
                    -sin(theta), 0f, cos(theta)
                )
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = i * stride + j
                val c = a + stride
                b.addTri(a, c, a + 1)
                b.addTri(a + 1, c, c + 1)
            }
        }
        return b.build(instanced)
    }

    /**
     * Smooth capsule mesh normalized to unit height (-0.5..0.5) and diameter 1.0 along X/Z.
     */
    fun createCapsule(hemiStacks: Int = 6, slices: Int = 18): Mesh {
        val b = Builder()
        val r = 0.5f
        val cylHalf = 0.25f
        val rings = ArrayList<Pair<Float, Float>>() // (y, radius)
        // Top cap
        for (i in 0..hemiStacks) {
            val a = (i.toFloat() / hemiStacks) * (PI.toFloat() * 0.5f)
            rings += Pair(cylHalf + cos(a) * 0.25f, sin(a) * r)
        }
        // Bottom cap
        for (i in 0..hemiStacks) {
            val a = (i.toFloat() / hemiStacks) * (PI.toFloat() * 0.5f)
            rings += Pair(-cylHalf - sin(a) * 0.25f, cos(a) * r)
        }

        for ((ri, pair) in rings.withIndex()) {
            val y = pair.first
            val rad = pair.second
            val v = ri.toFloat() / (rings.size - 1).coerceAtLeast(1)
            val nyCap = when {
                y > cylHalf -> (y - cylHalf) / 0.25f
                y < -cylHalf -> (y + cylHalf) / 0.25f
                else -> 0f
            }
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val cx = cos(theta)
                val cz = sin(theta)
                val nx = cx * (1f - kotlin.math.abs(nyCap) * 0.5f)
                val nz = cz * (1f - kotlin.math.abs(nyCap) * 0.5f)
                val nLen = sqrt(nx * nx + nyCap * nyCap + nz * nz).coerceAtLeast(0.0001f)
                b.addVertex(cx * rad, y, cz * rad, nx / nLen, nyCap / nLen, nz / nLen, u, v, -cz, 0f, cx)
            }
        }
        val stride = slices + 1
        for (rIdx in 0 until rings.size - 1) {
            for (j in 0 until slices) {
                val a = rIdx * stride + j
                val c = a + stride
                b.addTri(a, c, a + 1)
                b.addTri(a + 1, c, c + 1)
            }
        }
        return b.build(false)
    }

    /**
     * Revolved lathe surface from profile points [(radius, y), ...], front/Z scale factor optionally elliptical.
     */
    fun createLathe(profile: List<Pair<Float, Float>>, slices: Int = 22, zSquash: Float = 1.0f): Mesh {
        val b = Builder()
        val count = profile.size
        for (i in 0 until count) {
            val (r, y) = profile[i]
            val prev = profile[(i - 1).coerceAtLeast(0)]
            val next = profile[(i + 1).coerceAtMost(count - 1)]
            val dr = next.first - prev.first
            val dy = next.second - prev.second
            // Outward normal in radial plane
            val nr = dy
            val ny = -dr
            val v = i.toFloat() / (count - 1).coerceAtLeast(1)
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val ct = cos(theta)
                val st = sin(theta)
                val nx = ct * nr
                val nz = st * nr / zSquash
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
                b.addVertex(
                    ct * r, y, st * r * zSquash,
                    nx / len, ny / len, nz / len,
                    u, v, -st, 0f, ct
                )
            }
        }
        val stride = slices + 1
        for (i in 0 until count - 1) {
            for (j in 0 until slices) {
                val a = i * stride + j
                val c = a + stride
                b.addTri(a, a + 1, c)
                b.addTri(a + 1, c + 1, c)
            }
        }
        return b.build(false)
    }

    /**
     * Sculpted crescent wing feather blade along +X.
     */
    fun createWingBladeMesh(): Mesh {
        val b = Builder()
        val steps = 8
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = t
            val chord = sin(t * PI.toFloat()).coerceAtLeast(0.08f) * 0.42f * (1f - t * 0.3f)
            val sweepZ = -t * t * 0.35f
            val thick = 0.045f * (1f - t * 0.65f)
            // 4 points around airfoil ring: leading top, trailing top, trailing bot, leading bot
            b.addVertex(x, thick, sweepZ + chord, 0f, 1f, 0f, t, 0f, 1f, 0f, 0f)
            b.addVertex(x, thick * 0.4f, sweepZ - chord, 0f, 0.8f, -0.5f, t, 0.33f, 1f, 0f, 0f)
            b.addVertex(x, -thick * 0.4f, sweepZ - chord, 0f, -0.8f, -0.5f, t, 0.66f, 1f, 0f, 0f)
            b.addVertex(x, -thick, sweepZ + chord, 0f, -1f, 0f, t, 1f, 1f, 0f, 0f)
        }
        for (i in 0 until steps) {
            val base = i * 4
            val next = (i + 1) * 4
            for (k in 0 until 4) {
                val k1 = (k + 1) % 4
                b.addTri(base + k, next + k, base + k1)
                b.addTri(base + k1, next + k, next + k1)
            }
        }
        return b.build(false)
    }

    /**
     * Toothed mechanical saw / gear blade in XY plane.
     */
    fun createGearBladeMesh(teeth: Int = 12): Mesh {
        val b = Builder()
        val halfThick = 0.06f
        val innerR = 0.34f
        val outerR = 0.50f
        val segs = teeth * 2
        val frontCenter = b.addVertex(0f, 0f, halfThick, 0f, 0f, 1f, 0.5f, 0.5f, 1f, 0f, 0f)
        val backCenter = b.addVertex(0f, 0f, -halfThick, 0f, 0f, -1f, 0.5f, 0.5f, 1f, 0f, 0f)
        val ringFront = IntArray(segs + 1)
        val ringBack = IntArray(segs + 1)
        for (i in 0..segs) {
            val a = i.toFloat() / segs * 2f * PI.toFloat()
            val r = if (i % 2 == 0) outerR else innerR
            val x = cos(a) * r
            val y = sin(a) * r
            ringFront[i] = b.addVertex(x, y, halfThick, 0f, 0f, 1f, x + 0.5f, y + 0.5f, 1f, 0f, 0f)
            ringBack[i] = b.addVertex(x, y, -halfThick, 0f, 0f, -1f, x + 0.5f, y + 0.5f, 1f, 0f, 0f)
        }
        for (i in 0 until segs) {
            b.addTri(frontCenter, ringFront[i], ringFront[i + 1])
            b.addTri(backCenter, ringBack[i + 1], ringBack[i])
            b.addTri(ringFront[i], ringBack[i], ringFront[i + 1])
            b.addTri(ringFront[i + 1], ringBack[i], ringBack[i + 1])
        }
        return b.build(false)
    }

    fun createCylinder(rTop: Float = 0.5f, rBottom: Float = 0.5f, height: Float = 1f, slices: Int = 16, instanced: Boolean = false): Mesh {
        val b = Builder()
        val halfH = height * 0.5f
        for (ring in 0..1) {
            val y = if (ring == 0) -halfH else halfH
            val r = if (ring == 0) rBottom else rTop
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val cx = cos(theta)
                val cz = sin(theta)
                b.addVertex(
                    cx * r, y, cz * r,
                    cx, 0f, cz,
                    u, ring.toFloat(),
                    -cz, 0f, cx
                )
            }
        }
        val stride = slices + 1
        for (j in 0 until slices) {
            val a = j
            val c = j + stride
            b.addTri(a, a + 1, c)
            b.addTri(a + 1, c + 1, c)
        }
        val topCenter = b.addVertex(0f, halfH, 0f, 0f, 1f, 0f, 0.5f, 0.5f, 1f, 0f, 0f)
        val botCenter = b.addVertex(0f, -halfH, 0f, 0f, -1f, 0f, 0.5f, 0.5f, 1f, 0f, 0f)
        for (j in 0 until slices) {
            val t0 = j.toFloat() / slices * 2f * PI.toFloat()
            val t1 = (j + 1).toFloat() / slices * 2f * PI.toFloat()
            if (rTop > 0.001f) {
                val p0 = b.addVertex(cos(t0) * rTop, halfH, sin(t0) * rTop, 0f, 1f, 0f, 0f, 0f, 1f, 0f, 0f)
                val p1 = b.addVertex(cos(t1) * rTop, halfH, sin(t1) * rTop, 0f, 1f, 0f, 1f, 0f, 1f, 0f, 0f)
                b.addTri(topCenter, p1, p0)
            }
            if (rBottom > 0.001f) {
                val q0 = b.addVertex(cos(t0) * rBottom, -halfH, sin(t0) * rBottom, 0f, -1f, 0f, 0f, 0f, 1f, 0f, 0f)
                val q1 = b.addVertex(cos(t1) * rBottom, -halfH, sin(t1) * rBottom, 0f, -1f, 0f, 1f, 0f, 1f, 0f, 0f)
                b.addTri(botCenter, q0, q1)
            }
        }
        return b.build(instanced)
    }

    fun createCone(radius: Float = 0.5f, height: Float = 1f, slices: Int = 12, instanced: Boolean = false): Mesh {
        return createCylinder(0.01f, radius, height, slices, instanced)
    }

    fun createTorus(majorR: Float = 0.45f, minorR: Float = 0.12f, majorSeg: Int = 24, minorSeg: Int = 12): Mesh {
        val b = Builder()
        for (i in 0..majorSeg) {
            val u = i.toFloat() / majorSeg
            val theta = u * 2f * PI.toFloat()
            val ct = cos(theta)
            val st = sin(theta)
            for (j in 0..minorSeg) {
                val v = j.toFloat() / minorSeg
                val phi = v * 2f * PI.toFloat()
                val cp = cos(phi)
                val sp = sin(phi)
                val x = (majorR + minorR * cp) * ct
                val y = minorR * sp
                val z = (majorR + minorR * cp) * st
                val nx = cp * ct
                val ny = sp
                val nz = cp * st
                b.addVertex(x, y, z, nx, ny, nz, u, v, -st, 0f, ct)
            }
        }
        val stride = minorSeg + 1
        for (i in 0 until majorSeg) {
            for (j in 0 until minorSeg) {
                val a = i * stride + j
                val c = a + stride
                b.addTri(a, c, a + 1)
                b.addTri(a + 1, c, c + 1)
            }
        }
        return b.build(false)
    }

    fun createContouredTrackSegment(length: Float = 24f): Mesh {
        val b = Builder()
        val xs = floatArrayOf(-5.6f, -4.65f, -4.35f, -4.10f, 4.10f, 4.35f, 4.65f, 5.6f)
        val ys = floatArrayOf(-1.6f, -0.05f, 0.32f, 0.0f, 0.0f, 0.32f, -0.05f, -1.6f)
        val zSteps = 8
        for (zi in 0..zSteps) {
            val z = (zi.toFloat() / zSteps - 0.5f) * length
            val v = zi.toFloat() / zSteps
            for (xi in xs.indices) {
                val x = xs[xi]
                val y = ys[xi]
                val nx: Float
                val ny: Float
                when (xi) {
                    0 -> { nx = -0.7f; ny = 0.7f }
                    1 -> { nx = -0.35f; ny = 0.93f }
                    2, 3, 4, 5 -> { nx = 0f; ny = 1f }
                    6 -> { nx = 0.35f; ny = 0.93f }
                    else -> { nx = 0.7f; ny = 0.7f }
                }
                b.addVertex(x, y, z, nx, ny, 0f, (x + 5.6f) / 11.2f, v, 1f, 0f, 0f)
            }
        }
        val cols = xs.size
        for (zi in 0 until zSteps) {
            for (xi in 0 until cols - 1) {
                val a = zi * cols + xi
                val c = a + cols
                b.addTri(a, c, a + 1)
                b.addTri(a + 1, c, c + 1)
            }
        }
        return b.build(false)
    }

    fun createTerrainRidge(instanced: Boolean = true): Mesh {
        val b = Builder()
        val gx = 6
        val gz = 6
        for (iz in 0..gz) {
            val z = (iz.toFloat() / gz - 0.5f) * 2.0f
            for (ix in 0..gx) {
                val x = (ix.toFloat() / gx - 0.5f) * 2.0f
                val edge = (1f - kotlin.math.abs(x)).coerceAtLeast(0f) * (1f - kotlin.math.abs(z)).coerceAtLeast(0f)
                val y = (edge * 1.4f + 0.25f * sin(x * 3.8f) * cos(z * 3.4f)).coerceAtLeast(0f)
                val nx = -0.4f * cos(x * 3.8f)
                val nz = 0.3f * sin(z * 3.4f)
                val len = sqrt(nx * nx + 1f + nz * nz)
                b.addVertex(x, y, z, nx / len, 1f / len, nz / len, ix.toFloat() / gx, iz.toFloat() / gz, 1f, 0f, 0f)
            }
        }
        val stride = gx + 1
        for (iz in 0 until gz) {
            for (ix in 0 until gx) {
                val a = iz * stride + ix
                val c = a + stride
                b.addTri(a, c, a + 1)
                b.addTri(a + 1, c, c + 1)
            }
        }
        return b.build(instanced)
    }

    fun createQuad(): Mesh {
        val b = Builder()
        val i0 = b.addVertex(-1f, -1f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f)
        val i1 = b.addVertex(1f, -1f, 0f, 0f, 0f, 1f, 1f, 0f, 1f, 0f, 0f)
        val i2 = b.addVertex(1f, 1f, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 0f, 0f)
        val i3 = b.addVertex(-1f, 1f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 0f)
        b.addTri(i0, i1, i2)
        b.addTri(i0, i2, i3)
        return b.build(false)
    }

    fun createBillboardQuad(): Mesh {
        val b = Builder()
        val i0 = b.addVertex(-0.5f, -0.5f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f)
        val i1 = b.addVertex(0.5f, -0.5f, 0f, 0f, 0f, 1f, 1f, 0f, 1f, 0f, 0f)
        val i2 = b.addVertex(0.5f, 0.5f, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 0f, 0f)
        val i3 = b.addVertex(-0.5f, 0.5f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 0f)
        b.addTri(i0, i1, i2)
        b.addTri(i0, i2, i3)
        return b.build(false)
    }

    /**
     * Sculpted aerodynamic 3D Hoverbike chassis extruded along Z (-1.25 tail to +1.35 nose).
     */
    fun createHoverbikeBodyMesh(): Mesh {
        val b = Builder()
        // (z, halfWidth, yBottom, yTop)
        val sections = listOf(
            floatArrayOf(-1.25f, 0.08f, 0.28f, 0.42f),
            floatArrayOf(-0.92f, 0.34f, 0.16f, 0.54f),
            floatArrayOf(-0.45f, 0.42f, 0.12f, 0.46f), // dipped saddle seat
            floatArrayOf(0.05f, 0.38f, 0.14f, 0.56f),  // tank rise
            floatArrayOf(0.55f, 0.46f, 0.18f, 0.72f),  // wide front intake cowl
            floatArrayOf(1.02f, 0.24f, 0.24f, 0.52f),
            floatArrayOf(1.38f, 0.04f, 0.30f, 0.38f)   // sharp aerodynamic nose
        )
        val ringSlices = 14
        val ringStride = ringSlices + 1
        for (si in sections.indices) {
            val sec = sections[si]
            val z = sec[0]
            val hw = sec[1]
            val yb = sec[2]
            val yt = sec[3]
            val yc = (yb + yt) * 0.5f
            val hy = (yt - yb) * 0.5f
            val v = si.toFloat() / (sections.size - 1)
            for (j in 0..ringSlices) {
                val u = j.toFloat() / ringSlices
                val theta = u * 2f * PI.toFloat()
                val ct = cos(theta)
                val st = sin(theta)
                // Slight diamond bevel for sharp cyber fairing lines
                val bevel = 0.88f + 0.12f * cos(4f * theta)
                val x = ct * hw * bevel
                val y = yc + st * hy * bevel
                val nx = ct / hw.coerceAtLeast(0.05f)
                val ny = st / hy.coerceAtLeast(0.05f)
                val len = sqrt(nx * nx + ny * ny + 0.04f)
                b.addVertex(x, y, z, nx / len, ny / len, 0.15f / len, u, v, -st, ct, 0f)
            }
        }
        for (si in 0 until sections.size - 1) {
            for (j in 0 until ringSlices) {
                val a = si * ringStride + j
                val c = a + ringStride
                b.addTri(a, c, a + 1)
                b.addTri(a + 1, c, c + 1)
            }
        }
        return b.build(false)
    }

    /**
     * Multi-tiered bevelled 3D cyber pedestal dais for Hub & Codex inspection.
     */
    fun createPedestalMesh(): Mesh = createLathe(
        profile = listOf(
            0.05f to -0.35f,
            1.55f to -0.35f,
            1.42f to -0.20f,
            1.18f to -0.14f,
            1.28f to -0.04f,
            1.15f to 0.02f,
            0.02f to 0.02f
        ),
        slices = 24,
        zSquash = 1.0f
    )

    /**
     * Volumetric 3D 6-ray plasma muzzle flash star burst along +Z.
     */
    fun createMuzzleStarMesh(): Mesh {
        val b = Builder()
        val rays = 6
        val core = b.addVertex(0f, 0f, 0.0f, 0f, 0f, -1f, 0.5f, 0.5f, 1f, 0f, 0f)
        val tipFwd = b.addVertex(0f, 0f, 1.0f, 0f, 0f, 1f, 0.5f, 1f, 1f, 0f, 0f)
        val ringVerts = IntArray(rays * 2)
        for (i in 0 until rays * 2) {
            val a = i.toFloat() / (rays * 2) * 2f * PI.toFloat()
            val r = if (i % 2 == 0) 0.72f else 0.18f
            val z = if (i % 2 == 0) 0.28f else 0.16f
            val x = cos(a) * r
            val y = sin(a) * r
            ringVerts[i] = b.addVertex(x, y, z, cos(a), sin(a), 0.35f, 0.5f + x * 0.5f, 0.5f + y * 0.5f, -sin(a), cos(a), 0f)
        }
        for (i in 0 until rays * 2) {
            val next = (i + 1) % (rays * 2)
            b.addTri(core, ringVerts[next], ringVerts[i])
            b.addTri(tipFwd, ringVerts[i], ringVerts[next])
        }
        return b.build(false)
    }

    /**
     * Faceted 3D crystal shard cluster for Star Sprite pet & celestial sanctums.
     */
    fun createCrystalClusterMesh(): Mesh {
        val b = Builder()
        fun addShard(ox: Float, oz: Float, h: Float, r: Float, tiltX: Float, tiltZ: Float) {
            val sides = 5
            val baseCenter = b.addVertex(ox, -h * 0.45f, oz, 0f, -1f, 0f, 0.5f, 0f, 1f, 0f, 0f)
            val apexX = ox + tiltX
            val apexZ = oz + tiltZ
            val apex = b.addVertex(apexX, h * 0.55f, apexZ, 0f, 1f, 0f, 0.5f, 1f, 1f, 0f, 0f)
            val midRing = IntArray(sides)
            for (s in 0 until sides) {
                val a = s.toFloat() / sides * 2f * PI.toFloat()
                val vx = ox + cos(a) * r + tiltX * 0.35f
                val vz = oz + sin(a) * r + tiltZ * 0.35f
                midRing[s] = b.addVertex(vx, 0.05f, vz, cos(a), 0.15f, sin(a), s.toFloat() / sides, 0.5f, -sin(a), 0f, cos(a))
            }
            for (s in 0 until sides) {
                val n = (s + 1) % sides
                b.addTri(baseCenter, midRing[s], midRing[n])
                b.addTri(apex, midRing[n], midRing[s])
            }
        }
        addShard(0f, 0f, 1.15f, 0.24f, 0f, 0f)
        addShard(-0.22f, 0.14f, 0.72f, 0.16f, -0.18f, 0.12f)
        addShard(0.24f, 0.10f, 0.76f, 0.16f, 0.20f, 0.10f)
        addShard(0.02f, -0.24f, 0.68f, 0.15f, 0.04f, -0.22f)
        return b.build(false)
    }
}
