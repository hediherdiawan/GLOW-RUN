package com.example.engine

import android.content.Context
import android.opengl.Matrix
import android.util.Base64
import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.sqrt

internal data class GlbPbrMaterial(
    val baseColor: FloatArray = floatArrayOf(1f, 1f, 1f),
    val metallic: Float = 0.0f,
    val roughness: Float = 0.72f,
    val emissive: FloatArray = floatArrayOf(0f, 0f, 0f)
)

internal data class GlbPrimitive(
    val mesh: Mesh,
    val material: GlbPbrMaterial
)

/**
 * Static glTF 2.0 mesh collection rendered by the existing GLES 3.0 PBR shader.
 * Mesh buffers are created on the GL thread and use the same 11-float vertex
 * layout as the rest of Glow Run (position, normal, UV, tangent).
 */
class GlbModel internal constructor(
    private val primitives: List<GlbPrimitive>
) {
    fun draw(shader: ShaderProgram, modelMatrix: FloatArray, shadowPass: Boolean) {
        for (primitive in primitives) {
            shader.setMat4("uModel", modelMatrix)
            if (!shadowPass) {
                shader.setVec3("uAlbedo", primitive.material.baseColor)
                shader.setFloat("uMetallic", primitive.material.metallic)
                shader.setFloat("uRoughness", primitive.material.roughness)
                shader.setVec3("uEmissive", primitive.material.emissive)
                shader.setFloat("uEmissiveStrength", if (
                    primitive.material.emissive[0] + primitive.material.emissive[1] +
                    primitive.material.emissive[2] > 0.01f
                ) 0.55f else 0f)
                shader.setInt("uMaterialMode", 0)
                shader.setVec4("uColorTint", 1f, 1f, 1f, 1f)
            }
            primitive.mesh.draw()
        }
    }

    fun release() {
        primitives.forEach { it.mesh.release() }
    }
}

/**
 * Loads a compact gzip+Base64 packaged GLB asset. The decompressed payload is
 * a standard binary glTF 2.0 file; compression only keeps source-control assets
 * small and does not change the runtime model format.
 */
object GlbAssetLoader {
    private const val TAG = "GlowRunGLB"
    private const val GLB_MAGIC = 0x46546C67
    private const val JSON_CHUNK = 0x4E4F534A
    private const val BIN_CHUNK = 0x004E4942

    fun loadCompressedBase64Asset(context: Context, assetPath: String): GlbModel? {
        return try {
            val encoded = context.assets.open(assetPath).bufferedReader(StandardCharsets.US_ASCII).use {
                it.readText().trim()
            }
            val compressed = Base64.decode(encoded, Base64.DEFAULT)
            val glbBytes = GZIPInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
            parseGlb(glbBytes)
        } catch (error: Exception) {
            Log.w(TAG, "Could not load $assetPath; using procedural character fallback", error)
            null
        }
    }

    internal fun parseGlb(bytes: ByteArray): GlbModel? {
        require(bytes.size >= 20) { "GLB is too small" }
        val input = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(input.int == GLB_MAGIC) { "Invalid GLB magic" }
        require(input.int == 2) { "Only glTF 2.0 GLB is supported" }
        val declaredLength = input.int
        require(declaredLength <= bytes.size && declaredLength >= 20) { "Invalid GLB length" }

        var jsonBytes: ByteArray? = null
        var binaryChunk: ByteArray? = null
        while (input.position() + 8 <= declaredLength) {
            val chunkLength = input.int
            val chunkType = input.int
            require(chunkLength >= 0 && input.position().toLong() + chunkLength <= declaredLength) {
                "Invalid GLB chunk length"
            }
            val chunk = ByteArray(chunkLength)
            input.get(chunk)
            when (chunkType) {
                JSON_CHUNK -> jsonBytes = chunk
                BIN_CHUNK -> binaryChunk = chunk
            }
        }

        val json = JSONObject(String(requireNotNull(jsonBytes) { "GLB JSON chunk missing" }, StandardCharsets.UTF_8).trim())
        val binary = requireNotNull(binaryChunk) { "GLB binary chunk missing" }
        val accessors = json.getJSONArray("accessors")
        val bufferViews = json.getJSONArray("bufferViews")
        val meshes = json.getJSONArray("meshes")
        val materials = json.optJSONArray("materials")
        val result = ArrayList<GlbPrimitive>()

        for (meshIndex in 0 until meshes.length()) {
            val mesh = meshes.getJSONObject(meshIndex)
            val meshPrimitives = mesh.getJSONArray("primitives")
            for (primitiveIndex in 0 until meshPrimitives.length()) {
                val primitive = meshPrimitives.getJSONObject(primitiveIndex)
                if (primitive.optInt("mode", 4) != 4) continue

                val attributes = primitive.getJSONObject("attributes")
                val positions = readFloatAccessor(binary, bufferViews, accessors, attributes.getInt("POSITION"), 3)
                val vertexCount = positions.size / 3
                if (vertexCount < 3) continue

                val normals = if (attributes.has("NORMAL")) {
                    readFloatAccessor(binary, bufferViews, accessors, attributes.getInt("NORMAL"), 3)
                } else {
                    generateNormals(positions, readIndices(binary, bufferViews, accessors, primitive.optInt("indices", -1), vertexCount))
                }
                val uvs = if (attributes.has("TEXCOORD_0")) {
                    readFloatAccessor(binary, bufferViews, accessors, attributes.getInt("TEXCOORD_0"), 2)
                } else FloatArray(vertexCount * 2)

                val indices = readIndices(
                    binary,
                    bufferViews,
                    accessors,
                    primitive.optInt("indices", -1),
                    vertexCount
                )
                require(normals.size >= vertexCount * 3) { "Invalid normal accessor" }
                require(uvs.size >= vertexCount * 2) { "Invalid UV accessor" }

                val interleaved = FloatArray(vertexCount * 11)
                for (vertex in 0 until vertexCount) {
                    val p = vertex * 3
                    val uv = vertex * 2
                    val out = vertex * 11
                    interleaved[out] = positions[p]
                    interleaved[out + 1] = positions[p + 1]
                    interleaved[out + 2] = positions[p + 2]

                    var nx = normals[p]
                    var ny = normals[p + 1]
                    var nz = normals[p + 2]
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.00001f)
                    nx /= nLen; ny /= nLen; nz /= nLen
                    interleaved[out + 3] = nx
                    interleaved[out + 4] = ny
                    interleaved[out + 5] = nz
                    interleaved[out + 6] = uvs[uv]
                    interleaved[out + 7] = uvs[uv + 1]

                    // Stable tangent fallback for static PBR meshes without TANGENT.
                    var tx: Float
                    var ty: Float
                    var tz: Float
                    if (abs(ny) < 0.9f) {
                        tx = -nz; ty = 0f; tz = nx
                    } else {
                        tx = 0f; ty = nz; tz = -ny
                    }
                    val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.00001f)
                    tx /= tLen; ty /= tLen; tz /= tLen
                    interleaved[out + 8] = tx
                    interleaved[out + 9] = ty
                    interleaved[out + 10] = tz
                }

                val materialIndex = primitive.optInt("material", -1)
                val material = parseMaterial(materials, materialIndex)
                result += GlbPrimitive(Mesh(interleaved, indices), material)
            }
        }
        require(result.isNotEmpty()) { "GLB contains no triangle primitives" }
        Log.i(TAG, "Loaded GLB with ${result.size} PBR primitives")
        return GlbModel(result)
    }

    private fun parseMaterial(materials: org.json.JSONArray?, index: Int): GlbPbrMaterial {
        if (materials == null || index !in 0 until materials.length()) return GlbPbrMaterial()
        val material = materials.getJSONObject(index)
        val pbr = material.optJSONObject("pbrMetallicRoughness")
        val base = readColor(pbr?.optJSONArray("baseColorFactor"), floatArrayOf(1f, 1f, 1f, 1f))
        val emissive = readColor(material.optJSONArray("emissiveFactor"), floatArrayOf(0f, 0f, 0f))
        return GlbPbrMaterial(
            baseColor = floatArrayOf(base[0], base[1], base[2]),
            metallic = (pbr?.optDouble("metallicFactor", 0.0) ?: 0.0).toFloat().coerceIn(0f, 1f),
            roughness = (pbr?.optDouble("roughnessFactor", 0.72) ?: 0.72).toFloat().coerceIn(0.06f, 1f),
            emissive = floatArrayOf(emissive[0], emissive[1], emissive[2])
        )
    }

    private fun readColor(array: org.json.JSONArray?, fallback: FloatArray): FloatArray {
        if (array == null) return fallback
        return FloatArray(fallback.size) { i ->
            if (i < array.length()) array.optDouble(i, fallback[i].toDouble()).toFloat() else fallback[i]
        }
    }

    private fun readFloatAccessor(
        binary: ByteArray,
        views: org.json.JSONArray,
        accessors: org.json.JSONArray,
        accessorIndex: Int,
        expectedComponents: Int
    ): FloatArray {
        val accessor = accessors.getJSONObject(accessorIndex)
        val componentCount = componentsFor(accessor.getString("type"))
        require(componentCount == expectedComponents) { "Unexpected accessor component count" }
        val componentType = accessor.getInt("componentType")
        val componentBytes = bytesPerComponent(componentType)
        val count = accessor.getInt("count")
        val view = views.getJSONObject(accessor.getInt("bufferView"))
        val stride = view.optInt("byteStride", componentCount * componentBytes)
        val start = view.optInt("byteOffset", 0) + accessor.optInt("byteOffset", 0)
        val normalized = accessor.optBoolean("normalized", false)
        val source = ByteBuffer.wrap(binary).order(ByteOrder.LITTLE_ENDIAN)
        val values = FloatArray(count * componentCount)

        for (i in 0 until count) {
            for (c in 0 until componentCount) {
                val offset = start + i * stride + c * componentBytes
                values[i * componentCount + c] = when (componentType) {
                    5126 -> source.getFloat(offset)
                    5120 -> {
                        val v = source.get(offset).toInt()
                        if (normalized) (v / 127f).coerceAtLeast(-1f) else v.toFloat()
                    }
                    5121 -> {
                        val v = source.get(offset).toInt() and 0xff
                        if (normalized) v / 255f else v.toFloat()
                    }
                    5122 -> {
                        val v = source.getShort(offset).toInt()
                        if (normalized) (v / 32767f).coerceAtLeast(-1f) else v.toFloat()
                    }
                    5123 -> {
                        val v = source.getShort(offset).toInt() and 0xffff
                        if (normalized) v / 65535f else v.toFloat()
                    }
                    else -> error("Unsupported glTF float attribute component type: $componentType")
                }
            }
        }
        return values
    }

    private fun readIndices(
        binary: ByteArray,
        views: org.json.JSONArray,
        accessors: org.json.JSONArray,
        accessorIndex: Int,
        vertexCount: Int
    ): IntArray {
        if (accessorIndex < 0) return IntArray(vertexCount) { it }
        val accessor = accessors.getJSONObject(accessorIndex)
        val componentType = accessor.getInt("componentType")
        require(componentType == 5121 || componentType == 5123 || componentType == 5125) {
            "Unsupported glTF index component type"
        }
        val count = accessor.getInt("count")
        val view = views.getJSONObject(accessor.getInt("bufferView"))
        val bytes = bytesPerComponent(componentType)
        val stride = view.optInt("byteStride", bytes)
        val start = view.optInt("byteOffset", 0) + accessor.optInt("byteOffset", 0)
        val source = ByteBuffer.wrap(binary).order(ByteOrder.LITTLE_ENDIAN)
        return IntArray(count) { i ->
            val offset = start + i * stride
            when (componentType) {
                5121 -> source.get(offset).toInt() and 0xff
                5123 -> source.getShort(offset).toInt() and 0xffff
                else -> source.getInt(offset)
            }
        }
    }

    private fun generateNormals(positions: FloatArray, indices: IntArray): FloatArray {
        val normals = FloatArray(positions.size)
        var i = 0
        while (i + 2 < indices.size) {
            val a = indices[i] * 3
            val b = indices[i + 1] * 3
            val c = indices[i + 2] * 3
            val abx = positions[b] - positions[a]
            val aby = positions[b + 1] - positions[a + 1]
            val abz = positions[b + 2] - positions[a + 2]
            val acx = positions[c] - positions[a]
            val acy = positions[c + 1] - positions[a + 1]
            val acz = positions[c + 2] - positions[a + 2]
            val nx = aby * acz - abz * acy
            val ny = abz * acx - abx * acz
            val nz = abx * acy - aby * acx
            for (vertex in intArrayOf(a, b, c)) {
                normals[vertex] += nx
                normals[vertex + 1] += ny
                normals[vertex + 2] += nz
            }
            i += 3
        }
        return normals
    }

    private fun componentsFor(type: String): Int = when (type) {
        "SCALAR" -> 1
        "VEC2" -> 2
        "VEC3" -> 3
        "VEC4" -> 4
        else -> error("Unsupported glTF accessor type: $type")
    }

    private fun bytesPerComponent(type: Int): Int = when (type) {
        5120, 5121 -> 1
        5122, 5123 -> 2
        5125, 5126 -> 4
        else -> error("Unsupported glTF component type: $type")
    }
}
