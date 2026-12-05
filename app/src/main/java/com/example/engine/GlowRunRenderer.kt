package com.example.engine

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.GameWorld
import com.example.game.model.GraphicsConfig
import com.example.game.model.GraphicsPreset
import com.example.game.model.TimeOfDay
import com.example.game.model.WorldId
import com.example.game.world.ObstacleKind
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class GlowRunRenderer(
    private val appContext: Context,
    private val gameWorld: GameWorld,
    private val onFpsAndSnapshot: (Int) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile
    var graphicsConfig: GraphicsConfig = GraphicsConfig.forPreset(GraphicsPreset.HIGH)
        set(value) {
            field = value
            fbosDirty = true
        }

    private var fbosDirty = false
    private var screenW = 1280
    private var screenH = 720

    // Shaders
    private lateinit var shadowProg: ShaderProgram
    private lateinit var shadowInstProg: ShaderProgram
    private lateinit var pbrProg: ShaderProgram
    private lateinit var pbrInstProg: ShaderProgram
    private lateinit var skyProg: ShaderProgram
    private lateinit var particleProg: ShaderProgram
    private lateinit var blurProg: ShaderProgram
    private lateinit var compositeProg: ShaderProgram

    // Meshes
    private lateinit var boxMesh: Mesh
    private lateinit var boxInstMesh: Mesh
    private lateinit var sphereMesh: Mesh
    private lateinit var sphereInstMesh: Mesh
    private lateinit var cylinderMesh: Mesh
    private lateinit var cylinderInstMesh: Mesh
    private lateinit var coneMesh: Mesh
    private lateinit var coneInstMesh: Mesh
    private lateinit var torusMesh: Mesh
    private lateinit var trackMesh: Mesh
    private lateinit var ridgeInstMesh: Mesh
    private lateinit var quadMesh: Mesh
    private lateinit var particleQuadMesh: Mesh
    private lateinit var charRenderer: CharacterMeshRenderer

    // FBOs
    private var shadowFbo = 0
    private var shadowTex = 0
    private var shadowRes = 1024

    private var hdrFbo = 0
    private var hdrColorTex = 0
    private var hdrBrightTex = 0
    private var hdrDepthRb = 0
    private var hdrW = 0
    private var hdrH = 0
    private var useFloatFbo = false

    private val pingFbos = IntArray(2)
    private val pingTexs = IntArray(2)
    private var bloomW = 0
    private var bloomH = 0

    // Matrices & buffers
    private val viewMat = FloatArray(16)
    private val projMat = FloatArray(16)
    private val viewProjMat = FloatArray(16)
    private val viewNoTransMat = FloatArray(16)
    private val viewProjNoTransMat = FloatArray(16)
    private val lightViewMat = FloatArray(16)
    private val lightProjMat = FloatArray(16)
    private val lightSpaceMat = FloatArray(16)
    private val modelMat = FloatArray(16)

    // Instanced batch arrays (max 128 per batch * 20 floats)
    private val instPropsA = FloatArray(128 * 20)
    private val instPropsB = FloatArray(128 * 20)
    private val instRidges = FloatArray(64 * 20)
    private val instCollectibles = FloatArray(96 * 20)
    private val particleInstData = FloatArray(280 * 8) // posScale(4) + color(4)
    private var particleVbo = 0
    private var particleVao = 0

    // Point light uniform arrays
    private val lightPosArr = FloatArray(8 * 3)
    private val lightColArr = FloatArray(8 * 3)
    private val lightIntArr = FloatArray(8)

    // Timing & Auto Graphics
    private var lastFrameNs = System.nanoTime()
    private var fpsCounter = 0
    private var fpsAccum = 0f
    private var currentFps = 60
    private var snapshotTimer = 0f
    private var emaFrameMs = 16.6f
    private var autoScale = 0.88f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        val exts = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        useFloatFbo = exts.contains("EXT_color_buffer_float") || exts.contains("EXT_color_buffer_half_float")

        shadowProg = ShaderProgram(Shaders.SHADOW_VERT, Shaders.SHADOW_FRAG, "shadow")
        shadowInstProg = ShaderProgram(Shaders.SHADOW_INSTANCED_VERT, Shaders.SHADOW_FRAG, "shadow_inst")
        pbrProg = ShaderProgram(Shaders.PBR_VERT, Shaders.PBR_FRAG, "pbr")
        pbrInstProg = ShaderProgram(Shaders.PBR_INSTANCED_VERT, Shaders.PBR_FRAG, "pbr_inst")
        skyProg = ShaderProgram(Shaders.SKY_VERT, Shaders.SKY_FRAG, "sky")
        particleProg = ShaderProgram(Shaders.PARTICLE_VERT, Shaders.PARTICLE_FRAG, "particle")
        blurProg = ShaderProgram(Shaders.QUAD_VERT, Shaders.BLUR_FRAG, "blur")
        compositeProg = ShaderProgram(Shaders.QUAD_VERT, Shaders.COMPOSITE_FRAG, "composite")

        boxMesh = MeshBuilder.createBox(false)
        boxInstMesh = MeshBuilder.createBox(true)
        sphereMesh = MeshBuilder.createSphere(14, 20, false)
        sphereInstMesh = MeshBuilder.createSphere(10, 14, true)
        cylinderMesh = MeshBuilder.createCylinder(0.5f, 0.5f, 1f, 16, false)
        cylinderInstMesh = MeshBuilder.createCylinder(0.5f, 0.5f, 1f, 12, true)
        coneMesh = MeshBuilder.createCone(0.5f, 1f, 12, false)
        coneInstMesh = MeshBuilder.createCone(0.5f, 1f, 10, true)
        torusMesh = MeshBuilder.createTorus(0.45f, 0.12f, 22, 10)
        trackMesh = MeshBuilder.createContouredTrackSegment(GameWorld.TRACK_CHUNK_LEN)
        ridgeInstMesh = MeshBuilder.createTerrainRidge(true)
        quadMesh = MeshBuilder.createQuad()
        particleQuadMesh = MeshBuilder.createBillboardQuad()
        setupParticleVao()

        charRenderer = CharacterMeshRenderer(boxMesh, sphereMesh, cylinderMesh, coneMesh, torusMesh)
        val pipGlb = GlbAssetLoader.loadCompressedBase64Asset(appContext, "models/pip.glb.gz.b64")
        charRenderer.setPipGlbModel(pipGlb)
        lastFrameNs = System.nanoTime()
    }

    private fun setupParticleVao() {
        val vaos = IntArray(1)
        val vbos = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, vbos, 0)
        particleVao = vaos[0]
        val quadVbo = vbos[0]
        particleVbo = vbos[1]

        val quadVerts = floatArrayOf(
            -0.5f, -0.5f, 0f,
             0.5f, -0.5f, 0f,
             0.5f,  0.5f, 0f,
            -0.5f, -0.5f, 0f,
             0.5f,  0.5f, 0f,
            -0.5f,  0.5f, 0f
        )
        val qb = java.nio.ByteBuffer.allocateDirect(quadVerts.size * 4)
            .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().put(quadVerts)
        qb.position(0)

        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quadVerts.size * 4, qb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 4, GLES30.GL_FLOAT, false, 32, 0)
        GLES30.glVertexAttribDivisor(4, 1)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 4, GLES30.GL_FLOAT, false, 32, 16)
        GLES30.glVertexAttribDivisor(5, 1)
        GLES30.glBindVertexArray(0)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        autoScale = graphicsConfig.renderScale
        rebuildFbos()
    }

    private fun rebuildFbos() {
        releaseFbos()
        val cfg = graphicsConfig
        val scale = if (cfg.preset == GraphicsPreset.AUTO) autoScale else cfg.renderScale
        hdrW = (screenW * scale).toInt().coerceAtLeast(320)
        hdrH = (screenH * scale).toInt().coerceAtLeast(180)
        bloomW = (hdrW / 3).coerceAtLeast(160)
        bloomH = (hdrH / 3).coerceAtLeast(90)
        shadowRes = when (cfg.shadowQuality) {
            1 -> 512
            2 -> 1024
            3 -> 1536
            else -> 0
        }

        if (shadowRes > 0) {
            val fbos = IntArray(1); val texs = IntArray(1)
            GLES30.glGenFramebuffers(1, fbos, 0)
            GLES30.glGenTextures(1, texs, 0)
            shadowFbo = fbos[0]; shadowTex = texs[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, shadowRes, shadowRes, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowTex, 0)
            GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
            GLES30.glReadBuffer(GLES30.GL_NONE)
        }

        // HDR MRT Scene FBO
        val fboArr = IntArray(1); val texArr = IntArray(2); val rbArr = IntArray(1)
        GLES30.glGenFramebuffers(1, fboArr, 0)
        GLES30.glGenTextures(2, texArr, 0)
        GLES30.glGenRenderbuffers(1, rbArr, 0)
        hdrFbo = fboArr[0]; hdrColorTex = texArr[0]; hdrBrightTex = texArr[1]; hdrDepthRb = rbArr[0]

        val internalFmt = if (useFloatFbo) GLES30.GL_RGBA16F else GLES30.GL_RGBA8
        val pixType = if (useFloatFbo) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, hdrFbo)
        for (i in 0..1) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texArr[i])
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, hdrW, hdrH, 0, GLES30.GL_RGBA, pixType, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0 + i, GLES30.GL_TEXTURE_2D, texArr[i], 0)
        }
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, hdrDepthRb)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, hdrW, hdrH)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, hdrDepthRb)
        GLES30.glDrawBuffers(2, intArrayOf(GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_COLOR_ATTACHMENT1), 0)

        // Fallback check if RGBA16F incomplete
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE && useFloatFbo) {
            useFloatFbo = false
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            rebuildFbos()
            return
        }

        // Ping-Pong Bloom FBOs
        GLES30.glGenFramebuffers(2, pingFbos, 0)
        GLES30.glGenTextures(2, pingTexs, 0)
        for (i in 0..1) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, pingFbos[i])
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pingTexs[i])
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, bloomW, bloomH, 0, GLES30.GL_RGBA, pixType, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, pingTexs[i], 0)
        }

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        fbosDirty = false
    }

    private fun releaseFbos() {
        if (shadowFbo != 0) { GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0); shadowFbo = 0 }
        if (shadowTex != 0) { GLES30.glDeleteTextures(1, intArrayOf(shadowTex), 0); shadowTex = 0 }
        if (hdrFbo != 0) { GLES30.glDeleteFramebuffers(1, intArrayOf(hdrFbo), 0); hdrFbo = 0 }
        if (hdrColorTex != 0) { GLES30.glDeleteTextures(2, intArrayOf(hdrColorTex, hdrBrightTex), 0); hdrColorTex = 0 }
        if (hdrDepthRb != 0) { GLES30.glDeleteRenderbuffers(1, intArrayOf(hdrDepthRb), 0); hdrDepthRb = 0 }
        if (pingFbos[0] != 0) { GLES30.glDeleteFramebuffers(2, pingFbos, 0); pingFbos[0] = 0 }
        if (pingTexs[0] != 0) { GLES30.glDeleteTextures(2, pingTexs, 0); pingTexs[0] = 0 }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        val frameMs = dt * 1000f
        emaFrameMs = emaFrameMs * 0.92f + frameMs * 0.08f
        fpsCounter++
        fpsAccum += dt
        if (fpsAccum >= 0.5f) {
            currentFps = (fpsCounter / fpsAccum).toInt()
            fpsCounter = 0
            fpsAccum = 0f
            if (graphicsConfig.preset == GraphicsPreset.AUTO) {
                val targetMs = 1000f / graphicsConfig.fpsLimit.coerceAtLeast(30)
                if (emaFrameMs > targetMs * 1.18f && autoScale > 0.65f) {
                    autoScale = (autoScale - 0.06f).coerceAtLeast(0.65f)
                    fbosDirty = true
                } else if (emaFrameMs < targetMs * 0.80f && autoScale < 0.98f) {
                    autoScale = (autoScale + 0.04f).coerceAtMost(0.98f)
                    fbosDirty = true
                }
            }
        }
        if (fbosDirty) rebuildFbos()

        // Advance simulation
        gameWorld.step(dt)
        snapshotTimer += dt
        if (snapshotTimer >= 0.04f) {
            snapshotTimer = 0f
            onFpsAndSnapshot(currentFps)
        }

        // Compute dynamic lighting & time of day
        val w = gameWorld.world
        val tod = gameWorld.timeOfDay
        val cyclePhase = if (tod == TimeOfDay.AUTO_CYCLE) {
            (gameWorld.worldTime * 0.045f)
        } else {
            when (tod) {
                TimeOfDay.MORNING -> 0.4f
                TimeOfDay.NOON -> 1.3f
                TimeOfDay.SUNSET -> 2.3f
                TimeOfDay.NIGHT -> 3.6f
                else -> 1.0f
            }
        }
        val sunElev = (0.28f + 0.55f * sin(cyclePhase)).coerceAtLeast(0.14f)
        val nightFactor = (1f - ((sunElev - 0.14f) / 0.5f)).coerceIn(0f, 1f)
        val sunDir = floatArrayOf(0.42f * cos(cyclePhase * 0.5f), sunElev, 0.78f)
        val flash = gameWorld.lightningFlash
        val sunColor = floatArrayOf(
            (1.1f + (1f - sunElev) * 0.35f) * (1f - nightFactor * 0.45f) + flash * 1.6f,
            (0.95f - nightFactor * 0.25f) + flash * 1.7f,
            (0.82f + nightFactor * 0.35f) + flash * 2.1f
        )
        val ambientSky = floatArrayOf(
            w.skyHorizon[0] * (0.32f - nightFactor * 0.10f) + 0.055f,
            w.skyHorizon[1] * (0.32f - nightFactor * 0.10f) + 0.060f,
            w.skyHorizon[2] * (0.34f - nightFactor * 0.08f) + 0.085f
        )

        // Camera setup (cinematic 3rd-person or Hub orbit)
        val camX: Float
        val camY: Float
        val camZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        if (gameWorld.isHubPreview) {
            val orbit = gameWorld.worldTime * 0.45f
            camX = sin(orbit) * 3.1f
            camY = 1.65f
            camZ = gameWorld.playerZ + cos(orbit) * 3.4f
            lookX = 0f; lookY = 1.0f; lookZ = gameWorld.playerZ
        } else {
            val speedFovBoost = ((gameWorld.forwardSpeed - 16f) * 0.45f).coerceIn(0f, 12f)
            camX = gameWorld.playerX * 0.76f
            camY = gameWorld.playerY + 3.15f + (if (gameWorld.slideTimer > 0f) -0.4f else 0f)
            camZ = gameWorld.playerZ - 6.8f - speedFovBoost * 0.08f
            lookX = gameWorld.playerX * 0.85f
            lookY = gameWorld.playerY + 1.25f
            lookZ = gameWorld.playerZ + 12f
        }

        val fov = if (gameWorld.isHubPreview) 48f else (60f + ((gameWorld.forwardSpeed - 16f) * 0.55f).coerceIn(0f, 14f))
        Matrix.perspectiveM(projMat, 0, fov, screenW.toFloat() / screenH.toFloat(), 0.2f, 180f)
        Matrix.setLookAtM(viewMat, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(viewProjMat, 0, projMat, 0, viewMat, 0)

        System.arraycopy(viewMat, 0, viewNoTransMat, 0, 16)
        viewNoTransMat[12] = 0f; viewNoTransMat[13] = 0f; viewNoTransMat[14] = 0f
        Matrix.multiplyMM(viewProjNoTransMat, 0, projMat, 0, viewNoTransMat, 0)

        // Light Space Matrix for Shadow Mapping
        val focusZ = gameWorld.playerZ + 18f
        Matrix.setLookAtM(
            lightViewMat, 0,
            gameWorld.playerX + sunDir[0] * 32f, sunDir[1] * 36f, focusZ + sunDir[2] * 32f,
            gameWorld.playerX, 0f, focusZ,
            0f, 1f, 0f
        )
        Matrix.orthoM(lightProjMat, 0, -24f, 24f, -24f, 24f, 2f, 95f)
        Matrix.multiplyMM(lightSpaceMat, 0, lightProjMat, 0, lightViewMat, 0)

        // Prepare Instanced Batches (frustum-culled ahead/behind camera)
        val minZ = gameWorld.playerZ - 16f
        val maxZ = gameWorld.playerZ + 130f
        val (propACount, propBCount, ridgeCount) = buildSceneryBatches(w, minZ, maxZ)
        val collectibleCount = buildCollectibleBatch(minZ, maxZ)

        // PASS 1: SHADOW MAP PASS
        if (shadowRes > 0 && shadowFbo != 0) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glViewport(0, 0, shadowRes, shadowRes)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glCullFace(GLES30.GL_FRONT)

            shadowProg.use()
            shadowProg.setMat4("uLightSpaceMatrix", lightSpaceMat)
            charRenderer.drawPlayer(gameWorld, shadowProg, true)
            drawObstaclesAndActors(shadowProg, isShadow = true)
            if (gameWorld.boss.active) charRenderer.drawBoss(gameWorld.boss, shadowProg, true)

            if (propACount > 0 || propBCount > 0) {
                shadowInstProg.use()
                shadowInstProg.setMat4("uLightSpaceMatrix", lightSpaceMat)
                if (propACount > 0) boxInstMesh.drawInstanced(instPropsA, propACount)
                if (propBCount > 0) coneInstMesh.drawInstanced(instPropsB, propBCount)
            }
            GLES30.glCullFace(GLES30.GL_BACK)
        }

        // PASS 2: HDR + MRT MAIN SCENE PASS
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, hdrFbo)
        GLES30.glViewport(0, 0, hdrW, hdrH)
        GLES30.glClearColor(w.fogColor[0] * 0.78f, w.fogColor[1] * 0.78f, w.fogColor[2] * 0.78f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Bind shadow map on unit 0
        if (shadowRes > 0 && shadowTex != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
        }

        // Setup active dynamic point lights (plus glowing character/boss aura light)
        val numLights = gatherPointLights()

        // 2a. Render PBR Non-Instanced Geometry (Track, Player, Obstacles, Enemies, Boss, Projectiles)
        pbrProg.use()
        bindSceneLightingUniforms(pbrProg, w, camX, camY, camZ, sunDir, sunColor, ambientSky, numLights)

        // 3D Contoured Track Chunks
        for (cz in gameWorld.trackChunkZs) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, 0f, 0f, cz)
            pbrProg.setMat4("uModel", modelMat)
            pbrProg.setVec3("uAlbedo", w.trackColor)
            pbrProg.setFloat("uMetallic", w.metallic)
            pbrProg.setFloat("uRoughness", w.roughness)
            pbrProg.setVec3("uEmissive", w.accentGlow)
            pbrProg.setFloat("uEmissiveStrength", 0.78f)
            pbrProg.setInt("uMaterialMode", 1)
            pbrProg.setVec4("uColorTint", 1f, 1f, 1f, 1f)
            trackMesh.draw()
        }

        charRenderer.drawPlayer(gameWorld, pbrProg, false)
        drawObstaclesAndActors(pbrProg, isShadow = false)
        if (gameWorld.boss.active) {
            charRenderer.drawBoss(gameWorld.boss, pbrProg, false)
            // Boss sweeping laser beam visual!
            if (gameWorld.boss.activeAttack == 1 && gameWorld.boss.attackTimer < 1.3f) {
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, gameWorld.boss.x, 1.0f, gameWorld.boss.z - 18f)
                Matrix.scaleM(modelMat, 0, 0.55f, 0.55f, 36f)
                pbrProg.setMat4("uModel", modelMat)
                pbrProg.setVec3("uAlbedo", floatArrayOf(1f, 1f, 1f))
                pbrProg.setVec3("uEmissive", gameWorld.boss.type.glowColor)
                pbrProg.setFloat("uEmissiveStrength", 3.2f)
                pbrProg.setInt("uMaterialMode", 2)
                boxMesh.draw()
            }
        }

        // 2b. Render Instanced Scenery, Terrain Ridges & Collectibles
        pbrInstProg.use()
        bindSceneLightingUniforms(pbrInstProg, w, camX, camY, camZ, sunDir, sunColor, ambientSky, numLights)

        if (ridgeCount > 0) {
            pbrInstProg.setVec3("uAlbedo", w.groundColor)
            pbrInstProg.setFloat("uMetallic", 0.12f)
            pbrInstProg.setFloat("uRoughness", 0.78f)
            pbrInstProg.setVec3("uEmissive", w.accentGlow)
            pbrInstProg.setFloat("uEmissiveStrength", 0.08f)
            pbrInstProg.setInt("uMaterialMode", 3)
            ridgeInstMesh.drawInstanced(instRidges, ridgeCount)
        }
        if (propACount > 0) {
            pbrInstProg.setVec3("uAlbedo", floatArrayOf(0.85f, 0.88f, 0.96f))
            pbrInstProg.setFloat("uMetallic", w.metallic)
            pbrInstProg.setFloat("uRoughness", 0.35f)
            pbrInstProg.setVec3("uEmissive", w.accentGlow)
            pbrInstProg.setFloat("uEmissiveStrength", 0.34f)
            pbrInstProg.setInt("uMaterialMode", 0)
            boxInstMesh.drawInstanced(instPropsA, propACount)
        }
        if (propBCount > 0) {
            pbrInstProg.setVec3("uAlbedo", floatArrayOf(0.95f, 0.95f, 1f))
            pbrInstProg.setFloat("uMetallic", 0.45f)
            pbrInstProg.setFloat("uRoughness", 0.18f)
            pbrInstProg.setVec3("uEmissive", w.accentGlow)
            pbrInstProg.setFloat("uEmissiveStrength", 0.68f)
            pbrInstProg.setInt("uMaterialMode", 2)
            coneInstMesh.drawInstanced(instPropsB, propBCount)
        }
        if (collectibleCount > 0) {
            pbrInstProg.setVec3("uAlbedo", floatArrayOf(1f, 1f, 1f))
            pbrInstProg.setFloat("uMetallic", 0.85f)
            pbrInstProg.setFloat("uRoughness", 0.14f)
            pbrInstProg.setVec3("uEmissive", w.accentGlow)
            pbrInstProg.setFloat("uEmissiveStrength", 0.76f)
            pbrInstProg.setInt("uMaterialMode", 2)
            sphereInstMesh.drawInstanced(instCollectibles, collectibleCount)
        }

        // 2c. Sky Dome & Aurora
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glFrontFace(GLES30.GL_CW)
        skyProg.use()
        skyProg.setMat4("uViewProjNoTrans", viewProjNoTransMat)
        skyProg.setVec3("uSkyTop", w.skyTop)
        skyProg.setVec3("uSkyHorizon", w.skyHorizon)
        skyProg.setVec3("uSunDir", sunDir)
        skyProg.setVec3("uSunColor", sunColor)
        skyProg.setVec3("uAccentGlow", w.accentGlow)
        skyProg.setFloat("uTime", gameWorld.worldTime)
        skyProg.setFloat("uNightFactor", nightFactor)
        boxMesh.draw()
        GLES30.glFrontFace(GLES30.GL_CCW)
        GLES30.glDepthFunc(GLES30.GL_LESS)

        // 2d. Additive GPU Particles & Plasma Trails
        drawParticles(viewMat)

        // PASS 3: MULTI-PASS GAUSSIAN BLOOM
        var bloomSourceTex = hdrBrightTex
        if (graphicsConfig.bloom) {
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            blurProg.use()
            GLES30.glViewport(0, 0, bloomW, bloomH)
            var horizontal = true
            val passes = if (graphicsConfig.preset == GraphicsPreset.ULTRA || graphicsConfig.preset == GraphicsPreset.CINEMATIC) 6 else 4
            for (i in 0 until passes) {
                val targetFbo = pingFbos[if (horizontal) 0 else 1]
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, targetFbo)
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomSourceTex)
                blurProg.setInt("uImage", 0)
                blurProg.setVec2("uDirection", if (horizontal) 1f else 0f, if (horizontal) 0f else 1f)
                quadMesh.draw()
                bloomSourceTex = pingTexs[if (horizontal) 0 else 1]
                horizontal = !horizontal
            }
        }

        // PASS 4: FINAL COMPOSITE (GOD RAYS + MOTION BLUR + DOF + ACES TONE MAPPING)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, screenW, screenH)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)

        compositeProg.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, hdrColorTex)
        compositeProg.setInt("uSceneTex", 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomSourceTex)
        compositeProg.setInt("uBloomTex", 1)

        // Project Sun Direction to Screen UV for God Rays & Lens Flare
        val sunClip = FloatArray(4)
        Matrix.multiplyMV(sunClip, 0, viewProjNoTransMat, 0, floatArrayOf(sunDir[0], sunDir[1], sunDir[2], 1f), 0)
        val sunVisible = if (sunClip[3] > 0.01f) 1f else 0f
        val sunU = (sunClip[0] / sunClip[3].coerceAtLeast(0.01f)) * 0.5f + 0.5f
        val sunV = (sunClip[1] / sunClip[3].coerceAtLeast(0.01f)) * 0.5f + 0.5f
        compositeProg.setVec2("uSunScreenPos", sunU, sunV)
        compositeProg.setVec3("uSunColor", sunColor)
        compositeProg.setFloat("uSunVisible", sunVisible)

        val cfg = graphicsConfig
        compositeProg.setInt("uBloomEnabled", if (cfg.bloom) 1 else 0)
        compositeProg.setInt("uGodRaysEnabled", if (cfg.godRays) 1 else 0)
        compositeProg.setInt("uMotionBlurEnabled", if (cfg.motionBlur) 1 else 0)
        compositeProg.setInt("uDofEnabled", if (cfg.depthOfField) 1 else 0)
        compositeProg.setFloat("uSpeedFactor", ((gameWorld.forwardSpeed - 16f) / 14f).coerceIn(0f, 1f))
        compositeProg.setFloat("uHitFlash", gameWorld.hitFlash)
        compositeProg.setFloat("uExposure", 0.91f)
        quadMesh.draw()
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun bindSceneLightingUniforms(
        prog: ShaderProgram,
        w: WorldId,
        camX: Float, camY: Float, camZ: Float,
        sunDir: FloatArray,
        sunColor: FloatArray,
        ambientSky: FloatArray,
        numLights: Int
    ) {
        prog.setMat4("uViewProj", viewProjMat)
        prog.setMat4("uLightSpaceMatrix", lightSpaceMat)
        prog.setVec3("uCameraPos", camX, camY, camZ)
        prog.setVec3("uSunDir", sunDir)
        prog.setVec3("uSunColor", sunColor)
        prog.setVec3("uAmbientSky", ambientSky)
        prog.setVec3("uFogColor", w.fogColor)
        prog.setFloat("uFogDensity", 0.0058f)
        prog.setVec3("uSkyHorizon", w.skyHorizon)
        prog.setVec3("uSkyTop", w.skyTop)
        prog.setFloat("uTime", gameWorld.worldTime)
        prog.setInt("uShadowMap", 0)
        prog.setInt("uShadowsEnabled", if (shadowRes > 0) 1 else 0)
        prog.setInt("uReflectionsEnabled", if (graphicsConfig.reflections) 1 else 0)
        prog.setInt("uVolumetricEnabled", if (graphicsConfig.volumetricEffects) 1 else 0)
        prog.setInt("uNumPointLights", numLights)
        if (numLights > 0) {
            prog.setVec3Array("uLightPos", numLights, lightPosArr)
            prog.setVec3Array("uLightColor", numLights, lightColArr)
            prog.setFloatArray("uLightIntensity", numLights, lightIntArr)
        }
    }

    private fun gatherPointLights(): Int {
        val maxLights = graphicsConfig.maxDynamicLights.coerceIn(1, 8)
        var count = 0
        // Player subtle weapon/aura light
        val wc = gameWorld.currentWeapon.color
        lightPosArr[0] = gameWorld.playerX; lightPosArr[1] = gameWorld.playerY + 1.4f; lightPosArr[2] = gameWorld.playerZ + 1.0f
        lightColArr[0] = wc[0]; lightColArr[1] = wc[1]; lightColArr[2] = wc[2]
        lightIntArr[0] = 2.2f
        count++

        for (l in gameWorld.pointLights) {
            if (!l.active || count >= maxLights) continue
            lightPosArr[count * 3] = l.x
            lightPosArr[count * 3 + 1] = l.y
            lightPosArr[count * 3 + 2] = l.z
            lightColArr[count * 3] = l.r
            lightColArr[count * 3 + 1] = l.g
            lightColArr[count * 3 + 2] = l.b
            lightIntArr[count] = l.intensity
            count++
        }
        return count
    }

    private fun drawObstaclesAndActors(shader: ShaderProgram, isShadow: Boolean) {
        val minZ = gameWorld.playerZ - 14f
        val maxZ = gameWorld.playerZ + 125f

        for (obs in gameWorld.obstacles) {
            if (!obs.active || obs.z < minZ || obs.z > maxZ) continue
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, obs.x, obs.y + obs.height * 0.5f, obs.z)
            if (obs.kind == ObstacleKind.RAMP) Matrix.rotateM(modelMat, 0, -18f, 1f, 0f, 0f)
            if (obs.kind == ObstacleKind.GRAPPLE_ANCHOR) Matrix.rotateM(modelMat, 0, gameWorld.worldTime * 120f, 0f, 0f, 1f)
            Matrix.scaleM(modelMat, 0, obs.width, obs.height, obs.depth)
            shader.setMat4("uModel", modelMat)
            if (!isShadow) {
                val (albedo, emissive, str) = when (obs.kind) {
                    ObstacleKind.LOW_BARRIER, ObstacleKind.MOVING_BLOCK ->
                        Triple(floatArrayOf(0.85f, 0.24f, 0.28f), floatArrayOf(1f, 0.3f, 0.2f), 0.7f)
                    ObstacleKind.HIGH_BEAM, ObstacleKind.LASER_GATE ->
                        Triple(floatArrayOf(1f, 0.2f, 0.5f), floatArrayOf(1f, 0.15f, 0.45f), 2.1f)
                    ObstacleKind.FLOOR_TRAP ->
                        Triple(floatArrayOf(0.95f, 0.4f, 0.1f), floatArrayOf(1f, 0.35f, 0.05f), 1.8f)
                    ObstacleKind.RAMP, ObstacleKind.MOVING_PLATFORM, ObstacleKind.WALL_RUN_PANEL, ObstacleKind.ZIPLINE_RAIL, ObstacleKind.GRAPPLE_ANCHOR ->
                        Triple(floatArrayOf(0.2f, 0.88f, 1f), floatArrayOf(0.0f, 0.95f, 1f), 1.4f)
                    ObstacleKind.FALLING_ROCK ->
                        Triple(floatArrayOf(0.55f, 0.28f, 0.20f), floatArrayOf(1f, 0.42f, 0.10f), 1.1f)
                }
                shader.setVec3("uAlbedo", albedo)
                shader.setFloat("uMetallic", 0.55f)
                shader.setFloat("uRoughness", 0.25f)
                shader.setVec3("uEmissive", emissive)
                shader.setFloat("uEmissiveStrength", str)
                shader.setInt("uMaterialMode", 2)
                shader.setVec4("uColorTint", 1f, 1f, 1f, 1f)
            }
            when (obs.kind) {
                ObstacleKind.GRAPPLE_ANCHOR -> torusMesh.draw()
                ObstacleKind.FALLING_ROCK -> sphereMesh.draw()
                else -> boxMesh.draw()
            }
        }

        for (e in gameWorld.enemies) {
            if (!e.active || e.z < minZ || e.z > maxZ) continue
            charRenderer.drawEnemy(e, shader, isShadow)
        }

        if (!isShadow) {
            for (p in gameWorld.projectiles) {
                if (!p.active || p.z < minZ || p.z > maxZ) continue
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, p.x, p.y, p.z)
                val zLen = if (p.isBeam) 3.4f else 1.15f
                Matrix.scaleM(modelMat, 0, p.radius, p.radius, zLen)
                shader.setMat4("uModel", modelMat)
                shader.setVec3("uAlbedo", floatArrayOf(1f, 1f, 1f))
                shader.setFloat("uMetallic", 0.1f)
                shader.setFloat("uRoughness", 0.1f)
                shader.setVec3("uEmissive", floatArrayOf(p.r, p.g, p.b))
                shader.setFloat("uEmissiveStrength", 3.4f)
                shader.setInt("uMaterialMode", 2)
                shader.setVec4("uColorTint", 1f, 1f, 1f, 1f)
                sphereMesh.draw()
            }
        }
    }

    private fun buildSceneryBatches(w: WorldId, minZ: Float, maxZ: Float): Triple<Int, Int, Int> {
        var countA = 0
        var countB = 0
        var countR = 0
        val tmp = FloatArray(16)

        // Terrain ridges along both sides of track
        for (cz in gameWorld.trackChunkZs) {
            if (cz < minZ - 20f || cz > maxZ + 20f) continue
            for (side in floatArrayOf(-1f, 1f)) {
                if (countR >= 64) break
                Matrix.setIdentityM(tmp, 0)
                Matrix.translateM(tmp, 0, side * 14.5f, -1.2f, cz)
                Matrix.scaleM(tmp, 0, 9.5f, 5.5f + (if (w == WorldId.CRYSTAL_CAVE || w == WorldId.VOLCANIC_WORLD) 3.5f else 0f), 13.0f)
                System.arraycopy(tmp, 0, instRidges, countR * 20, 16)
                instRidges[countR * 20 + 16] = 1f
                instRidges[countR * 20 + 17] = 1f
                instRidges[countR * 20 + 18] = 1f
                instRidges[countR * 20 + 19] = 1f
                countR++
            }
        }

        // Stylized World Props (Buildings, Trees, Crystals, Obelisks, Ice Spires)
        for (prop in gameWorld.sceneryProps) {
            if (!prop.active || prop.z < minZ || prop.z > maxZ) continue
            Matrix.setIdentityM(tmp, 0)
            Matrix.translateM(tmp, 0, prop.x, prop.y + prop.sy * 0.5f, prop.z)
            Matrix.rotateM(tmp, 0, Math.toDegrees(prop.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.scaleM(tmp, 0, prop.sx, prop.sy, prop.sz)
            val useCone = (prop.kind == 1) || w == WorldId.CRYSTAL_CAVE || w == WorldId.FROZEN_KINGDOM || w == WorldId.VOLCANIC_WORLD
            if (!useCone && countA < 128) {
                System.arraycopy(tmp, 0, instPropsA, countA * 20, 16)
                instPropsA[countA * 20 + 16] = 0.75f + prop.r * 0.3f
                instPropsA[countA * 20 + 17] = 0.75f + prop.g * 0.3f
                instPropsA[countA * 20 + 18] = 0.75f + prop.b * 0.3f
                instPropsA[countA * 20 + 19] = 1f
                countA++
            } else if (countB < 128) {
                System.arraycopy(tmp, 0, instPropsB, countB * 20, 16)
                instPropsB[countB * 20 + 16] = prop.r
                instPropsB[countB * 20 + 17] = prop.g
                instPropsB[countB * 20 + 18] = prop.b
                instPropsB[countB * 20 + 19] = 1f
                countB++
            }
        }
        return Triple(countA, countB, countR)
    }

    private fun buildCollectibleBatch(minZ: Float, maxZ: Float): Int {
        var count = 0
        val tmp = FloatArray(16)
        for (c in gameWorld.collectibles) {
            if (!c.active || c.z < minZ || c.z > maxZ || count >= 96) continue
            val bobY = c.y + sin(c.bobPhase) * 0.16f
            Matrix.setIdentityM(tmp, 0)
            Matrix.translateM(tmp, 0, c.x, bobY, c.z)
            Matrix.rotateM(tmp, 0, Math.toDegrees(c.spin.toDouble()).toFloat(), 0f, 1f, 0f)
            val s = if (c.type.isRecovery || c.type.name.contains("CORE")) 0.68f else 0.50f
            Matrix.scaleM(tmp, 0, s, s, s)
            System.arraycopy(tmp, 0, instCollectibles, count * 20, 16)
            instCollectibles[count * 20 + 16] = c.type.color[0]
            instCollectibles[count * 20 + 17] = c.type.color[1]
            instCollectibles[count * 20 + 18] = c.type.color[2]
            instCollectibles[count * 20 + 19] = 1f
            count++
        }
        return count
    }

    private fun drawParticles(view: FloatArray) {
        val density = graphicsConfig.particleDensity
        var count = 0
        val maxParticles = (280 * density).toInt().coerceIn(30, 280)
        for (p in gameWorld.particles) {
            if (!p.active || count >= maxParticles) continue
            val idx = count * 8
            particleInstData[idx] = p.x
            particleInstData[idx + 1] = p.y
            particleInstData[idx + 2] = p.z
            particleInstData[idx + 3] = p.size
            particleInstData[idx + 4] = p.r
            particleInstData[idx + 5] = p.g
            particleInstData[idx + 6] = p.b
            particleInstData[idx + 7] = p.a
            count++
        }
        if (count == 0) return

        val pb = java.nio.ByteBuffer.allocateDirect(count * 32)
            .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
            .put(particleInstData, 0, count * 8)
        pb.position(0)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)

        particleProg.use()
        particleProg.setMat4("uViewProj", viewProjMat)
        // Camera right & up vectors from view matrix rows
        particleProg.setVec3("uCamRight", view[0], view[4], view[8])
        particleProg.setVec3("uCamUp", view[1], view[5], view[9])

        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, count * 32, pb, GLES30.GL_STREAM_DRAW)
        GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLES, 0, 6, count)
        GLES30.glBindVertexArray(0)

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }
}
