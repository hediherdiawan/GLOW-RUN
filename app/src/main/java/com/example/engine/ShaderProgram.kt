package com.example.engine

import android.opengl.GLES30
import android.util.Log

class ShaderProgram(vertexSource: String, fragmentSource: String, label: String) {
    val programId: Int
    private val uniformCache = HashMap<String, Int>(32)

    init {
        val vert = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource, "$label.vert")
        val frag = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource, "$label.frag")
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vert)
        GLES30.glAttachShader(prog, frag)
        GLES30.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(prog)
            Log.e("GlowShader", "Link error [$label]: $log")
            GLES30.glDeleteProgram(prog)
            programId = 0
        } else {
            programId = prog
        }
        GLES30.glDeleteShader(vert)
        GLES30.glDeleteShader(frag)
    }

    fun use() {
        if (programId != 0) GLES30.glUseProgram(programId)
    }

    private fun loc(name: String): Int {
        if (programId == 0) return -1
        return uniformCache.getOrPut(name) {
            GLES30.glGetUniformLocation(programId, name)
        }
    }

    fun setInt(name: String, v: Int) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform1i(l, v)
    }

    fun setFloat(name: String, v: Float) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform1f(l, v)
    }

    fun setVec2(name: String, x: Float, y: Float) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform2f(l, x, y)
    }

    fun setVec3(name: String, x: Float, y: Float, z: Float) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform3f(l, x, y, z)
    }

    fun setVec3(name: String, arr: FloatArray) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform3f(l, arr[0], arr[1], arr[2])
    }

    fun setVec4(name: String, x: Float, y: Float, z: Float, w: Float) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform4f(l, x, y, z, w)
    }

    fun setMat4(name: String, matrix: FloatArray) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniformMatrix4fv(l, 1, false, matrix, 0)
    }

    fun setVec3Array(name: String, count: Int, data: FloatArray) {
        val l = loc(name)
        if (l >= 0 && count > 0) GLES30.glUniform3fv(l, count, data, 0)
    }

    fun setFloatArray(name: String, count: Int, data: FloatArray) {
        val l = loc(name)
        if (l >= 0 && count > 0) GLES30.glUniform1fv(l, count, data, 0)
    }

    fun release() {
        if (programId != 0) GLES30.glDeleteProgram(programId)
    }

    companion object {
        private fun compileShader(type: Int, src: String, tag: String): Int {
            val id = GLES30.glCreateShader(type)
            GLES30.glShaderSource(id, src)
            GLES30.glCompileShader(id)
            val compiled = IntArray(1)
            GLES30.glGetShaderiv(id, GLES30.GL_COMPILE_STATUS, compiled, 0)
            if (compiled[0] == 0) {
                val log = GLES30.glGetShaderInfoLog(id)
                Log.e("GlowShader", "Compile error [$tag]: $log")
            }
            return id
        }
    }
}
