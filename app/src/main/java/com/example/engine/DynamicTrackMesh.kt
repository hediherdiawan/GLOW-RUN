package com.example.engine

import android.opengl.GLES30
import com.example.game.world.TrackSpline
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.abs

/**
 * Tessellates the 3D spline track ribbon (including left/right split branches and contoured curbs)
 * dynamically around the player's current spline distance s so curves, spirals, elevated sky
 * bridges, loops, and triple splits deform in genuine 3D world space.
 */
class DynamicTrackMesh {
    private var vaoId = 0
    private var vboId = 0
    private var eboId = 0
    private var indexCount = 0
    private var lastBaseS = Float.NEGATIVE_INFINITY

    private var vertBuf: FloatBuffer? = null
    private var indBuf: IntBuffer? = null
    private val vertList = ArrayList<Float>(16384)
    private val indList = ArrayList<Int>(16384)

    private val crossXs = floatArrayOf(-5.6f, -4.65f, -4.35f, -4.10f, 4.10f, 4.35f, 4.65f, 5.6f)
    private val crossYs = floatArrayOf(-1.6f, -0.05f, 0.32f, 0.0f, 0.0f, 0.32f, -0.05f, -1.6f)
    private val crossNxs = floatArrayOf(-0.7f, -0.35f, 0f, 0f, 0f, 0f, 0.35f, 0.7f)
    private val crossNys = floatArrayOf(0.7f, 0.93f, 1f, 1f, 1f, 1f, 0.93f, 0.7f)

    fun initGl() {
        if (vaoId != 0) return
        val vaos = IntArray(1)
        val bufs = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, bufs, 0)
        vaoId = vaos[0]
        vboId = bufs[0]
        eboId = bufs[1]

        GLES30.glBindVertexArray(vaoId)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboId)

        val stride = 11 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 8 * 4)
        GLES30.glBindVertexArray(0)
    }

    fun updateForPlayer(spline: TrackSpline, playerS: Float, lodDistance: Float) {
        initGl()
        val snappedStart = (kotlin.math.floor((playerS - 18f) / 2f) * 2f).coerceAtLeast(0f)
        if (abs(snappedStart - lastBaseS) < 2.0f && indexCount > 0) return
        lastBaseS = snappedStart

        val step = 2.0f
        val endS = snappedStart + lodDistance.coerceIn(70f, 170f) + 20f
        vertList.clear()
        indList.clear()

        // Main / center branch (branchIndex = 1), plus left(0) & right(2) split branches when diverged
        appendRibbon(spline, snappedStart, endS, step, branchIndex = 1, onlyWhenSplit = false)
        appendRibbon(spline, snappedStart, endS, step, branchIndex = 0, onlyWhenSplit = true)
        appendRibbon(spline, snappedStart, endS, step, branchIndex = 2, onlyWhenSplit = true)

        indexCount = indList.size
        if (indexCount == 0) return

        val vFloats = vertList.size
        if (vertBuf == null || vertBuf!!.capacity() < vFloats) {
            vertBuf = ByteBuffer.allocateDirect(vFloats * 4 * 2).order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        val vb = vertBuf!!
        vb.clear()
        for (i in 0 until vFloats) vb.put(vertList[i])
        vb.flip()

        if (indBuf == null || indBuf!!.capacity() < indexCount) {
            indBuf = ByteBuffer.allocateDirect(indexCount * 4 * 2).order(ByteOrder.nativeOrder()).asIntBuffer()
        }
        val ib = indBuf!!
        ib.clear()
        for (i in 0 until indexCount) ib.put(indList[i])
        ib.flip()

        GLES30.glBindVertexArray(vaoId)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vFloats * 4, vb, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboId)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indexCount * 4, ib, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glBindVertexArray(0)
    }

    private fun appendRibbon(
        spline: TrackSpline,
        startS: Float,
        endS: Float,
        step: Float,
        branchIndex: Int,
        onlyWhenSplit: Boolean
    ) {
        val cols = crossXs.size
        var s = startS
        var prevRowStart = -1
        while (s <= endS) {
            val f = spline.sample(s, branchIndex)
            if (onlyWhenSplit && f.splitOffset < 0.35f) {
                prevRowStart = -1
                s += step
                continue
            }
            val rowStart = vertList.size / 11
            val vCoord = s / 120f
            val scale = if (onlyWhenSplit) 0.56f else 1.0f
            for (ci in 0 until cols) {
                val lx = crossXs[ci] * scale
                val ly = crossYs[ci]
                val wx = f.x + f.rightX * lx + f.upX * ly
                val wy = f.y + f.rightY * lx + f.upY * ly
                val wz = f.z + f.rightZ * lx + f.upZ * ly

                val lnx = crossNxs[ci]
                val lny = crossNys[ci]
                val nx = f.rightX * lnx + f.upX * lny
                val ny = f.rightY * lnx + f.upY * lny
                val nz = f.rightZ * lnx + f.upZ * lny

                vertList.add(wx); vertList.add(wy); vertList.add(wz)
                vertList.add(nx); vertList.add(ny); vertList.add(nz)
                vertList.add((crossXs[ci] + 5.6f) / 11.2f); vertList.add(vCoord)
                vertList.add(f.rightX); vertList.add(f.rightY); vertList.add(f.rightZ)
            }

            if (prevRowStart >= 0) {
                for (ci in 0 until cols - 1) {
                    val a = prevRowStart + ci
                    val c = rowStart + ci
                    indList.add(a); indList.add(c); indList.add(a + 1)
                    indList.add(a + 1); indList.add(c); indList.add(c + 1)
                }
            }
            prevRowStart = rowStart
            s += step
        }
    }

    fun draw() {
        if (vaoId == 0 || indexCount == 0) return
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }
}
