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
            // front +Z
            floatArrayOf(0f, 0f, 1f, 1f, 0f, 0f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f),
            // back -Z
            floatArrayOf(0f, 0f, -1f, -1f, 0f, 0f, 0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f),
            // right +X
            floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f),
            // left -X
            floatArrayOf(-1f, 0f, 0f, 0f, 0f, 1f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, -0.5f),
            // top +Y
            floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f),
            // bottom -Y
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
        // Caps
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

    /**
     * 3D contoured track cross-section with beveled shoulders, raised curbs, and depth!
     */
    fun createContouredTrackSegment(length: Float = 24f): Mesh {
        val b = Builder()
        // Cross section X points & Y elevations:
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
                    2 -> { nx = 0f; ny = 1f }
                    3, 4 -> { nx = 0f; ny = 1f }
                    5 -> { nx = 0f; ny = 1f }
                    6 -> { nx = 0.35f; ny = 0.93f }
                    else -> { nx = 0.7f; ny = 0.7f }
                }
                b.addVertex(x, y, z, nx, ny, 0f, xi.toFloat() / (xs.size - 1), v, 1f, 0f, 0f)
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

    /**
     * Contoured 3D terrain ridge/canyon side mesh with organic vertex relief.
     */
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

    fun createSkyCube(): Mesh {
        return createBox(false)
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
}
