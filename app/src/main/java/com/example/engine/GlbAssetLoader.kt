package com.example.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Base64
import android.util.Log
import org.json.JSONArray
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
    val emissive: FloatArray = floatArrayOf(0f, 0f, 0f),
    val alphaMode: String = "OPAQUE",
    val alphaCutoff: Float = 0.5f,
    val baseColorTexId: Int = 0,
    val normalTexId: Int = 0,
    val metallicRoughnessTexId: Int = 0,
    val emissiveTexId: Int = 0
)

internal data class GlbPrimitive(
    val mesh: Mesh,
    val material: GlbPbrMaterial,
    val nodeIndex: Int = -1
)

internal data class GlbNode(
    val localMatrix: FloatArray,
    val children: IntArray,
    var worldMatrix: FloatArray = FloatArray(16)
)

internal data class GlbAnimChannel(
    val nodeIndex: Int,
    val path: String, // translation, rotation, scale
    val times: FloatArray,
    val values: FloatArray
)

internal data class GlbSkin(
    val jointNodes: IntArray,
    val inverseBindMatrices: FloatArray
)

/**
 * Full glTF 2.0 GLB model supporting PBR textures (baseColor, normal, metallicRoughness, emissive),
 * vertex tangents, node hierarchy transforms, keyframe animations, and skeletal skin metadata.
 */
class GlbModel internal constructor(
    private val primitives: List<GlbPrimitive>,
    private val nodes: List<GlbNode>,
    private val rootNodes: IntArray,
    private val animations: List<GlbAnimChannel>,
    private val skins: List<GlbSkin>,
    private val textureIds: IntArray
) {
    private val drawMat = FloatArray(16)
    private val animTmpMat = FloatArray(16)

    fun draw(shader: ShaderProgram, modelMatrix: FloatArray, shadowPass: Boolean, animTime: Float = 0f) {
        updateNodeHierarchy(animTime)
        for (primitive in primitives) {
            if (primitive.nodeIndex in nodes.indices) {
                Matrix.multiplyMM(drawMat, 0, modelMatrix, 0, nodes[primitive.nodeIndex].worldMatrix, 0)
            } else {
                System.arraycopy(modelMatrix, 0, drawMat, 0, 16)
            }
            shader.setMat4("uModel", drawMat)
            if (!shadowPass) {
                val mat = primitive.material
                shader.setVec3("uAlbedo", mat.baseColor)
                shader.setFloat("uMetallic", mat.metallic)
                shader.setFloat("uRoughness", mat.roughness)
                shader.setVec3("uEmissive", mat.emissive)
                val hasEmissive = mat.emissive[0] + mat.emissive[1] + mat.emissive[2] > 0.01f || mat.emissiveTexId != 0
                shader.setFloat("uEmissiveStrength", if (hasEmissive) 0.65f else 0f)
                shader.setInt("uMaterialMode", if (mat.alphaMode == "BLEND") 4 else 0)
                shader.setVec4("uColorTint", 1f, 1f, 1f, 1f)

                if (mat.baseColorTexId != 0) {
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, mat.baseColorTexId)
                    shader.setInt("uAlbedoMap", 1)
                    shader.setInt("uHasAlbedoMap", 1)
                } else {
                    shader.setInt("uHasAlbedoMap", 0)
                }
                if (mat.normalTexId != 0) {
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, mat.normalTexId)
                    shader.setInt("uNormalMap", 2)
                    shader.setInt("uHasNormalMap", 1)
                } else {
                    shader.setInt("uHasNormalMap", 0)
                }
            }
            primitive.mesh.draw()
            if (!shadowPass && primitive.material.baseColorTexId != 0) {
                shader.setInt("uHasAlbedoMap", 0)
                shader.setInt("uHasNormalMap", 0)
            }
        }
    }

    private fun updateNodeHierarchy(animTime: Float) {
        if (nodes.isEmpty()) return
        for (node in nodes) {
            System.arraycopy(node.localMatrix, 0, node.worldMatrix, 0, 16)
        }
        if (animations.isNotEmpty() && animTime > 0f) {
            for (ch in animations) {
                if (ch.nodeIndex !in nodes.indices || ch.times.isEmpty()) continue
                val maxT = ch.times.last().coerceAtLeast(0.01f)
                val t = animTime % maxT
                var k0 = 0
                for (i in 0 until ch.times.size - 1) {
                    if (t >= ch.times[i]) k0 = i
                }
                val k1 = (k0 + 1).coerceAtMost(ch.times.size - 1)
                val span = (ch.times[k1] - ch.times[k0]).coerceAtLeast(0.0001f)
                val f = ((t - ch.times[k0]) / span).coerceIn(0f, 1f)
                if (ch.path == "translation" && ch.values.size >= (k1 + 1) * 3) {
                    val tx = ch.values[k0 * 3] + (ch.values[k1 * 3] - ch.values[k0 * 3]) * f
                    val ty = ch.values[k0 * 3 + 1] + (ch.values[k1 * 3 + 1] - ch.values[k0 * 3 + 1]) * f
                    val tz = ch.values[k0 * 3 + 2] + (ch.values[k1 * 3 + 2] - ch.values[k0 * 3 + 2]) * f
                    Matrix.setIdentityM(animTmpMat, 0)
                    Matrix.translateM(animTmpMat, 0, tx, ty, tz)
                    System.arraycopy(animTmpMat, 0, nodes[ch.nodeIndex].worldMatrix, 0, 16)
                }
            }
        }
        val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
        for (root in rootNodes) {
            if (root in nodes.indices) propagateNode(root, identity)
        }
    }

    private fun propagateNode(nodeIdx: Int, parentWorld: FloatArray) {
        val node = nodes[nodeIdx]
        val combined = FloatArray(16)
        Matrix.multiplyMM(combined, 0, parentWorld, 0, node.worldMatrix, 0)
        System.arraycopy(combined, 0, node.worldMatrix, 0, 16)
        for (child in node.children) {
            if (child in nodes.indices) propagateNode(child, combined)
        }
    }

    fun release() {
        primitives.forEach { it.mesh.release() }
        if (textureIds.isNotEmpty()) {
            GLES30.glDeleteTextures(textureIds.size, textureIds, 0)
        }
    }
}

/**
 * Loads binary glTF 2.0 (.glb) or compressed base64 (.glb.gz.b64) assets.
 */
object GlbAssetLoader {
    private const val TAG = "GlowRunGLB"
    private const val GLB_MAGIC = 0x46546C67
    private const val JSON_CHUNK = 0x4E4F534A
    private const val BIN_CHUNK = 0x004E4942

    fun loadGlbAsset(context: Context, assetPath: String): GlbModel? {
        return try {
            val bytes = context.assets.open(assetPath).use { it.readBytes() }
            parseGlb(bytes)
        } catch (error: Exception) {
            Log.w(TAG, "Could not load $assetPath", error)
            null
        }
    }

    fun loadCompressedBase64Asset(context: Context, assetPath: String): GlbModel? {
        return try {
            val encoded = context.assets.open(assetPath).bufferedReader(StandardCharsets.US_ASCII).use {
                it.readText().trim()
            }
            val compressed = Base64.decode(encoded, Base64.DEFAULT)
            val glbBytes = GZIPInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
            parseGlb(glbBytes)
        } catch (error: Exception) {
            Log.w(TAG, "Could not load $assetPath; using smooth procedural fallback", error)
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

        // Load embedded GLB textures
        val loadedTexIds = loadTextures(json, binary, bufferViews)

        // Parse Node Hierarchy
        val nodesArr = json.optJSONArray("nodes")
        val nodes = ArrayList<GlbNode>()
        val meshToNode = HashMap<Int, Int>()
        if (nodesArr != null) {
            for (ni in 0 until nodesArr.length()) {
                val nObj = nodesArr.getJSONObject(ni)
                val localMat = FloatArray(16)
                if (nObj.has("matrix")) {
                    val mArr = nObj.getJSONArray("matrix")
                    for (k in 0 until 16) localMat[k] = mArr.optDouble(k, if (k % 5 == 0) 1.0 else 0.0).toFloat()
                } else {
                    Matrix.setIdentityM(localMat, 0)
                    nObj.optJSONArray("translation")?.let { t ->
                        Matrix.translateM(localMat, 0, t.optDouble(0).toFloat(), t.optDouble(1).toFloat(), t.optDouble(2).toFloat())
                    }
                    nObj.optJSONArray("rotation")?.let { q ->
                        val qMat = quatToMatrix(q.optDouble(0).toFloat(), q.optDouble(1).toFloat(), q.optDouble(2).toFloat(), q.optDouble(3, 1.0).toFloat())
                        val tmp = FloatArray(16)
                        Matrix.multiplyMM(tmp, 0, localMat, 0, qMat, 0)
                        System.arraycopy(tmp, 0, localMat, 0, 16)
                    }
                    nObj.optJSONArray("scale")?.let { s ->
                        Matrix.scaleM(localMat, 0, s.optDouble(0, 1.0).toFloat(), s.optDouble(1, 1.0).toFloat(), s.optDouble(2, 1.0).toFloat())
                    }
                }
                val chArr = nObj.optJSONArray("children")
                val children = if (chArr != null) IntArray(chArr.length()) { chArr.getInt(it) } else IntArray(0)
                if (nObj.has("mesh")) {
                    meshToNode[nObj.getInt("mesh")] = ni
                }
                nodes += GlbNode(localMat, children)
            }
        }
        val scenesArr = json.optJSONArray("scenes")
        val sceneIdx = json.optInt("scene", 0)
        val rootNodes = if (scenesArr != null && sceneIdx in 0 until scenesArr.length()) {
            val rArr = scenesArr.getJSONObject(sceneIdx).optJSONArray("nodes")
            if (rArr != null) IntArray(rArr.length()) { rArr.getInt(it) } else IntArray(0)
        } else IntArray(0)

        // Parse Animations
        val animChannels = parseAnimations(json, binary, bufferViews, accessors)

        // Parse Skins
        val skins = parseSkins(json, binary, bufferViews, accessors)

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

                val indices = readIndices(
                    binary, bufferViews, accessors,
                    primitive.optInt("indices", -1), vertexCount
                )
                val normals = if (attributes.has("NORMAL")) {
                    readFloatAccessor(binary, bufferViews, accessors, attributes.getInt("NORMAL"), 3)
                } else {
                    generateNormals(positions, indices)
                }
                val uvs = if (attributes.has("TEXCOORD_0")) {
                    readFloatAccessor(binary, bufferViews, accessors, attributes.getInt("TEXCOORD_0"), 2)
                } else FloatArray(vertexCount * 2)
                val tangents = if (attributes.has("TANGENT")) {
                    readFloatAccessor(binary, bufferViews, accessors, attributes.getInt("TANGENT"), 4)
                } else null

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

                    if (tangents != null && tangents.size >= (vertex + 1) * 4) {
                        interleaved[out + 8] = tangents[vertex * 4]
                        interleaved[out + 9] = tangents[vertex * 4 + 1]
                        interleaved[out + 10] = tangents[vertex * 4 + 2]
                    } else {
                        var tx: Float; var ty: Float; var tz: Float
                        if (abs(ny) < 0.9f) {
                            tx = -nz; ty = 0f; tz = nx
                        } else {
                            tx = 0f; ty = nz; tz = -ny
                        }
                        val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.00001f)
                        interleaved[out + 8] = tx / tLen
                        interleaved[out + 9] = ty / tLen
                        interleaved[out + 10] = tz / tLen
                    }
                }

                val materialIndex = primitive.optInt("material", -1)
                val material = parseMaterial(materials, materialIndex, loadedTexIds)
                result += GlbPrimitive(
                    mesh = Mesh(interleaved, indices),
                    material = material,
                    nodeIndex = meshToNode[meshIndex] ?: -1
                )
            }
        }
        require(result.isNotEmpty()) { "GLB contains no triangle primitives" }
        Log.i(TAG, "Loaded GLB with ${result.size} PBR primitives, ${nodes.size} nodes, ${loadedTexIds.size} textures")
        return GlbModel(result, nodes, rootNodes, animChannels, skins, loadedTexIds)
    }

    private fun loadTextures(json: JSONObject, binary: ByteArray, bufferViews: JSONArray): IntArray {
        val images = json.optJSONArray("images") ?: return IntArray(0)
        val textures = json.optJSONArray("textures") ?: return IntArray(0)
        val imageGlIds = IntArray(images.length())
        for (i in 0 until images.length()) {
            val img = images.getJSONObject(i)
            val bvIdx = img.optInt("bufferView", -1)
            if (bvIdx in 0 until bufferViews.length()) {
                val bv = bufferViews.getJSONObject(bvIdx)
                val offset = bv.optInt("byteOffset", 0)
                val len = bv.getInt("byteLength")
                val bmp = BitmapFactory.decodeByteArray(binary, offset, len)
                if (bmp != null) {
                    val texArr = IntArray(1)
                    GLES30.glGenTextures(1, texArr, 0)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texArr[0])
                    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
                    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
                    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
                    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
                    GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
                    GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
                    bmp.recycle()
                    imageGlIds[i] = texArr[0]
                }
            }
        }
        return IntArray(textures.length()) { ti ->
            val src = textures.getJSONObject(ti).optInt("source", -1)
            if (src in imageGlIds.indices) imageGlIds[src] else 0
        }
    }

    private fun parseAnimations(
        json: JSONObject,
        binary: ByteArray,
        bufferViews: JSONArray,
        accessors: JSONArray
    ): List<GlbAnimChannel> {
        val anims = json.optJSONArray("animations") ?: return emptyList()
        if (anims.length() == 0) return emptyList()
        val first = anims.getJSONObject(0)
        val samplers = first.optJSONArray("samplers") ?: return emptyList()
        val channels = first.optJSONArray("channels") ?: return emptyList()
        val out = ArrayList<GlbAnimChannel>()
        for (i in 0 until channels.length()) {
            val ch = channels.getJSONObject(i)
            val target = ch.optJSONObject("target") ?: continue
            val nodeIdx = target.optInt("node", -1)
            val path = target.optString("path", "")
            val sampler = samplers.getJSONObject(ch.getInt("sampler"))
            val times = readFloatAccessor(binary, bufferViews, accessors, sampler.getInt("input"), 1)
            val comp = if (path == "rotation") 4 else 3
            val vals = runCatching { readFloatAccessor(binary, bufferViews, accessors, sampler.getInt("output"), comp) }.getOrNull() ?: continue
            out += GlbAnimChannel(nodeIdx, path, times, vals)
        }
        return out
    }

    private fun parseSkins(
        json: JSONObject,
        binary: ByteArray,
        bufferViews: JSONArray,
        accessors: JSONArray
    ): List<GlbSkin> {
        val skinsArr = json.optJSONArray("skins") ?: return emptyList()
        val out = ArrayList<GlbSkin>()
        for (i in 0 until skinsArr.length()) {
            val s = skinsArr.getJSONObject(i)
            val jointsArr = s.optJSONArray("joints") ?: continue
            val joints = IntArray(jointsArr.length()) { jointsArr.getInt(it) }
            val ibmIdx = s.optInt("inverseBindMatrices", -1)
            val ibm = if (ibmIdx >= 0) {
                runCatching { readFloatAccessor(binary, bufferViews, accessors, ibmIdx, 16) }.getOrDefault(FloatArray(0))
            } else FloatArray(0)
            out += GlbSkin(joints, ibm)
        }
        return out
    }

    private fun parseMaterial(materials: JSONArray?, index: Int, texIds: IntArray): GlbPbrMaterial {
        if (materials == null || index !in 0 until materials.length()) return GlbPbrMaterial()
        val material = materials.getJSONObject(index)
        val pbr = material.optJSONObject("pbrMetallicRoughness")
        val base = readColor(pbr?.optJSONArray("baseColorFactor"), floatArrayOf(1f, 1f, 1f, 1f))
        val emissive = readColor(material.optJSONArray("emissiveFactor"), floatArrayOf(0f, 0f, 0f))

        fun texId(obj: JSONObject?, key: String): Int {
            val idx = obj?.optJSONObject(key)?.optInt("index", -1) ?: -1
            return if (idx in texIds.indices) texIds[idx] else 0
        }

        return GlbPbrMaterial(
            baseColor = floatArrayOf(base[0], base[1], base[2]),
            metallic = (pbr?.optDouble("metallicFactor", 0.0) ?: 0.0).toFloat().coerceIn(0f, 1f),
            roughness = (pbr?.optDouble("roughnessFactor", 0.72) ?: 0.72).toFloat().coerceIn(0.06f, 1f),
            emissive = floatArrayOf(emissive[0], emissive[1], emissive[2]),
            alphaMode = material.optString("alphaMode", "OPAQUE"),
            alphaCutoff = material.optDouble("alphaCutoff", 0.5).toFloat(),
            baseColorTexId = texId(pbr, "baseColorTexture"),
            normalTexId = texId(material, "normalTexture"),
            metallicRoughnessTexId = texId(pbr, "metallicRoughnessTexture"),
            emissiveTexId = texId(material, "emissiveTexture")
        )
    }

    private fun quatToMatrix(x: Float, y: Float, z: Float, w: Float): FloatArray {
        val xx = x * x; val yy = y * y; val zz = z * z
        val xy = x * y; val xz = x * z; val yz = y * z
        val wx = w * x; val wy = w * y; val wz = w * z
        return floatArrayOf(
            1f - 2f * (yy + zz), 2f * (xy + wz), 2f * (xz - wy), 0f,
            2f * (xy - wz), 1f - 2f * (xx + zz), 2f * (yz + wx), 0f,
            2f * (xz + wy), 2f * (yz - wx), 1f - 2f * (xx + yy), 0f,
            0f, 0f, 0f, 1f
        )
    }

    private fun readColor(array: JSONArray?, fallback: FloatArray): FloatArray {
        if (array == null) return fallback
        return FloatArray(fallback.size) { i ->
            if (i < array.length()) array.optDouble(i, fallback[i].toDouble()).toFloat() else fallback[i]
        }
    }

    private fun readFloatAccessor(
        binary: ByteArray,
        views: JSONArray,
        accessors: JSONArray,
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
        views: JSONArray,
        accessors: JSONArray,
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
        "MAT4" -> 16
        else -> error("Unsupported glTF accessor type: $type")
    }

    private fun bytesPerComponent(type: Int): Int = when (type) {
        5120, 5121 -> 1
        5122, 5123 -> 2
        5125, 5126 -> 4
        else -> error("Unsupported glTF component type: $type")
    }
}
