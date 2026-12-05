package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.input.RunnerInputMapper
import com.example.game.input.ScreenHorizontalDirection
import com.example.ui.AppScreen
import com.example.ui.CodexScreen
import com.example.ui.GameHudOverlay
import com.example.ui.GameSurfaceView
import com.example.ui.GarageScreen
import com.example.ui.GlowRunViewModel
import com.example.ui.HubOverlay
import com.example.ui.RewardsScreen
import com.example.ui.SettingsScreen
import com.example.ui.WorldsModesScreen
import com.example.ui.theme.GlowRunTheme

class MainActivity : ComponentActivity() {

    private val viewModel: GlowRunViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enterImmersiveFullscreen()

        setContent {
            GlowRunTheme {
                val screen by viewModel.screen.collectAsStateWithLifecycle()
                val progress by viewModel.progress.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val hud by viewModel.hud.collectAsStateWithLifecycle()
                val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
                val logoTaps by viewModel.logoTapCount.collectAsStateWithLifecycle()
                val secretPanel by viewModel.secretPanelVisible.collectAsStateWithLifecycle()
                val codex by viewModel.codexState.collectAsStateWithLifecycle()

                BackHandler(enabled = screen != AppScreen.HUB) {
                    if (screen == AppScreen.PLAYING) {
                        viewModel.togglePause()
                    } else {
                        viewModel.navigate(AppScreen.HUB)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Persistent OpenGL ES 3.0 3D Engine Surface
                    GameSurfaceView(
                        gameWorld = viewModel.gameWorld,
                        graphicsConfig = settings.graphics,
                        controlSettings = settings.controls,
                        onFpsAndSnapshot = { fps -> viewModel.onRendererSnapshot(fps) },
                        modifier = Modifier.fillMaxSize()
                    )

                    when (screen) {
                        AppScreen.HUB -> HubOverlay(
                            progress = progress,
                            settings = settings,
                            onPlay = { viewModel.launchRun() },
                            onOpenGarage = { viewModel.navigate(AppScreen.GARAGE) },
                            onOpenWorlds = { viewModel.navigate(AppScreen.WORLDS_MODES) },
                            onOpenCodex = { viewModel.navigate(AppScreen.CODEX) },
                            onOpenRewards = { viewModel.navigate(AppScreen.REWARDS) },
                            onOpenSettings = { viewModel.navigate(AppScreen.SETTINGS) }
                        )
                        AppScreen.PLAYING -> GameHudOverlay(
                            hud = hud,
                            mode = progress.selectedMode,
                            controls = settings.controls,
                            aiSettings = settings.ai.copy(active = viewModel.gameWorld.aiSettings.active),
                            isPaused = isPaused,
                            logoTapCount = logoTaps,
                            secretPanelVisible = secretPanel,
                            bgmEnabled = settings.bgmEnabled,
                            onToggleBgm = { viewModel.setBgmEnabled(it) },
                            onMoveLane = { viewModel.gameWorld.moveLane(it, fromManual = true) },
                            onJump = { viewModel.gameWorld.jump(fromManual = true) },
                            onSlide = { viewModel.gameWorld.slide(fromManual = true) },
                            onDash = { viewModel.gameWorld.dash(fromManual = true) },
                            onFireChanged = { viewModel.gameWorld.setFiring(it, fromManual = true) },
                            onSkill = { viewModel.gameWorld.triggerSkill(fromManual = true) },
                            onCycleWeapon = { viewModel.gameWorld.cycleWeapon() },
                            onPause = { viewModel.togglePause() },
                            onLogoTap = { viewModel.onPauseLogoTapped() },
                            onToggleAi = { viewModel.toggleAiAutopilot(it) },
                            onUpdateAiSub = { viewModel.updateAiSubSettings(it) },
                            onRestart = { viewModel.launchRun() },
                            onQuitToHub = { viewModel.navigate(AppScreen.HUB) },
                            onOpenSettings = { viewModel.navigate(AppScreen.SETTINGS) }
                        )
                        AppScreen.GARAGE -> GarageScreen(
                            progress = progress,
                            onSelectOrUnlockCharacter = { viewModel.selectOrUnlockCharacter(it) },
                            onSelectCostume = { viewModel.selectCostume(it) },
                            onSelectBackpack = { viewModel.selectBackpack(it) },
                            onSelectAura = { viewModel.selectAura(it) },
                            onSelectWeapon = { viewModel.selectWeapon(it) },
                            onUpgradeWeapon = { viewModel.upgradeWeapon(it) },
                            onSelectOrUnlockPet = { viewModel.selectOrUnlockPet(it) },
                            onUpgradeStat = { viewModel.upgradeStat(it) },
                            onBack = { viewModel.navigate(AppScreen.HUB) }
                        )
                        AppScreen.WORLDS_MODES -> WorldsModesScreen(
                            progress = progress,
                            settings = settings,
                            onSelectWorld = { viewModel.selectWorld(it) },
                            onSelectMode = { viewModel.selectMode(it) },
                            onSelectTime = { viewModel.updateTimeOfDay(it) },
                            onBack = { viewModel.navigate(AppScreen.HUB) }
                        )
                        AppScreen.CODEX -> CodexScreen(
                            codex = codex,
                            progress = progress,
                            onSelectCategory = { viewModel.selectCodexCategory(it) },
                            onSelectHero = { viewModel.selectCodexHero(it) },
                            onSelectPet = { viewModel.selectCodexPet(it) },
                            onSelectHoverbike = { viewModel.selectCodexHoverbike() },
                            onSelectEnemy = { viewModel.selectCodexEnemy(it) },
                            onSelectBoss = { viewModel.selectCodexBoss(it) },
                            onTriggerAction = { viewModel.triggerCodexAction() },
                            onZoom = { viewModel.zoomCodex(it) },
                            onBack = { viewModel.navigate(AppScreen.HUB) }
                        )
                        AppScreen.REWARDS -> RewardsScreen(
                            progress = progress,
                            onClaimDaily = { viewModel.claimDailyReward() },
                            onBack = { viewModel.navigate(AppScreen.HUB) }
                        )
                        AppScreen.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onApplyPreset = { viewModel.applyGraphicsPreset(it) },
                            onUpdateGraphics = { viewModel.updateGraphics(it) },
                            onUpdateControls = { viewModel.updateControls(it) },
                            onUpdateAudio = { bgm, sfx -> viewModel.updateAudio(bgm, sfx) },
                            onToggleBgm = { viewModel.setBgmEnabled(it) },
                            onUpdateAi = { viewModel.updateAiSubSettings(it) },
                            onBack = { viewModel.navigate(AppScreen.HUB) }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.soundEngine.paused = viewModel.isPaused.value
        enterImmersiveFullscreen()
    }

    override fun onPause() {
        super.onPause()
        viewModel.soundEngine.paused = true
    }

    // Secondary Desktop / Laptop / Hardware Keyboard Support
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val gw = viewModel.gameWorld
        if (viewModel.screen.value == AppScreen.PLAYING) {
            when (keyCode) {
                KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                    gw.moveLane(RunnerInputMapper.laneDelta(ScreenHorizontalDirection.LEFT), true)
                    return true
                }
                KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    gw.moveLane(RunnerInputMapper.laneDelta(ScreenHorizontalDirection.RIGHT), true)
                    return true
                }
                KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_SPACE -> { gw.jump(true); return true }
                KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> { gw.slide(true); return true }
                KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> { gw.dash(true); return true }
                KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_ENTER -> { gw.setFiring(true, true); return true }
                KeyEvent.KEYCODE_E -> { gw.triggerSkill(true); return true }
                KeyEvent.KEYCODE_Q -> { gw.cycleWeapon(); return true }
                KeyEvent.KEYCODE_ESCAPE -> { viewModel.togglePause(); return true }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_F || keyCode == KeyEvent.KEYCODE_ENTER) {
            viewModel.gameWorld.setFiring(false, true)
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun enterImmersiveFullscreen() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
