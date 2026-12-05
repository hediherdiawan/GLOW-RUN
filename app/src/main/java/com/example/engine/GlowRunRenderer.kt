package com.example.engine

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.GameWorld
import com.example.game.model.ArenaStyle
import com.example.game.model.CodexCategory
import com.example.game.model.GraphicsConfig
import com.example.game.model.GraphicsPreset
import com.example.game.model.TimeOfDay
import com.example.game.model.WorldId
import com.example.game.world.TrackSegmentKind
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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
    private lateinit var capsuleMesh: Mesh
    private lateinit var cylinderMesh: Mesh
    private lateinit var cylinderInstMesh: Mesh
    private lateinit var coneMesh: Mesh
    private lateinit var coneInstMesh: Mesh
    private lateinit var torusMesh: Mesh
    private lateinit var wingMesh: Mesh
    private lateinit var gearMesh: Mesh
    private lateinit var hoverbikeBodyMesh: Mesh
    private lateinit var pedestalMesh: Mesh
    private lateinit var muzzleStarMesh: Mesh
    private lateinit var crystalClusterMesh: Mesh
    private lateinit var dynamicTrackMesh: DynamicTrackMesh
    private lateinit var ridgeInstMesh: Mesh
    private lateinit var quadMesh: Mesh
    private lateinit var charRenderer: CharacterMeshRenderer
    private lateinit var bossAndEnemyRenderer: BossAndEnemyRenderer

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
    private val frameMat = FloatArray(16)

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
        capsuleMesh = MeshBuilder.createCapsule(6, 18)
        cylinderMesh = MeshBuilder.createCylinder(0.5f, 0.5f, 1f, 16, false)
        cylinderInstMesh = MeshBuilder.createCylinder(0.5f, 0.5f, 1f, 12, true)
        coneMesh = MeshBuilder.createCone(0.5f, 1f, 12, false)
        coneInstMesh = MeshBuilder.createCone(0.5f, 1f, 10, true)
        torusMesh = MeshBuilder.createTorus(0.45f, 0.12f, 22, 10)
        wingMesh = MeshBuilder.createWingBladeMesh()
        gearMesh = MeshBuilder.createGearBladeMesh()
        hoverbikeBodyMesh = MeshBuilder.createHoverbikeBodyMesh()
        pedestalMesh = MeshBuilder.createPedestalMesh()
        muzzleStarMesh = MeshBuilder.createMuzzleStarMesh()
        crystalClusterMesh = MeshBuilder.createCrystalClusterMesh()
        dynamicTrackMesh = DynamicTrackMesh().also { it.initGl() }
        ridgeInstMesh = MeshBuilder.createTerrainRidge(true)
        quadMesh = MeshBuilder.createQuad()
        setupParticleVao()

        charRenderer = CharacterMeshRenderer(
            boxMesh = boxMesh,
            sphereMesh = sphereMesh,
            capsuleMesh = capsuleMesh,
            cylinderMesh = cylinderMesh,
            coneMesh = coneMesh,
            torusMesh = torusMesh,
            wingMesh = wingMesh,
            hoverbikeBodyMesh = hoverbikeBodyMesh,
            muzzleStarMesh = muzzleStarMesh,
            crystalClusterMesh = crystalClusterMesh
        )
        bossAndEnemyRenderer = BossAndEnemyRenderer(
            boxMesh, sphereMesh, capsuleMesh, cylinderMesh, coneMesh, torusMesh, wingMesh, gearMesh
        )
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

        // Dynamic lighting & time of day
        val w = gameWorld.world
        val tod = gameWorld.timeOfDay
        val cyclePhase = if (tod == TimeOfDay.AUTO_CYCLE) {
            gameWorld.worldTime * 0.045f
        } else {
            when (tod) {
                TimeOfDay.MORNING -> 0.4f
                TimeOfDay.NOON -> 1.3f
                TimeOfDay.SUNSET -> 2.3f
                TimeOfDay.NIGHT -> 3.6f
                TimeOfDay.AUTO_CYCLE -> 1.0f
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
            w.skyHorizon[0] * (0.34f - nightFactor * 0.10f) + 0.065f,
            w.skyHorizon[1] * (0.34f - nightFactor * 0.10f) + 0.070f,
            w.skyHorizon[2] * (0.36f - nightFactor * 0.08f) + 0.095f
        )

        // Update Dynamic 3D Spline Track Geometry
        val lodDist = graphicsConfig.lodDistance.coerceIn(70f, 170f)
        dynamicTrackMesh.updateForPlayer(gameWorld.trackSpline, gameWorld.playerZ, lodDist)

        // Camera setup following 3D spline tangent, bank, Hoverbike sprint & interactive Codex orbit
        var camX: Float
        var camY: Float
        var camZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        var camUpX = 0f
        var camUpY = 1f
        var camUpZ = 0f

        val splineFrame = gameWorld.trackSpline.sample(gameWorld.playerZ, gameWorld.activeBranchIndex)
        if (gameWorld.isCodexPreview) {
            val baseDist = when (gameWorld.codexCategory) {
                CodexCategory.BOSSES -> 7.2f
                CodexCategory.ENEMIES -> 4.3f * gameWorld.codexEnemy.scale.coerceAtLeast(1f)
                CodexCategory.VEHICLES_PETS -> if (gameWorld.codexShowHoverbike) 4.2f else 3.6f
                CodexCategory.HEROES -> 3.6f
            }
            val orbitDist = baseDist / gameWorld.codexZoom.coerceIn(0.55f, 2.2f)
            val targetH = when (gameWorld.codexCategory) {
                CodexCategory.BOSSES -> 1.85f
                CodexCategory.ENEMIES -> 1.0f
                CodexCategory.VEHICLES_PETS -> 0.85f
                CodexCategory.HEROES -> 0.95f
            }
            val cp = cos(gameWorld.codexPitch)
            val sp = sin(gameWorld.codexPitch)
            camX = sin(gameWorld.codexYaw) * cp * orbitDist
            camY = targetH + sp * orbitDist
            camZ = cos(gameWorld.codexYaw) * cp * orbitDist
            lookX = 0f
            lookY = targetH
            lookZ = 0f
        } else if (gameWorld.isHubPreview) {
            val orbit = gameWorld.worldTime * 0.45f
            camX = splineFrame.x + sin(orbit) * 3.1f
            camY = splineFrame.y + 1.65f
            camZ = splineFrame.z + cos(orbit) * 3.4f
            lookX = splineFrame.x
            lookY = splineFrame.y + 1.0f
            lookZ = splineFrame.z
        } else {
            val speedFovBoost = ((gameWorld.forwardSpeed - 16f) * 0.45f).coerceIn(0f, 12f)
            val bossIntroActive = gameWorld.boss.active && gameWorld.boss.introTimer > 0f
            val bikeCamExtra = if (gameWorld.hoverbikeTimer > 0f) 1.25f else 0f
            val camBack = (if (bossIntroActive) 9.4f else 6.8f + bikeCamExtra) + speedFovBoost * 0.08f
            val camHeight = (if (bossIntroActive) 4.45f else 3.15f + (if (gameWorld.hoverbikeTimer > 0f) 0.35f else 0f)) +
                (if (gameWorld.slideTimer > 0f && gameWorld.hoverbikeTimer <= 0f) -0.35f else 0f)
            val lateralCam = gameWorld.playerX * 0.74f

            camX = splineFrame.x + splineFrame.rightX * lateralCam + splineFrame.upX * (gameWorld.playerY + camHeight) - splineFrame.fwdX * camBack
            camY = splineFrame.y + splineFrame.rightY * lateralCam + splineFrame.upY * (gameWorld.playerY + camHeight) - splineFrame.fwdY * camBack
            camZ = splineFrame.z + splineFrame.rightZ * lateralCam + splineFrame.upZ * (gameWorld.playerY + camHeight) - splineFrame.fwdZ * camBack

            val lookAheadDist = if (bossIntroActive) 24f else 14f
            val lookF = gameWorld.trackSpline.sample(gameWorld.playerZ + lookAheadDist, gameWorld.activeBranchIndex)
            val lookLateral = gameWorld.playerX * 0.85f
            val lookHeight = if (bossIntroActive) gameWorld.playerY + 2.8f else gameWorld.playerY + 1.25f
            lookX = lookF.x + lookF.rightX * lookLateral + lookF.upX * lookHeight
            lookY = lookF.y + lookF.rightY * lookLateral + lookF.upY * lookHeight
            lookZ = lookF.z + lookF.rightZ * lookLateral + lookF.upZ * lookHeight

            val blendUpX = splineFrame.upX * 0.42f
            val blendUpY = splineFrame.upY * 0.42f + 0.58f
            val blendUpZ = splineFrame.upZ * 0.42f
            val uLen = sqrt(blendUpX * blendUpX + blendUpY * blendUpY + blendUpZ * blendUpZ).coerceAtLeast(0.001f)
            camUpX = blendUpX / uLen
            camUpY = blendUpY / uLen
            camUpZ = blendUpZ / uLen

            if (gameWorld.cameraShake > 0.01f) {
                val amp = gameWorld.cameraShake * 0.26f
                camX += sin(gameWorld.worldTime * 48f) * amp
                camY += cos(gameWorld.worldTime * 61f) * amp * 0.7f
            }
        }

        val fov = when {
            gameWorld.isCodexPreview -> 46f
            gameWorld.isHubPreview -> 48f
            else -> 60f + ((gameWorld.forwardSpeed - 16f) * 0.55f).coerceIn(0f, 15f) + (if (gameWorld.hoverbikeTimer > 0f) 4f else 0f)
        }
        Matrix.perspectiveM(projMat, 0, fov, screenW.toFloat() / screenH.toFloat(), 0.2f, 220f)
        Matrix.setLookAtM(viewMat, 0, camX, camY, camZ, lookX, lookY, lookZ, camUpX, camUpY, camUpZ)
        Matrix.multiplyMM(viewProjMat, 0, projMat, 0, viewMat, 0)

        System.arraycopy(viewMat, 0, viewNoTransMat, 0, 16)
        viewNoTransMat[12] = 0f; viewNoTransMat[13] = 0f; viewNoTransMat[14] = 0f
        Matrix.multiplyMM(viewProjNoTransMat, 0, projMat, 0, viewNoTransMat, 0)

        // Light Space Matrix centered around Codex stage OR spline ahead of player
        val focusWp = if (gameWorld.isCodexPreview) {
            floatArrayOf(0f, 1.2f, 0f)
        } else {
            gameWorld.trackSpline.toWorldPos(gameWorld.playerZ + 18f, gameWorld.playerX, gameWorld.playerY, gameWorld.activeBranchIndex)
        }
        Matrix.setLookAtM(
            lightViewMat, 0,
            focusWp[0] + sunDir[0] * 34f, focusWp[1] + sunDir[1] * 38f, focusWp[2] + sunDir[2] * 34f,
            focusWp[0], focusWp[1], focusWp[2],
            0f, 1f, 0f
        )
        Matrix.orthoM(lightProjMat, 0, -28f, 28f, -28f, 28f, 2f, 105f)
        Matrix.multiplyMM(lightSpaceMat, 0, lightProjMat, 0, lightViewMat, 0)

        val minZ = gameWorld.playerZ - 16f
        val maxZ = gameWorld.playerZ + lodDist
        val (propACount, propBCount, ridgeCount) = if (gameWorld.isCodexPreview) Triple(0, 0, 0) else buildSceneryBatches(w, minZ, maxZ)
        val collectibleCount = if (gameWorld.isCodexPreview) 0 else buildCollectibleBatch(minZ, maxZ)

        // PASS 1: SHADOW MAP PASS
        if (shadowRes > 0 && shadowFbo != 0) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glViewport(0, 0, shadowRes, shadowRes)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glCullFace(GLES30.GL_FRONT)

            shadowProg.use()
            shadowProg.setMat4("uLightSpaceMatrix", lightSpaceMat)
            if (gameWorld.isCodexPreview) {
                drawCodexStage(shadowProg, isShadow = true, w = w)
            } else {
                charRenderer.drawPlayer(gameWorld, shadowProg, true)
                drawObstaclesAndActors(shadowProg, isShadow = true, maxS = maxZ)
                if (gameWorld.boss.active) {
                    bossAndEnemyRenderer.drawBoss(gameWorld.boss, gameWorld.trackSpline, shadowProg, true)
                }

                if (propACount > 0 || propBCount > 0) {
                    shadowInstProg.use()
                    shadowInstProg.setMat4("uLightSpaceMatrix", lightSpaceMat)
                    if (propACount > 0) boxInstMesh.drawInstanced(instPropsA, propACount)
                    if (propBCount > 0) coneInstMesh.drawInstanced(instPropsB, propBCount)
                }
            }
            GLES30.glCullFace(GLES30.GL_BACK)
        }

        // PASS 2: HDR + MRT MAIN SCENE PASS
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, hdrFbo)
        GLES30.glViewport(0, 0, hdrW, hdrH)
        GLES30.glClearColor(w.fogColor[0] * 0.78f, w.fogColor[1] * 0.78f, w.fogColor[2] * 0.78f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        if (shadowRes > 0 && shadowTex != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
        }

        val numLights = gatherPointLights()

        // 2a. Render PBR Non-Instanced Geometry
        pbrProg.use()
        bindSceneLightingUniforms(pbrProg, w, camX, camY, camZ, sunDir, sunColor, ambientSky, numLights)
        pbrProg.setInt("uHasAlbedoMap", 0)
        pbrProg.setInt("uHasNormalMap", 0)

        if (gameWorld.isCodexPreview) {
            drawCodexStage(pbrProg, isShadow = false, w = w)
        } else {
            // Dynamic 3D Spline Track Mesh (already in world coordinates)
            Matrix.setIdentityM(modelMat, 0)
            pbrProg.setMat4("uModel", modelMat)
            pbrProg.setVec3("uAlbedo", w.trackColor)
            pbrProg.setFloat("uMetallic", w.metallic)
            pbrProg.setFloat("uRoughness", w.roughness)
            pbrProg.setVec3("uEmissive", w.accentGlow)
            pbrProg.setFloat("uEmissiveStrength", 0.74f)
            pbrProg.setInt("uMaterialMode", 1)
            pbrProg.setVec4("uColorTint", 1f, 1f, 1f, 1f)
            dynamicTrackMesh.draw()

            if (gameWorld.isHubPreview) {
                drawHubPedestal(pbrProg, w)
            }

            // Track Support Pylons (Elevated Bridges / Spirals) & Dedicated Arena Landmarks
            drawTrackSupportsAndArenaLandmarks(pbrProg, w, minZ, maxZ)

            charRenderer.drawPlayer(gameWorld, pbrProg, false)
            drawObstaclesAndActors(pbrProg, isShadow = false, maxS = maxZ)
            if (gameWorld.boss.active) {
                bossAndEnemyRenderer.drawBoss(gameWorld.boss, gameWorld.trackSpline, pbrProg, false)
            }

            // 2b. Render Instanced Scenery, Terrain Ridges & Collectibles
            pbrInstProg.use()
            bindSceneLightingUniforms(pbrInstProg, w, camX, camY, camZ, sunDir, sunColor, ambientSky, numLights)
            pbrInstProg.setInt("uHasAlbedoMap", 0)
            pbrInstProg.setInt("uHasNormalMap", 0)

            if (ridgeCount > 0) {
                pbrInstProg.setVec3("uAlbedo", w.groundColor)
                pbrInstProg.setFloat("uMetallic", 0.14f)
                pbrInstProg.setFloat("uRoughness", 0.78f)
                pbrInstProg.setVec3("uEmissive", w.accentGlow)
                pbrInstProg.setFloat("uEmissiveStrength", 0.08f)
                pbrInstProg.setInt("uMaterialMode", 3)
                ridgeInstMesh.drawInstanced(instRidges, ridgeCount)
            }
            if (propACount > 0) {
                pbrInstProg.setVec3("uAlbedo", floatArrayOf(0.84f, 0.87f, 0.94f))
                pbrInstProg.setFloat("uMetallic", w.metallic)
                pbrInstProg.setFloat("uRoughness", 0.34f)
                pbrInstProg.setVec3("uEmissive", w.accentGlow)
                pbrInstProg.setFloat("uEmissiveStrength", 0.32f)
                pbrInstProg.setInt("uMaterialMode", 0)
                boxInstMesh.drawInstanced(instPropsA, propACount)
            }
            if (propBCount > 0) {
                pbrInstProg.setVec3("uAlbedo", floatArrayOf(0.95f, 0.95f, 1f))
                pbrInstProg.setFloat("uMetallic", 0.45f)
                pbrInstProg.setFloat("uRoughness", 0.18f)
                pbrInstProg.setVec3("uEmissive", w.accentGlow)
                pbrInstProg.setFloat("uEmissiveStrength", 0.64f)
                pbrInstProg.setInt("uMaterialMode", 2)
                coneInstMesh.drawInstanced(instPropsB, propBCount)
            }
            if (collectibleCount > 0) {
                pbrInstProg.setVec3("uAlbedo", floatArrayOf(1f, 1f, 1f))
                pbrInstProg.setFloat("uMetallic", 0.85f)
                pbrInstProg.setFloat("uRoughness", 0.14f)
                pbrInstProg.setVec3("uEmissive", w.accentGlow)
                pbrInstProg.setFloat("uEmissiveStrength", 0.74f)
                pbrInstProg.setInt("uMaterialMode", 2)
                sphereInstMesh.drawInstanced(instCollectibles, collectibleCount)
            }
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

        // PASS 4: FINAL COMPOSITE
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
        prog.setFloat("uFogDensity", 0.0052f)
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
        val wc = if (gameWorld.isCodexPreview) {
            when (gameWorld.codexCategory) {
                CodexCategory.HEROES -> gameWorld.currentWeapon.color
                CodexCategory.VEHICLES_PETS -> if (gameWorld.codexShowHoverbike) gameWorld.currentWeapon.color else gameWorld.codexPet.glowColor
                CodexCategory.ENEMIES -> gameWorld.codexEnemy.accentColor
                CodexCategory.BOSSES -> gameWorld.codexBoss.glowColor
            }
        } else gameWorld.currentWeapon.color

        val pPos = if (gameWorld.isCodexPreview) {
            floatArrayOf(0f, 1.5f, 1.4f)
        } else {
            gameWorld.trackSpline.toWorldPos(
                gameWorld.playerZ + 1.0f, gameWorld.playerX, gameWorld.playerY + 1.4f, gameWorld.activeBranchIndex
            )
        }
        lightPosArr[0] = pPos[0]; lightPosArr[1] = pPos[1]; lightPosArr[2] = pPos[2]
        lightColArr[0] = wc[0]; lightColArr[1] = wc[1]; lightColArr[2] = wc[2]
        lightIntArr[0] = if (gameWorld.muzzleFlashTimer > 0f) 5.2f else 2.2f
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

    private fun drawHubPedestal(shader: ShaderProgram, w: WorldId) {
        val f = gameWorld.trackSpline.sample(gameWorld.playerZ, gameWorld.activeBranchIndex)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, f.x, f.y - 0.02f, f.z)
        shader.setMat4("uModel", modelMat)
        shader.setVec3("uAlbedo", floatArrayOf(0.16f, 0.20f, 0.28f))
        shader.setFloat("uMetallic", 0.85f)
        shader.setFloat("uRoughness", 0.22f)
        shader.setVec3("uEmissive", w.accentGlow)
        shader.setFloat("uEmissiveStrength", 0.65f)
        shader.setInt("uMaterialMode", 0)
        shader.setVec4("uColorTint", 1f, 1f, 1f, 1f)
        shader.setInt("uHasAlbedoMap", 0)
        shader.setInt("uHasNormalMap", 0)
        pedestalMesh.draw()
    }

    private fun drawCodexStage(shader: ShaderProgram, isShadow: Boolean, w: WorldId) {
        val accent = when (gameWorld.codexCategory) {
            CodexCategory.HEROES -> gameWorld.currentWeapon.color
            CodexCategory.VEHICLES_PETS -> if (gameWorld.codexShowHoverbike) floatArrayOf(0f, 0.96f, 1f) else gameWorld.codexPet.glowColor
            CodexCategory.ENEMIES -> gameWorld.codexEnemy.accentColor
            CodexCategory.BOSSES -> gameWorld.codexBoss.glowColor
        }
        val daisScale = when (gameWorld.codexCategory) {
            CodexCategory.BOSSES -> 2.15f
            CodexCategory.VEHICLES_PETS -> if (gameWorld.codexShowHoverbike) 1.45f else 1.15f
            else -> 1.18f
        }
        Matrix.setIdentityM(modelMat, 0)
        Matrix.scaleM(modelMat, 0, daisScale, 1.0f, daisScale)
        shader.setMat4("uModel", modelMat)
        if (!isShadow) {
            shader.setVec3("uAlbedo", floatArrayOf(0.15f, 0.18f, 0.26f))
            shader.setFloat("uMetallic", 0.88f)
            shader.setFloat("uRoughness", 0.20f)
            shader.setVec3("uEmissive", accent)
            shader.setFloat("uEmissiveStrength", 0.55f)
            shader.setInt("uMaterialMode", 0)
            shader.setVec4("uColorTint", 1f, 1f, 1f, 1f)
            shader.setInt("uHasAlbedoMap", 0)
            shader.setInt("uHasNormalMap", 0)
        }
        pedestalMesh.draw()

        if (!isShadow) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, 0f, 0.03f, 0f)
            Matrix.rotateM(modelMat, 0, gameWorld.worldTime * 35f, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, daisScale * 2.25f, 0.24f, daisScale * 2.25f)
            shader.setMat4("uModel", modelMat)
            shader.setVec3("uAlbedo", accent)
            shader.setFloat("uMetallic", 0.4f)
            shader.setFloat("uRoughness", 0.12f)
            shader.setVec3("uEmissive", accent)
            shader.setFloat("uEmissiveStrength", if (gameWorld.codexActionTimer > 0f) 2.4f else 1.35f)
            torusMesh.draw()
        }

        when (gameWorld.codexCategory) {
            CodexCategory.HEROES -> charRenderer.drawHeroCodex(gameWorld, shader, isShadow)
            CodexCategory.VEHICLES_PETS -> {
                if (gameWorld.codexShowHoverbike) {
                    charRenderer.drawHoverbikeCodex(gameWorld, shader, isShadow)
                } else {
                    charRenderer.drawPetCodex(gameWorld, shader, isShadow)
                }
            }
            CodexCategory.ENEMIES -> bossAndEnemyRenderer.drawEnemyAtOrigin(
                type = gameWorld.codexEnemy,
                animPhase = gameWorld.worldTime * 3.5f,
                actionTimer = gameWorld.codexActionTimer,
                shader = shader,
                isShadow = isShadow
            )
            CodexCategory.BOSSES -> bossAndEnemyRenderer.drawBossAtOrigin(
                type = gameWorld.codexBoss,
                animTime = gameWorld.boss.animTime,
                actionTimer = gameWorld.codexActionTimer,
                shader = shader,
                isShadow = isShadow
            )
        }
    }

    private fun drawTrackSupportsAndArenaLandmarks(pbrProg: ShaderProgram, w: WorldId, minS: Float, maxS: Float) {
        pbrProg.setInt("uHasAlbedoMap", 0)
        pbrProg.setInt("uHasNormalMap", 0)
        pbrProg.setInt("uMaterialMode", 0)
        pbrProg.setVec4("uColorTint", 1f, 1f, 1f, 1f)

        val step = 18f
        var s = (kotlin.math.floor(minS.coerceAtLeast(0f) / step) * step).coerceAtLeast(0f)
        while (s <= maxS) {
            val f = gameWorld.trackSpline.sample(s, 1)
            // Elevated Sky Bridge support struts & under-deck glowing thrusters
            if (f.isElevated) {
                for (side in floatArrayOf(-4.5f, 4.5f)) {
                    gameWorld.trackSpline.buildFrameMatrix(frameMat, s, side, -5.0f, 1)
                    Matrix.scaleM(frameMat, 0, 0.72f, 10.0f, 0.72f)
                    pbrProg.setMat4("uModel", frameMat)
                    pbrProg.setVec3("uAlbedo", floatArrayOf(0.26f, 0.30f, 0.38f))
                    pbrProg.setFloat("uMetallic", 0.85f)
                    pbrProg.setFloat("uRoughness", 0.24f)
                    pbrProg.setVec3("uEmissive", w.accentGlow)
                    pbrProg.setFloat("uEmissiveStrength", 0.45f)
                    cylinderMesh.draw()
                }
                gameWorld.trackSpline.buildFrameMatrix(frameMat, s, 0f, -0.65f, 1)
                Matrix.scaleM(frameMat, 0, 2.2f, 0.45f, 2.2f)
                pbrProg.setMat4("uModel", frameMat)
                pbrProg.setVec3("uAlbedo", floatArrayOf(0.8f, 0.9f, 1f))
                pbrProg.setFloat("uMetallic", 0.4f)
                pbrProg.setFloat("uRoughness", 0.15f)
                pbrProg.setVec3("uEmissive", w.accentGlow)
                pbrProg.setFloat("uEmissiveStrength", 1.8f)
                torusMesh.draw()
            }

            // Dedicated Biome & Boss Arena Landmarks every 36 units (or denser during boss encounter)
            if ((s.toInt() % 36 == 0) || (gameWorld.boss.active && s.toInt() % 18 == 0)) {
                val style = if (gameWorld.boss.active) gameWorld.boss.type.arenaStyle else w.arenaStyle
                when (style) {
                    ArenaStyle.GODDESS_TEMPLE -> {
                        // Marble sky temple pillars + golden capitals + floating islands & light gate arches
                        for (side in floatArrayOf(-6.8f, 6.8f)) {
                            gameWorld.trackSpline.buildFrameMatrix(frameMat, s, side, 4.2f, 1)
                            Matrix.scaleM(frameMat, 0, 1.05f, 8.4f, 1.05f)
                            pbrProg.setMat4("uModel", frameMat)
                            pbrProg.setVec3("uAlbedo", floatArrayOf(0.95f, 0.94f, 0.90f))
                            pbrProg.setFloat("uMetallic", 0.18f)
                            pbrProg.setFloat("uRoughness", 0.28f)
                            pbrProg.setVec3("uEmissive", w.accentGlow)
                            pbrProg.setFloat("uEmissiveStrength", 0.22f)
                            cylinderMesh.draw()

                            // Glowing Sky Waterfall Ribbon behind temple pillars
                            gameWorld.trackSpline.buildFrameMatrix(frameMat, s + 6f, side * 2.1f, 3.5f, 1)
                            Matrix.scaleM(frameMat, 0, 1.8f, 14f, 0.4f)
                            pbrProg.setMat4("uModel", frameMat)
                            pbrProg.setVec3("uAlbedo", floatArrayOf(0.55f, 0.92f, 1f))
                            pbrProg.setFloat("uMetallic", 0.1f)
                            pbrProg.setFloat("uRoughness", 0.1f)
                            pbrProg.setVec3("uEmissive", floatArrayOf(0.35f, 0.88f, 1f))
                            pbrProg.setFloat("uEmissiveStrength", 1.35f)
                            boxMesh.draw()
                        }
                        // Floating Sky Island
                        val sideSign = if ((s.toInt() / 18) % 2 == 0) 1f else -1f
                        val floatY = 6.5f + sin(gameWorld.worldTime * 0.9f + s * 0.1f) * 0.8f
                        gameWorld.trackSpline.buildFrameMatrix(frameMat, s + 9f, sideSign * 17f, floatY, 1)
                        Matrix.rotateM(frameMat, 0, 180f, 1f, 0f, 0f)
                        Matrix.scaleM(frameMat, 0, 7.5f, 5.5f, 7.5f)
                        pbrProg.setMat4("uModel", frameMat)
                        pbrProg.setVec3("uAlbedo", floatArrayOf(0.68f, 0.72f, 0.80f))
                        pbrProg.setFloat("uMetallic", 0.2f)
                        pbrProg.setFloat("uRoughness", 0.55f)
                        pbrProg.setVec3("uEmissive", w.accentGlow)
                        pbrProg.setFloat("uEmissiveStrength", 0.25f)
                        coneMesh.draw()

                        // Celestial Light Gate Arch over track
                        if (s.toInt() % 72 == 0) {
                            gameWorld.trackSpline.buildFrameMatrix(frameMat, s, 0f, 3.2f, 1)
                            Matrix.rotateM(frameMat, 0, 90f, 1f, 0f, 0f)
                            Matrix.scaleM(frameMat, 0, 13.5f, 13.5f, 1.4f)
                            pbrProg.setMat4("uModel", frameMat)
                            pbrProg.setVec3("uAlbedo", floatArrayOf(0.98f, 0.84f, 0.34f))
                            pbrProg.setFloat("uMetallic", 0.88f)
                            pbrProg.setFloat("uRoughness", 0.15f)
                            pbrProg.setVec3("uEmissive", floatArrayOf(1f, 0.85f, 0.35f))
                            pbrProg.setFloat("uEmissiveStrength", 1.25f)
                            torusMesh.draw()
                        }
                    }
                    ArenaStyle.MECHA_CITY -> {
                        // Steel industrial gantry trusses & warning beacons flanking the mecha arena
                        for (side in floatArrayOf(-6.6f, 6.6f)) {
                            gameWorld.trackSpline.buildFrameMatrix(frameMat, s, side, 4.8f, 1)
                            Matrix.scaleM(frameMat, 0, 0.9f, 9.6f, 0.9f)
                            pbrProg.setMat4("uModel", frameMat)
                            pbrProg.setVec3("uAlbedo", floatArrayOf(0.20f, 0.24f, 0.30f))
                            pbrProg.setFloat("uMetallic", 0.88f)
                            pbrProg.setFloat("uRoughness", 0.28f)
                            pbrProg.setVec3("uEmissive", w.accentGlow)
                            pbrProg.setFloat("uEmissiveStrength", 0.3f)
                            boxMesh.draw()

                            // Blinking hazard beacon on top of gantry
                            val blink = if (sin(gameWorld.worldTime * 6f + s) > 0f) 2.2f else 0.3f
                            gameWorld.trackSpline.buildFrameMatrix(frameMat, s, side, 9.9f, 1)
                            Matrix.scaleM(frameMat, 0, 0.65f, 0.65f, 0.65f)
                            pbrProg.setMat4("uModel", frameMat)
                            pbrProg.setVec3("uAlbedo", floatArrayOf(1f, 0.28f, 0.14f))
                            pbrProg.setFloat("uMetallic", 0.2f)
                            pbrProg.setFloat("uRoughness", 0.15f)
                            pbrProg.setVec3("uEmissive", floatArrayOf(1f, 0.24f, 0.12f))
                            pbrProg.setFloat("uEmissiveStrength", blink)
                            sphereMesh.draw()
                        }
                    }
                    ArenaStyle.CRYSTAL_SANCTUM, ArenaStyle.INFERNO_CORE -> {
                        for (side in floatArrayOf(-7.5f, 7.5f)) {
                            gameWorld.trackSpline.buildFrameMatrix(frameMat, s, side, 4.0f, 1)
                            Matrix.rotateM(frameMat, 0, if (side < 0) -14f else 14f, 0f, 0f, 1f)
                            Matrix.scaleM(frameMat, 0, 2.4f, 9.0f, 2.4f)
                            pbrProg.setMat4("uModel", frameMat)
                            pbrProg.setVec3("uAlbedo", w.accentGlow)
                            pbrProg.setFloat("uMetallic", 0.45f)
                            pbrProg.setFloat("uRoughness", 0.18f)
                            pbrProg.setVec3("uEmissive", w.accentGlow)
                            pbrProg.setFloat("uEmissiveStrength", 0.95f)
                            coneMesh.draw()
                        }
                    }
                }
            }

            // Triple Split Route portal indicator pylon when entering split
            if (f.kind == TrackSegmentKind.SPLIT_ROUTE && f.splitOffset in 0.4f..1.5f) {
                gameWorld.trackSpline.buildFrameMatrix(frameMat, s, 0f, 2.8f, 1)
                Matrix.rotateM(frameMat, 0, 90f, 1f, 0f, 0f)
                Matrix.scaleM(frameMat, 0, 10.5f, 10.5f, 0.9f)
                pbrProg.setMat4("uModel", frameMat)
                pbrProg.setVec3("uAlbedo", floatArrayOf(0.2f, 0.95f, 1f))
                pbrProg.setFloat("uMetallic", 0.6f)
                pbrProg.setFloat("uRoughness", 0.15f)
                pbrProg.setVec3("uEmissive", floatArrayOf(0.15f, 0.95f, 1f))
                pbrProg.setFloat("uEmissiveStrength", 1.5f)
                torusMesh.draw()
            }

            s += step
        }
    }

    private fun drawObstaclesAndActors(shader: ShaderProgram, isShadow: Boolean, maxS: Float) {
        val minZ = gameWorld.playerZ - 14f

        for (obs in gameWorld.obstacles) {
            if (!obs.active || obs.z < minZ || obs.z > maxS) continue
            bossAndEnemyRenderer.drawObstacle(obs, gameWorld.trackSpline, gameWorld.worldTime, shader, isShadow)
        }

        for (e in gameWorld.enemies) {
            if (!e.active || e.z < minZ || e.z > maxS) continue
            bossAndEnemyRenderer.drawEnemy(e, gameWorld.trackSpline, shader, isShadow)
        }

        if (!isShadow) {
            shader.setInt("uHasAlbedoMap", 0)
            shader.setInt("uHasNormalMap", 0)
            for (p in gameWorld.projectiles) {
                if (!p.active || p.z < minZ || p.z > maxS) continue
                gameWorld.trackSpline.buildFrameMatrix(modelMat, p.z, p.x, p.y, gameWorld.activeBranchIndex)
                val zLen = if (p.isBeam) 3.4f else if (p.isMissile) 1.55f else 1.15f
                if (p.isMissile) {
                    Matrix.rotateM(modelMat, 0, 90f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMat, 0, p.radius * 1.1f, zLen, p.radius * 1.1f)
                } else {
                    Matrix.scaleM(modelMat, 0, p.radius, p.radius, zLen)
                }
                shader.setMat4("uModel", modelMat)
                shader.setVec3("uAlbedo", floatArrayOf(1f, 1f, 1f))
                shader.setFloat("uMetallic", 0.15f)
                shader.setFloat("uRoughness", 0.1f)
                shader.setVec3("uEmissive", if (p.isCrit) floatArrayOf(1f, 0.92f, 0.35f) else floatArrayOf(p.r, p.g, p.b))
                shader.setFloat("uEmissiveStrength", if (p.isCrit) 3.8f else 3.2f)
                shader.setInt("uMaterialMode", 2)
                shader.setVec4("uColorTint", 1f, 1f, 1f, 1f)
                if (p.isMissile) capsuleMesh.draw() else sphereMesh.draw()
            }
        }
    }

    private fun buildSceneryBatches(w: WorldId, minZ: Float, maxZ: Float): Triple<Int, Int, Int> {
        var countA = 0
        var countB = 0
        var countR = 0
        val tmp = FloatArray(16)

        val step = 20f
        var cz = (kotlin.math.floor(minZ.coerceAtLeast(0f) / step) * step).coerceAtLeast(0f)
        while (cz <= maxZ) {
            for (side in floatArrayOf(-1f, 1f)) {
                if (countR >= 64) break
                gameWorld.trackSpline.buildFrameMatrix(tmp, cz, side * 15.5f, -1.5f, 1)
                val ridgeH = 5.5f + if (w == WorldId.CRYSTAL_VALLEY || w == WorldId.VOLCANIC_ARENA) 3.5f else 0f
                Matrix.scaleM(tmp, 0, 9.5f, ridgeH, 13.0f)
                System.arraycopy(tmp, 0, instRidges, countR * 20, 16)
                instRidges[countR * 20 + 16] = 1f
                instRidges[countR * 20 + 17] = 1f
                instRidges[countR * 20 + 18] = 1f
                instRidges[countR * 20 + 19] = 1f
                countR++
            }
            cz += step
        }

        for (prop in gameWorld.sceneryProps) {
            if (!prop.active || prop.z < minZ || prop.z > maxZ) continue
            gameWorld.trackSpline.buildFrameMatrix(tmp, prop.z, prop.x, prop.y + prop.sy * 0.5f, 1)
            Matrix.rotateM(tmp, 0, Math.toDegrees(prop.rotY.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.scaleM(tmp, 0, prop.sx, prop.sy, prop.sz)
            val useCone = (prop.kind == 1) || w == WorldId.CRYSTAL_VALLEY || w == WorldId.FROZEN_MOUNTAIN || w == WorldId.VOLCANIC_ARENA
            if (!useCone && countA < 128) {
                System.arraycopy(tmp, 0, instPropsA, countA * 20, 16)
                instPropsA[countA * 20 + 16] = 0.72f + prop.r * 0.28f
                instPropsA[countA * 20 + 17] = 0.72f + prop.g * 0.28f
                instPropsA[countA * 20 + 18] = 0.72f + prop.b * 0.28f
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
            gameWorld.trackSpline.buildFrameMatrix(tmp, c.z, c.x, bobY, c.branchIndex)
            Matrix.rotateM(tmp, 0, Math.toDegrees(c.spin.toDouble()).toFloat(), 0f, 1f, 0f)
            val s = if (c.type.isRecovery || c.type.name.contains("CORE") || c.type.name.contains("RELIC")) 0.70f else 0.50f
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
