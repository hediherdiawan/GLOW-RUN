package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer

class Mesh(
    vertices: FloatArray,
    indices: IntArray,
    val supportsInstancing: Boolean = false
) {
    val vaoId: Int
    private val vboId: Int
    private val eboId: Int
    private var instanceVboId: Int = 0
    private var instanceCapacityFloats: Int = 0
    private var instanceBuffer: FloatBuffer? = null
    val indexCount: Int = indices.size

    init {
        val vaos = IntArray(1)
        val bufs = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, bufs, 0)
        vaoId = vaos[0]
        vboId = bufs[0]
        eboId = bufs[1]

        val vb = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertices)
        vb.position(0)

        val ib = ByteBuffer.allocateDirect(indices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .put(indices)
        ib.position(0)

        GLES30.glBindVertexArray(vaoId)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboId)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 4, ib, GLES30.GL_STATIC_DRAW)

        val stride = 11 * 4 // pos(3) + normal(3) + uv(2) + tangent(3)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 8 * 4)

        if (supportsInstancing) {
            val instBuf = IntArray(1)
            GLES30.glGenBuffers(1, instBuf, 0)
            instanceVboId = instBuf[0]
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVboId)
            val instStride = 20 * 4 // mat4 (16) + vec4 color (4)
            for (col in 0 until 4) {
                val attr = 4 + col
                GLES30.glEnableVertexAttribArray(attr)
                GLES30.glVertexAttribPointer(attr, 4, GLES30.GL_FLOAT, false, instStride, col * 16)
                GLES30.glVertexAttribDivisor(attr, 1)
            }
            GLES30.glEnableVertexAttribArray(8)
            GLES30.glVertexAttribPointer(8, 4, GLES30.GL_FLOAT, false, instStride, 16 * 4)
            GLES30.glVertexAttribDivisor(8, 1)
        }

        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun drawInstanced(data: FloatArray, instanceCount: Int, floatsPerInstance: Int = 20) {
        if (instanceCount <= 0 || instanceVboId == 0) return
        val neededFloats = instanceCount * floatsPerInstance
        if (instanceBuffer == null || instanceCapacityFloats < neededFloats) {
            instanceCapacityFloats = maxOf(neededFloats, 256 * floatsPerInstance)
            instanceBuffer = ByteBuffer.allocateDirect(instanceCapacityFloats * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
        }
        val fb = instanceBuffer!!
        fb.clear()
        fb.put(data, 0, neededFloats)
        fb.flip()

        GLES30.glBindVertexArray(vaoId)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, neededFloats * 4, fb, GLES30.GL_STREAM_DRAW)
        GLES30.glDrawElementsInstanced(
            GLES30.GL_TRIANGLES,
            indexCount,
            GLES30.GL_UNSIGNED_INT,
            0,
            instanceCount
        )
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        val vaos = intArrayOf(vaoId)
        GLES30.glDeleteVertexArrays(1, vaos, 0)
        val bufs = if (instanceVboId != 0) intArrayOf(vboId, eboId, instanceVboId) else intArrayOf(vboId, eboId)
        GLES30.glDeleteBuffers(bufs.size, bufs, 0)
    }
}
