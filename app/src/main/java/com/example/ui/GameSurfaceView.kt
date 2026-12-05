package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.engine.GlowRunRenderer
import com.example.game.GameWorld
import com.example.game.input.RunnerInputMapper
import com.example.game.input.RunnerVerticalAction
import com.example.game.input.ScreenHorizontalDirection
import com.example.game.input.ScreenVerticalDirection
import com.example.game.model.ControlSettings
import com.example.game.model.GraphicsConfig
import kotlin.math.abs

@SuppressLint("ViewConstructor")
class GlowRunGLSurfaceView(
    context: Context,
    private val gameWorld: GameWorld,
    val renderer: GlowRunRenderer
) : GLSurfaceView(context) {

    @Volatile
    var controlSettings: ControlSettings = ControlSettings()

    private var startX = 0f
    private var startY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var prevPinchDist = 0f
    private var swipeHandled = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (gameWorld.isCodexPreview) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    lastTouchY = event.y
                    prevPinchDist = 0f
                    return true
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (event.pointerCount >= 2) {
                        prevPinchDist = kotlin.math.hypot(
                            event.getX(0) - event.getX(1),
                            event.getY(0) - event.getY(1)
                        )
                    }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (event.pointerCount >= 2) {
                        val dist = kotlin.math.hypot(
                            event.getX(0) - event.getX(1),
                            event.getY(0) - event.getY(1)
                        )
                        if (prevPinchDist > 10f && dist > 10f) {
                            gameWorld.zoomCodex(dist / prevPinchDist)
                        }
                        prevPinchDist = dist
                    } else {
                        val dx = event.x - lastTouchX
                        val dy = event.y - lastTouchY
                        lastTouchX = event.x
                        lastTouchY = event.y
                        gameWorld.rotateCodex(-dx * 0.0085f, dy * 0.0065f)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                    prevPinchDist = 0f
                    return true
                }
            }
            return true
        }

        if (gameWorld.isHubPreview || gameWorld.isPaused || gameWorld.isGameOver || gameWorld.isVictory) {
            return super.onTouchEvent(event)
        }
        val threshold = (touchSlop * 2.1f) / controlSettings.sensitivity.coerceIn(0.5f, 2.0f)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                swipeHandled = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!swipeHandled) {
                    val dx = event.x - startX
                    val dy = event.y - startY
                    if (abs(dx) > threshold || abs(dy) > threshold) {
                        swipeHandled = true
                        if (abs(dx) > abs(dy)) {
                            // Swipe Left / Right -> Switch Lanes
                            gameWorld.moveLane(
                                RunnerInputMapper.laneDelta(
                                    if (dx > 0f) ScreenHorizontalDirection.RIGHT else ScreenHorizontalDirection.LEFT
                                ),
                                fromManual = true
                            )
                        } else {
                            // Swipe Up -> Jump, Swipe Down -> Slide
                            when (RunnerInputMapper.verticalAction(if (dy < 0f) ScreenVerticalDirection.UP else ScreenVerticalDirection.DOWN)) {
                                RunnerVerticalAction.JUMP -> gameWorld.jump(fromManual = true)
                                RunnerVerticalAction.SLIDE -> gameWorld.slide(fromManual = true)
                            }
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

@Composable
fun GameSurfaceView(
    gameWorld: GameWorld,
    graphicsConfig: GraphicsConfig,
    controlSettings: ControlSettings,
    onFpsAndSnapshot: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val renderer = remember(gameWorld) {
        GlowRunRenderer(context.applicationContext, gameWorld, onFpsAndSnapshot)
    }
    val glView = remember(context, gameWorld, renderer) {
        GlowRunGLSurfaceView(context, gameWorld, renderer)
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        factory = { glView },
        update = { view ->
            view.renderer.graphicsConfig = graphicsConfig
            view.controlSettings = controlSettings
        },
        modifier = modifier
    )
}
