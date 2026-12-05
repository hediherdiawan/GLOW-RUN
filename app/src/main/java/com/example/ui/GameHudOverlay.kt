package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.AiSettings
import com.example.game.model.ControlSettings
import com.example.game.model.GameMode
import com.example.game.model.HudSnapshot
import com.example.game.input.RunnerInputMapper
import com.example.game.input.RunnerVerticalAction
import com.example.game.input.ScreenHorizontalDirection
import com.example.game.input.ScreenVerticalDirection
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MidnightHull
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.PlasmaAmber
import com.example.ui.theme.ShieldAzure
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SolarGold

@Composable
fun GameHudOverlay(
    hud: HudSnapshot,
    mode: GameMode,
    controls: ControlSettings,
    aiSettings: AiSettings,
    isPaused: Boolean,
    logoTapCount: Int,
    secretPanelVisible: Boolean,
    bgmEnabled: Boolean,
    onToggleBgm: (Boolean) -> Unit,
    onMoveLane: (Int) -> Unit,
    onJump: () -> Unit,
    onSlide: () -> Unit,
    onDash: () -> Unit,
    onFireChanged: (Boolean) -> Unit,
    onSkill: () -> Unit,
    onCycleWeapon: () -> Unit,
    onPause: () -> Unit,
    onLogoTap: () -> Unit,
    onToggleAi: (Boolean) -> Unit,
    onUpdateAiSub: ((AiSettings) -> AiSettings) -> Unit,
    onRestart: () -> Unit,
    onQuitToHub: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // TOP HUD BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left: Health, Armor, Shield & World tag
            Column(
                modifier = Modifier
                    .widthIn(min = 180.dp, max = 250.dp)
                    .background(DeepSpace.copy(alpha = 0.68f), RoundedCornerShape(14.dp))
                    .border(1.dp, NeonCyan.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "HP ${hud.health.toInt()}/${hud.maxHealth.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hud.health < hud.maxHealth * 0.35f) CrimsonAlert else EmeraldVital
                    )
                    Text(
                        text = hud.world.displayName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
                LinearProgressIndicator(
                    progress = { (hud.health / hud.maxHealth.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (hud.health < hud.maxHealth * 0.35f) CrimsonAlert else EmeraldVital,
                    trackColor = ObsidianPanel
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ARMOR ${hud.armor.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShieldAzure
                    )
                    if (hud.activeShieldTime > 0f) {
                        Text(
                            text = "SHIELD ${hud.activeShieldTime.toInt() + 1}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (hud.armor / hud.maxArmor.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = ShieldAzure,
                    trackColor = ObsidianPanel
                )
            }

            // Center: Boss Health Bar OR Minimal AI Status + Slow-Mo + Power-up
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (hud.bossActive) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 240.dp, max = 360.dp)
                            .background(DeepSpace.copy(alpha = 0.80f), RoundedCornerShape(14.dp))
                            .border(1.5.dp, CrimsonAlert.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = hud.bossName.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = PlasmaAmber
                            )
                            Text(
                                text = "PHASE ${hud.bossPhase}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberMagenta
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (hud.bossHealth / hud.bossMaxHealth.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = CrimsonAlert,
                            trackColor = ObsidianPanel
                        )
                        if (hud.bossIntroBanner.isNotEmpty()) {
                            Text(
                                text = hud.bossIntroBanner,
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarGold,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        } else if (hud.bossAttackWarning.isNotEmpty()) {
                            Text(
                                text = "! ${hud.bossAttackWarning} !",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonAlert,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                    }
                }

                // Minimal AI PILOT ACTIVE indicator
                if (hud.aiActive) {
                    Row(
                        modifier = Modifier
                            .testTag("ai_pilot_badge")
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        DeepSpace.copy(alpha = 0.85f),
                                        ObsidianPanel.copy(alpha = 0.85f)
                                    )
                                ),
                                RoundedCornerShape(20.dp)
                            )
                            .border(
                                1.dp,
                                if (hud.manualOverrideActive) PlasmaAmber else NeonCyan,
                                RoundedCornerShape(20.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartToy,
                            contentDescription = "AI Pilot",
                            tint = if (hud.manualOverrideActive) PlasmaAmber else NeonCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (hud.manualOverrideActive)
                                stringResource(R.string.manual_override)
                            else
                                "${stringResource(R.string.ai_pilot_active)} • ${hud.aiState.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.manualOverrideActive) PlasmaAmber else NeonCyan
                        )
                    }
                }

                // Non-intrusive Combat / Track / Event Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hud.lockOnActive) {
                        Text(
                            text = if (hud.weakPointLock) "WEAK POINT LOCK" else "LOCK-ON",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.weakPointLock) SolarGold else NeonCyan,
                            modifier = Modifier
                                .background(DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                                .border(1.dp, if (hud.weakPointLock) SolarGold else NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (hud.lastCritTimer > 0f) {
                        Text(
                            text = "CRIT!",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = SolarGold,
                            modifier = Modifier
                                .background(CrimsonAlert.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (hud.hoverbikeTime > 0f) {
                        Text(
                            text = "HOVERBIKE ${hud.hoverbikeTime.toInt() + 1}s",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = DeepSpace,
                            modifier = Modifier
                                .testTag("hoverbike_hud_pill")
                                .background(NeonCyan, RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (hud.petName.isNotEmpty()) {
                        Text(
                            text = "${hud.petName.uppercase()}${if (hud.petShieldReady) " • SHIELD" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.petShieldReady) EmeraldVital else SlateMuted,
                            modifier = Modifier
                                .testTag("pet_hud_pill")
                                .background(DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                                .border(
                                    1.dp,
                                    if (hud.petShieldReady) EmeraldVital.copy(alpha = 0.7f) else SlateMuted.copy(alpha = 0.4f),
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (hud.activePowerLabel.isNotEmpty()) {
                        Text(
                            text = hud.activePowerLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarGold,
                            modifier = Modifier
                                .background(DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                if (hud.activeEventLabel.isNotEmpty() || hud.specialSectionLabel.isNotEmpty() || (hud.trackSectionLabel.isNotEmpty() && hud.trackSectionLabel != "Straight")) {
                    val bannerText = when {
                        hud.activeEventLabel.isNotEmpty() -> hud.activeEventLabel
                        hud.specialSectionLabel.isNotEmpty() -> hud.specialSectionLabel
                        else -> hud.trackSectionLabel.uppercase()
                    }
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hud.activeEventLabel.isNotEmpty()) PlasmaAmber else FrostWhite,
                        modifier = Modifier
                            .background(DeepSpace.copy(alpha = 0.68f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }

            // Right: Score, Distance, Coins, Gems, FPS, Pause
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .background(DeepSpace.copy(alpha = 0.68f), RoundedCornerShape(14.dp))
                        .border(1.dp, NeonCyan.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${hud.distanceMeters}m",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonCyan
                        )
                        Text(
                            text = "${hud.score}",
                            style = MaterialTheme.typography.titleLarge,
                            color = FrostWhite
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (mode == GameMode.TIME_ATTACK) {
                            Text(
                                text = "${hud.timeAttackRemaining.toInt()}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = PlasmaAmber
                            )
                        }
                        if (hud.combo > 1) {
                            Text(
                                text = "x${hud.combo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberMagenta
                            )
                        }
                        Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = SolarGold, modifier = Modifier.size(12.dp))
                        Text("${hud.coinsRun}", style = MaterialTheme.typography.labelSmall, color = SolarGold)
                        Icon(Icons.Default.Diamond, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(12.dp))
                        Text("${hud.gemsRun}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        Text("${hud.fps} FPS", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    }
                }

                IconButton(
                    onClick = { onToggleBgm(!bgmEnabled) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hud_bgm_toggle")
                        .background(DeepSpace.copy(alpha = 0.78f), CircleShape)
                        .border(1.dp, if (bgmEnabled) NeonCyan.copy(alpha = 0.55f) else SlateMuted.copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(
                        imageVector = if (bgmEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                        contentDescription = if (bgmEnabled) "BGM On" else "BGM Off",
                        tint = if (bgmEnabled) NeonCyan else SlateMuted
                    )
                }

                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pause_button")
                        .background(DeepSpace.copy(alpha = 0.78f), CircleShape)
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = stringResource(R.string.action_pause),
                        tint = FrostWhite
                    )
                }
            }
        }

        // BOTTOM TOUCH CONTROLS (Respects Left-Handed Mode & Button Scale!)
        if (!isPaused && !hud.gameOver && !hud.victory && !controls.compactHud) {
            val btnSize = (54f * controls.buttonScale.coerceIn(0.8f, 1.3f)).dp
            val fireSize = (70f * controls.buttonScale.coerceIn(0.8f, 1.3f)).dp

            val movementCluster: @Composable () -> Unit = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HudCircleButton(
                        tag = "jump_button",
                        size = btnSize,
                        color = NeonCyan,
                        onClick = {
                            when (RunnerInputMapper.verticalAction(ScreenVerticalDirection.UP)) {
                                RunnerVerticalAction.JUMP -> onJump()
                                RunnerVerticalAction.SLIDE -> onSlide()
                            }
                        }
                    ) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Jump", tint = FrostWhite)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudCircleButton(
                            tag = "lane_left_button",
                            size = btnSize,
                            color = NeonCyan,
                            onClick = { onMoveLane(RunnerInputMapper.laneDelta(ScreenHorizontalDirection.LEFT)) }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move Left", tint = FrostWhite)
                        }
                        HudCircleButton(
                            tag = "slide_button",
                            size = btnSize,
                            color = ShieldAzure,
                            onClick = {
                                when (RunnerInputMapper.verticalAction(ScreenVerticalDirection.DOWN)) {
                                    RunnerVerticalAction.JUMP -> onJump()
                                    RunnerVerticalAction.SLIDE -> onSlide()
                                }
                            }
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Slide", tint = FrostWhite)
                        }
                        HudCircleButton(
                            tag = "lane_right_button",
                            size = btnSize,
                            color = NeonCyan,
                            onClick = { onMoveLane(RunnerInputMapper.laneDelta(ScreenHorizontalDirection.RIGHT)) }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move Right", tint = FrostWhite)
                        }
                    }
                }
            }

            val combatCluster: @Composable () -> Unit = {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Switch weapon pill
                        Row(
                            modifier = Modifier
                                .testTag("switch_weapon_button")
                                .clip(RoundedCornerShape(14.dp))
                                .background(DeepSpace.copy(alpha = 0.78f))
                                .border(1.dp, PlasmaAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                .clickable { onCycleWeapon() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Switch Weapon", tint = PlasmaAmber, modifier = Modifier.size(16.dp))
                            Text(
                                text = hud.weapon.displayName.split(" ").first().uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = FrostWhite
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Dash button
                            HudCircleButton(
                                tag = "dash_button",
                                size = btnSize,
                                color = if (hud.dashCooldown <= 0f) NeonCyan else SlateMuted,
                                onClick = onDash
                            ) {
                                Icon(Icons.Default.FlashOn, contentDescription = "Dash", tint = FrostWhite)
                            }
                            // Skill Nova button
                            HudCircleButton(
                                tag = "skill_button",
                                size = btnSize,
                                color = if (hud.skillCharge >= 1f) CyberMagenta else SlateMuted,
                                onClick = onSkill
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Special Skill", tint = FrostWhite)
                            }
                        }
                    }

                    // Hold-to-Fire main blaster button
                    Box(
                        modifier = Modifier
                            .size(fireSize)
                            .testTag("fire_button")
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(PlasmaAmber.copy(alpha = 0.9f), CrimsonAlert.copy(alpha = 0.75f))
                                )
                            )
                            .border(2.dp, SolarGold, CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        onFireChanged(true)
                                        tryAwaitRelease()
                                        onFireChanged(false)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GpsFixed,
                            contentDescription = stringResource(R.string.action_fire),
                            tint = FrostWhite,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (controls.leftHanded) {
                    combatCluster()
                    movementCluster()
                } else {
                    movementCluster()
                    combatCluster()
                }
            }
        }

        // PAUSE OVERLAY + SECRET 5-TAP AI AUTOPILOT UNLOCK
        AnimatedVisibility(
            visible = isPaused && !hud.gameOver && !hud.victory,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepSpace.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .background(MidnightHull.copy(alpha = 0.95f), RoundedCornerShape(22.dp))
                        .border(1.5.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left column: Pause Actions & Secret Tappable Logo
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Small GLOW RUN Logo — Tap 5 times consecutively to unlock Secret AI AUTOPILOT!
                        Column(
                            modifier = Modifier
                                .testTag("pause_glow_run_logo")
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onLogoTap() }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "GLOW RUN",
                                style = MaterialTheme.typography.headlineMedium,
                                color = NeonCyan
                            )
                            Text(
                                text = if (logoTapCount in 1..4) "SYSTEM SYNC ${logoTapCount}/5" else "PAUSED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (logoTapCount in 1..4) PlasmaAmber else SlateMuted
                            )
                        }

                        Button(
                            onClick = onPause,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("resume_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = DeepSpace)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_resume), fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onRestart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("restart_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_restart))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pause_settings_button")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("SETTINGS", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = onQuitToHub,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("quit_hub_button")
                            ) {
                                Text("MAIN HUB", fontSize = 11.sp)
                            }
                        }

                        AiToggleRow("BGM Music", bgmEnabled) { onToggleBgm(it) }
                    }

                    // Right column: Secret AI AUTOPILOT panel (appears after 5 logo taps or if already unlocked in settings)
                    if (secretPanelVisible || aiSettings.secretUnlocked) {
                        Column(
                            modifier = Modifier
                                .weight(1.15f)
                                .background(ObsidianPanel, RoundedCornerShape(16.dp))
                                .border(1.5.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = NeonCyan)
                                    Text(
                                        text = stringResource(R.string.secret_ai_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = NeonCyan
                                    )
                                }
                                Switch(
                                    checked = aiSettings.active,
                                    onCheckedChange = onToggleAi,
                                    modifier = Modifier.testTag("ai_autopilot_master_switch"),
                                    colors = SwitchDefaults.colors(checkedThumbColor = DeepSpace, checkedTrackColor = NeonCyan)
                                )
                            }

                            AiToggleRow("Full Autopilot", aiSettings.fullAutopilot) { v ->
                                onUpdateAiSub { it.copy(fullAutopilot = v, autoDodgeOnly = if (v) false else it.autoDodgeOnly) }
                            }
                            AiToggleRow("Auto Dodge Only", aiSettings.autoDodgeOnly) { v ->
                                onUpdateAiSub { it.copy(autoDodgeOnly = v, fullAutopilot = if (v) false else it.fullAutopilot) }
                            }
                            AiToggleRow("Auto Aim & Shoot", aiSettings.autoAimAndShoot) { v ->
                                onUpdateAiSub { it.copy(autoAimAndShoot = v) }
                            }
                            AiToggleRow("Auto Item Collection", aiSettings.autoItemCollection) { v ->
                                onUpdateAiSub { it.copy(autoItemCollection = v) }
                            }
                            AiToggleRow("Auto Recovery", aiSettings.autoRecovery) { v ->
                                onUpdateAiSub { it.copy(autoRecovery = v) }
                            }
                        }
                    }
                }
            }
        }

        // GAME OVER / VICTORY MODAL
        if (hud.gameOver || hud.victory) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepSpace.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 320.dp, max = 440.dp)
                        .background(MidnightHull, RoundedCornerShape(22.dp))
                        .border(
                            2.dp,
                            if (hud.victory) SolarGold else CrimsonAlert,
                            RoundedCornerShape(22.dp)
                        )
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (hud.victory) "VICTORY!" else "RUN COMPLETE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (hud.victory) SolarGold else CrimsonAlert
                    )
                    Text(
                        text = "Score ${hud.score} • ${hud.distanceMeters}m • Bosses ${hud.bossesDefeatedRun}",
                        style = MaterialTheme.typography.labelLarge,
                        color = FrostWhite
                    )
                    Text(
                        text = "+${hud.coinsRun} Coins  •  +${hud.gemsRun} Gems  •  +${hud.xpRun} XP",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonCyan
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onRestart,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("result_restart_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = DeepSpace)
                        ) {
                            Text("PLAY AGAIN", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onQuitToHub,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("result_hub_button")
                        ) {
                            Text("MAIN HUB")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudCircleButton(
    tag: String,
    size: androidx.compose.ui.unit.Dp,
    color: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size.coerceAtLeast(48.dp))
            .testTag(tag)
            .clip(CircleShape)
            .background(DeepSpace.copy(alpha = 0.74f))
            .border(1.5.dp, color.copy(alpha = 0.8f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun AiToggleRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = FrostWhite)
        Switch(
            checked = checked,
            onCheckedChange = onChanged,
            colors = SwitchDefaults.colors(checkedThumbColor = DeepSpace, checkedTrackColor = NeonCyan)
        )
    }
}
