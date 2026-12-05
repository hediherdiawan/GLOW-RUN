package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppSettings
import com.example.data.PlayerProgress
import com.example.game.model.AuraId
import com.example.game.model.BackpackId
import com.example.game.model.CharacterId
import com.example.game.model.CostumeId
import com.example.game.model.GameMode
import com.example.game.model.GraphicsPreset
import com.example.game.model.PetId
import com.example.game.model.TimeOfDay
import com.example.game.model.WeaponType
import com.example.game.model.WorldId
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MidnightHull
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.PlasmaAmber
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SolarGold

@Composable
fun HubOverlay(
    progress: PlayerProgress,
    settings: AppSettings,
    onPlay: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenWorlds: () -> Unit,
    onOpenCodex: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        // Top Bar: Brand Title + Currency + Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .background(DeepSpace.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                    .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "GLOW RUN",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NeonCyan
                )
                Text(
                    text = "${stringResource(R.string.game_subtitle)} • LVL ${progress.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PlasmaAmber
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CurrencyPill(Icons.Default.MonetizationOn, "${progress.coins}", SolarGold)
                CurrencyPill(Icons.Default.Diamond, "${progress.gems}", NeonCyan)
                CurrencyPill(Icons.Default.EmojiEvents, "${progress.bestScore}", CyberMagenta)
                IconButton(
                    onClick = onOpenRewards,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hub_rewards_button")
                        .background(DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                        .border(1.dp, SolarGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = "Daily Rewards", tint = SolarGold)
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hub_settings_button")
                        .background(DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                        .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = FrostWhite)
                }
            }
        }

        // Left Active Loadout Summary Card (Leaves center open for live 3D Character showcase!)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(235.dp)
                .background(
                    Brush.verticalGradient(listOf(DeepSpace.copy(alpha = 0.78f), MidnightHull.copy(alpha = 0.78f))),
                    RoundedCornerShape(18.dp)
                )
                .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = progress.selectedCharacter.displayName,
                style = MaterialTheme.typography.titleLarge,
                color = FrostWhite
            )
            Text(
                text = progress.selectedCharacter.title,
                style = MaterialTheme.typography.bodyMedium,
                color = NeonCyan
            )
            Text(
                text = "Weapon: ${progress.selectedWeapon.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = PlasmaAmber
            )
            Text(
                text = "Companion: ${progress.selectedPet.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = CyberMagenta
            )
            Text(
                text = "Realm: ${progress.selectedWorld.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = FrostWhite
            )
            Text(
                text = "Mode: ${progress.selectedMode.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
            Text(
                text = "Graphics: ${settings.graphics.preset.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldVital
            )
        }

        // Bottom Navigation & Launch CTA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenGarage,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hub_garage_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.SportsEsports, contentDescription = null, tint = NeonCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("HEROES & GEAR", color = FrostWhite)
                }
                OutlinedButton(
                    onClick = onOpenWorlds,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hub_worlds_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Explore, contentDescription = null, tint = PlasmaAmber)
                    Spacer(Modifier.width(6.dp))
                    Text("WORLDS & MODES", color = FrostWhite)
                }
                OutlinedButton(
                    onClick = onOpenCodex,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hub_codex_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyberMagenta)
                    Spacer(Modifier.width(6.dp))
                    Text("3D CODEX", color = FrostWhite)
                }
            }

            Button(
                onClick = onPlay,
                modifier = Modifier
                    .height(54.dp)
                    .testTag("launch_run_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = DeepSpace
                ),
                contentPadding = PaddingValues(horizontal = 28.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_play),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun CurrencyPill(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, color: Color) {
    Row(
        modifier = Modifier
            .background(DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = FrostWhite)
    }
}

@Composable
fun GarageScreen(
    progress: PlayerProgress,
    onSelectOrUnlockCharacter: (CharacterId) -> Unit,
    onSelectCostume: (CostumeId) -> Unit,
    onSelectBackpack: (BackpackId) -> Unit,
    onSelectAura: (AuraId) -> Unit,
    onSelectWeapon: (WeaponType) -> Unit,
    onUpgradeWeapon: (WeaponType) -> Unit,
    onSelectOrUnlockPet: (PetId) -> Unit,
    onUpgradeStat: (String) -> Unit,
    onBack: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0=Characters, 1=Weapons, 2=3D Pets, 3=Gear & Stats
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        ScreenHeader("HEROES & ARMORY", "${progress.coins} Coins • ${progress.gems} Gems", onBack)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("8 CHARACTERS", "8 WEAPONS", "3D PETS", "CUSTOMIZE & UPGRADES").forEachIndexed { idx, label ->
                FilterChip(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonCyan,
                        selectedLabelColor = DeepSpace
                    )
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        when (tab) {
            0 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(CharacterId.entries) { ch ->
                    val unlocked = ch in progress.unlockedCharacters
                    val selected = ch == progress.selectedCharacter
                    val accent = Color(ch.primaryColor[0], ch.primaryColor[1], ch.primaryColor[2])
                    Column(
                        modifier = Modifier
                            .width(195.dp)
                            .fillMaxHeight(0.88f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(ObsidianPanel)
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) NeonCyan else accent.copy(alpha = 0.4f),
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectOrUnlockCharacter(ch) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(ch.displayName, style = MaterialTheme.typography.titleLarge, color = accent)
                            Text(ch.title, style = MaterialTheme.typography.bodyMedium, color = FrostWhite)
                            Text("Speed x${ch.speedBonus} • +${ch.hpBonus.toInt()} HP", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) NeonCyan else if (unlocked) MidnightHull else PlasmaAmber)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    selected -> "EQUIPPED"
                                    unlocked -> "SELECT"
                                    else -> "UNLOCK ${ch.unlockCoins}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected || !unlocked) DeepSpace else FrostWhite
                            )
                        }
                    }
                }
            }
            1 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(WeaponType.entries) { w ->
                    val selected = w == progress.selectedWeapon
                    val lvl = progress.weaponLevels.getOrElse(w.ordinal) { 1 }
                    val upgCost = lvl * 180
                    val wc = Color(w.color[0], w.color[1], w.color[2])
                    Column(
                        modifier = Modifier
                            .width(210.dp)
                            .fillMaxHeight(0.88f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(ObsidianPanel)
                            .border(if (selected) 2.dp else 1.dp, if (selected) NeonCyan else wc.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(w.displayName, style = MaterialTheme.typography.titleMedium, color = wc)
                            Text("Level $lvl / 10", style = MaterialTheme.typography.labelLarge, color = SolarGold)
                            Text("DMG ${(w.baseDamage * (1f + (lvl - 1) * 0.16f)).toInt()} • Splash ${w.splashRadius}m", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onSelectWeapon(w) },
                                modifier = Modifier.fillMaxWidth().height(42.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) EmeraldVital else MidnightHull,
                                    contentColor = if (selected) DeepSpace else FrostWhite
                                )
                            ) {
                                Text(if (selected) "EQUIPPED" else "EQUIP")
                            }
                            OutlinedButton(
                                onClick = { onUpgradeWeapon(w) },
                                enabled = lvl < 10 && progress.coins >= upgCost,
                                modifier = Modifier.fillMaxWidth().height(42.dp)
                            ) {
                                Text(if (lvl >= 10) "MAXED" else "UPGRADE ($upgCost)")
                            }
                        }
                    }
                }
            }
            2 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(PetId.entries) { pet ->
                    val unlocked = pet in progress.unlockedPets
                    val selected = pet == progress.selectedPet
                    val pc = Color(pet.glowColor[0], pet.glowColor[1], pet.glowColor[2])
                    Column(
                        modifier = Modifier
                            .width(215.dp)
                            .fillMaxHeight(0.88f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(ObsidianPanel)
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) NeonCyan else pc.copy(alpha = 0.45f),
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectOrUnlockPet(pet) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(pet.displayName, style = MaterialTheme.typography.titleLarge, color = pc)
                            Text(pet.title, style = MaterialTheme.typography.labelLarge, color = FrostWhite)
                            Text(pet.abilityDesc, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) NeonCyan else if (unlocked) MidnightHull else PlasmaAmber)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    selected -> "EQUIPPED"
                                    unlocked -> "SELECT"
                                    else -> "UNLOCK ${pet.unlockCoins}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected || !unlocked) DeepSpace else FrostWhite
                            )
                        }
                    }
                }
            }
            else -> Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .background(ObsidianPanel, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("COSTUME", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CostumeId.entries.forEach { c ->
                            FilterChip(
                                selected = c == progress.selectedCostume,
                                onClick = { onSelectCostume(c) },
                                label = { Text(c.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("BACKPACK", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BackpackId.entries.forEach { b ->
                            FilterChip(
                                selected = b == progress.selectedBackpack,
                                onClick = { onSelectBackpack(b) },
                                label = { Text(b.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("ENERGY AURA", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AuraId.entries.forEach { a ->
                            FilterChip(
                                selected = a == progress.selectedAura,
                                onClick = { onSelectAura(a) },
                                label = { Text(a.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(0.9f)
                        .background(ObsidianPanel, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("CORE UPGRADES", style = MaterialTheme.typography.titleLarge, color = SolarGold)
                    UpgradeRow("Max Health", progress.healthUpgradeLevel, progress.healthUpgradeLevel * 150, progress.coins) { onUpgradeStat("HEALTH") }
                    UpgradeRow("Max Armor", progress.armorUpgradeLevel, progress.armorUpgradeLevel * 150, progress.coins) { onUpgradeStat("ARMOR") }
                    UpgradeRow("Skill Nova", progress.skillUpgradeLevel, progress.skillUpgradeLevel * 200, progress.coins) { onUpgradeStat("SKILL") }
                }
            }
        }
    }
}

@Composable
private fun UpgradeRow(label: String, level: Int, cost: Int, coins: Int, onUpgrade: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.titleMedium, color = FrostWhite)
            Text("Level $level / 10", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
        }
        Button(
            onClick = onUpgrade,
            enabled = level < 10 && coins >= cost,
            modifier = Modifier.height(42.dp)
        ) {
            Text(if (level >= 10) "MAX" else "UPGRADE $cost")
        }
    }
}

@Composable
fun WorldsModesScreen(
    progress: PlayerProgress,
    settings: AppSettings,
    onSelectWorld: (WorldId) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectTime: (TimeOfDay) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        ScreenHeader("10 REALMS & 8 GAME MODES", "Time of Day: ${settings.timeOfDay.displayName}", onBack)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TimeOfDay.entries.forEach { tod ->
                FilterChip(
                    selected = tod == settings.timeOfDay,
                    onClick = { onSelectTime(tod) },
                    label = { Text(tod.displayName, fontSize = 11.sp) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("WORLDS", style = MaterialTheme.typography.labelLarge, color = NeonCyan) }
                items(WorldId.entries) { w ->
                    val sel = w == progress.selectedWorld
                    val glow = Color(w.accentGlow[0], w.accentGlow[1], w.accentGlow[2])
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianPanel)
                            .border(if (sel) 2.dp else 1.dp, if (sel) NeonCyan else glow.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable { onSelectWorld(w) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(w.displayName, style = MaterialTheme.typography.titleMedium, color = glow)
                            Text("Weather: ${w.defaultWeather.displayName} • Boss: ${w.bossType.displayName}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }
                        if (sel) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = NeonCyan)
                    }
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("GAME MODES", style = MaterialTheme.typography.labelLarge, color = PlasmaAmber) }
                items(GameMode.entries) { m ->
                    val sel = m == progress.selectedMode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianPanel)
                            .border(if (sel) 2.dp else 1.dp, if (sel) PlasmaAmber else SlateMuted.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .clickable { onSelectMode(m) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.displayName, style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                            Text(m.description, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }
                        if (sel) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = PlasmaAmber)
                    }
                }
            }
        }
    }
}

@Composable
fun RewardsScreen(
    progress: PlayerProgress,
    onClaimDaily: () -> Unit,
    onBack: () -> Unit
) {
    val today = System.currentTimeMillis() / 86_400_000L
    val canClaim = progress.lastDailyClaimEpochDay < today
    val achievements = listOf(
        Triple("FIRST_250M", "Neon Strider", "Run 250m in a single run"),
        Triple("MARATHON_1KM", "Infinite Explorer", "Reach 1,000m in a single run"),
        Triple("BOSS_SLAYER", "Titan Challenger", "Defeat your first 3D Boss"),
        Triple("TITAN_BREAKER", "Apex Slayer", "Defeat 5 Bosses total"),
        Triple("SHARPSHOOTER", "Plasma Ace", "Eliminate 50 enemies total"),
        Triple("GLOW_LEGEND", "Glow Legend", "Score 10,000+ points in one run")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        ScreenHeader("DAILY REWARDS & ACHIEVEMENTS", "Streak: ${progress.dailyStreak} Days", onBack)
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .background(ObsidianPanel, RoundedCornerShape(18.dp))
                    .border(1.5.dp, SolarGold.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("DAILY SUPPLY DROP", style = MaterialTheme.typography.titleLarge, color = SolarGold)
                Text("Earn +250 Coins & +10 Gems plus streak bonuses every day.", style = MaterialTheme.typography.bodyMedium, color = FrostWhite)
                Button(
                    onClick = onClaimDaily,
                    enabled = canClaim,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("claim_daily_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = DeepSpace)
                ) {
                    Text(if (canClaim) "CLAIM DAILY REWARD" else "CLAIMED TODAY", fontWeight = FontWeight.Bold)
                }
            }
            LazyColumn(modifier = Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(achievements) { (id, title, desc) ->
                    val unlocked = id in progress.unlockedAchievements
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianPanel, RoundedCornerShape(14.dp))
                            .border(1.dp, if (unlocked) EmeraldVital else SlateMuted.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = if (unlocked) EmeraldVital else FrostWhite)
                            Text(desc, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }
                        Icon(
                            imageVector = if (unlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (unlocked) EmeraldVital else SlateMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onApplyPreset: (GraphicsPreset) -> Unit,
    onUpdateGraphics: ((com.example.game.model.GraphicsConfig) -> com.example.game.model.GraphicsConfig) -> Unit,
    onUpdateControls: ((com.example.game.model.ControlSettings) -> com.example.game.model.ControlSettings) -> Unit,
    onUpdateAudio: (Float, Float) -> Unit,
    onToggleBgm: (Boolean) -> Unit,
    onUpdateAi: ((com.example.game.model.AiSettings) -> com.example.game.model.AiSettings) -> Unit,
    onBack: () -> Unit
) {
    val g = settings.graphics
    val c = settings.controls
    val ai = settings.ai

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        ScreenHeader("GRAPHICS, CONTROLS & AI LAB", "OpenGL ES 3.0 Pipeline", onBack)
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // Left: Graphics Settings
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState())
                    .background(ObsidianPanel, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = NeonCyan)
                    Text("GRAPHICS QUALITY", style = MaterialTheme.typography.titleLarge, color = NeonCyan)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GraphicsPreset.entries) { preset ->
                        FilterChip(
                            selected = g.preset == preset,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.name) }
                        )
                    }
                }
                SliderRow("Render Scale (${(g.renderScale * 100).toInt()}%)", g.renderScale, 0.55f..1.0f) { v ->
                    onUpdateGraphics { it.copy(renderScale = v) }
                }
                SliderRow("Particle Density (${(g.particleDensity * 100).toInt()}%)", g.particleDensity, 0.2f..1.3f) { v ->
                    onUpdateGraphics { it.copy(particleDensity = v) }
                }
                ToggleRow("Dynamic Shadows", g.shadowQuality > 0) { on ->
                    onUpdateGraphics { it.copy(shadowQuality = if (on) 2 else 0) }
                }
                ToggleRow("Multi-Pass HDR Bloom", g.bloom) { on -> onUpdateGraphics { it.copy(bloom = on) } }
                ToggleRow("God Rays & Lens Flare", g.godRays) { on -> onUpdateGraphics { it.copy(godRays = on) } }
                ToggleRow("Volumetric Fog", g.volumetricEffects) { on -> onUpdateGraphics { it.copy(volumetricEffects = on) } }
                ToggleRow("Sky Reflections", g.reflections) { on -> onUpdateGraphics { it.copy(reflections = on) } }
                ToggleRow("Motion Blur", g.motionBlur) { on -> onUpdateGraphics { it.copy(motionBlur = on) } }
                ToggleRow("Depth of Field", g.depthOfField) { on -> onUpdateGraphics { it.copy(depthOfField = on) } }
                SliderRow("LOD Render Distance (${g.lodDistance.toInt()}m)", g.lodDistance, 70f..170f) { v ->
                    onUpdateGraphics { it.copy(lodDistance = v) }
                }
                ToggleRow("60 FPS Target (Off = 30 FPS)", g.fpsLimit >= 60) { on ->
                    onUpdateGraphics { it.copy(fpsLimit = if (on) 60 else 30) }
                }
            }

            // Right: Audio, Controls & Developer AI Autopilot Shortcut
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .background(ObsidianPanel, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("AUDIO & CONTROLS", style = MaterialTheme.typography.titleLarge, color = PlasmaAmber)
                ToggleRow("BGM Music Enabled", settings.bgmEnabled) { on -> onToggleBgm(on) }
                SliderRow("BGM Volume (${(settings.bgmVolume * 100).toInt()}%)", settings.bgmVolume, 0f..1f) { v ->
                    onUpdateAudio(v, settings.sfxVolume)
                }
                SliderRow("SFX Volume (${(settings.sfxVolume * 100).toInt()}%)", settings.sfxVolume, 0f..1f) { v ->
                    onUpdateAudio(settings.bgmVolume, v)
                }
                SliderRow("Swipe Sensitivity (${String.format("%.1f", c.sensitivity)}x)", c.sensitivity, 0.5f..2.0f) { v ->
                    onUpdateControls { it.copy(sensitivity = v) }
                }
                SliderRow("Button Scale (${(c.buttonScale * 100).toInt()}%)", c.buttonScale, 0.8f..1.3f) { v ->
                    onUpdateControls { it.copy(buttonScale = v) }
                }
                ToggleRow("Left-Handed Layout", c.leftHanded) { on -> onUpdateControls { it.copy(leftHanded = on) } }
                ToggleRow("Vibration Feedback", c.vibration) { on -> onUpdateControls { it.copy(vibration = on) } }
                ToggleRow("Minimal Gesture-Only HUD", c.compactHud) { on -> onUpdateControls { it.copy(compactHud = on) } }

                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = CyberMagenta)
                    Text("DEVELOPER / AI AUTOPILOT", style = MaterialTheme.typography.titleMedium, color = CyberMagenta)
                }
                ToggleRow("Unlock Secret AI Panel", ai.secretUnlocked) { on ->
                    onUpdateAi { it.copy(secretUnlocked = on) }
                }
                ToggleRow("Full Autopilot", ai.fullAutopilot) { on ->
                    onUpdateAi { it.copy(fullAutopilot = on, autoDodgeOnly = if (on) false else it.autoDodgeOnly) }
                }
                ToggleRow("Auto Aim & Shoot", ai.autoAimAndShoot) { on ->
                    onUpdateAi { it.copy(autoAimAndShoot = on) }
                }
                ToggleRow("Auto Item Collection", ai.autoItemCollection) { on ->
                    onUpdateAi { it.copy(autoItemCollection = on) }
                }
                ToggleRow("Auto Recovery", ai.autoRecovery) { on ->
                    onUpdateAi { it.copy(autoRecovery = on) }
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("back_button")
                    .background(ObsidianPanel, RoundedCornerShape(14.dp))
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = FrostWhite)
            }
            Column {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = FrostWhite)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = NeonCyan)
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = FrostWhite)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = DeepSpace, checkedTrackColor = NeonCyan)
        )
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
        )
    }
}
