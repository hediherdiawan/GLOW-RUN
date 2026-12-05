package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerProgress
import com.example.game.model.BossType
import com.example.game.model.CharacterId
import com.example.game.model.CodexCategory
import com.example.game.model.EnemyType
import com.example.game.model.PetId
import com.example.ui.theme.CrimsonAlert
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
fun CodexScreen(
    codex: CodexUiState,
    progress: PlayerProgress,
    onSelectCategory: (CodexCategory) -> Unit,
    onSelectHero: (CharacterId) -> Unit,
    onSelectPet: (PetId) -> Unit,
    onSelectHoverbike: () -> Unit,
    onSelectEnemy: (EnemyType) -> Unit,
    onSelectBoss: (BossType) -> Unit,
    onTriggerAction: () -> Unit,
    onZoom: (Float) -> Unit,
    onBack: () -> Unit
) {
    // Transparent HUD overlay: leaves center 3D stage unobstructed for 360-degree touch drag & pinch zoom!
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top Header + Category Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("codex_back_button")
                        .background(DeepSpace.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = FrostWhite)
                }
                Column(
                    modifier = Modifier
                        .background(DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Text("3D CODEX GALLERY", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                    }
                    Text("Drag 3D model to orbit 360° • Pinch or +/- to zoom", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CodexCategory.entries) { cat ->
                    FilterChip(
                        selected = codex.category == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = DeepSpace.copy(alpha = 0.75f),
                            labelColor = FrostWhite,
                            selectedContainerColor = NeonCyan,
                            selectedLabelColor = DeepSpace
                        )
                    )
                }
            }
        }

        // Left Inspector Info Card (Stats, Lore, Defeat Counters)
        val info = when (codex.category) {
            CodexCategory.HEROES -> {
                val h = codex.character
                val ac = Color(h.primaryColor[0], h.primaryColor[1], h.primaryColor[2])
                CodexDisplayInfo(
                    title = h.displayName,
                    subtitle = h.title,
                    detail = "Equipped: ${progress.selectedWeapon.displayName} • Speed x${h.speedBonus}",
                    statBadge = "+${h.hpBonus.toInt()} HP Bonus",
                    accentColor = ac
                )
            }
            CodexCategory.VEHICLES_PETS -> {
                if (codex.showHoverbike) {
                    CodexDisplayInfo(
                        title = "CYBER HOVERBIKE",
                        subtitle = "3D Anti-Gravity Interceptor",
                        detail = "Twin plasma cannons + repulsor turbines + +38% speed boost",
                        statBadge = "Active on Loop/Drop & Powerups",
                        accentColor = NeonCyan
                    )
                } else {
                    val p = codex.pet
                    val ac = Color(p.glowColor[0], p.glowColor[1], p.glowColor[2])
                    CodexDisplayInfo(
                        title = p.displayName,
                        subtitle = p.title,
                        detail = p.abilityDesc,
                        statBadge = "Shield Deflect every ${p.shieldCooldown.toInt()}s",
                        accentColor = ac
                    )
                }
            }
            CodexCategory.ENEMIES -> {
                val e = codex.enemy
                val kills = progress.enemyDefeatCounts[e] ?: 0
                val ac = Color(e.accentColor[0], e.accentColor[1], e.accentColor[2])
                CodexDisplayInfo(
                    title = e.displayName,
                    subtitle = "${e.tier.name} TIER UNIT",
                    detail = "HP ${e.maxHp.toInt()} • ATK ${e.damage.toInt()} • ${if (e.isFlying) "Aerial Unit" else "Ground Unit"}",
                    statBadge = "DEFEATED: $kills",
                    accentColor = ac
                )
            }
            CodexCategory.BOSSES -> {
                val b = codex.boss
                val kills = progress.bossDefeatCounts[b] ?: 0
                val ac = Color(b.glowColor[0], b.glowColor[1], b.glowColor[2])
                CodexDisplayInfo(
                    title = b.displayName,
                    subtitle = b.subtitle,
                    detail = "Boss HP ${b.maxHp.toInt()} • Arena: ${b.arenaStyle.name.replace('_', ' ')}",
                    statBadge = "DEFEATED: $kills",
                    accentColor = ac
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .widthIn(min = 210.dp, max = 250.dp)
                .background(DeepSpace.copy(alpha = 0.78f), RoundedCornerShape(18.dp))
                .border(1.5.dp, info.accentColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(info.title, style = MaterialTheme.typography.titleLarge, color = info.accentColor, fontWeight = FontWeight.ExtraBold)
            Text(info.subtitle, style = MaterialTheme.typography.labelLarge, color = FrostWhite)
            Text(info.detail, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            Spacer(Modifier.height(2.dp))
            Text(
                text = info.statBadge,
                style = MaterialTheme.typography.labelMedium,
                color = SolarGold,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(MidnightHull.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Right Interactive Action & Zoom Controls
        Column(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { onZoom(1.18f) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("codex_zoom_in")
                        .background(DeepSpace.copy(alpha = 0.80f), CircleShape)
                        .border(1.dp, NeonCyan.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = FrostWhite)
                }
                IconButton(
                    onClick = { onZoom(0.84f) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("codex_zoom_out")
                        .background(DeepSpace.copy(alpha = 0.80f), CircleShape)
                        .border(1.dp, NeonCyan.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = FrostWhite)
                }
            }

            Button(
                onClick = onTriggerAction,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("codex_fire_action"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PlasmaAmber,
                    contentColor = DeepSpace
                )
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("FIRE / GLOW", fontWeight = FontWeight.ExtraBold)
            }
        }

        // Bottom Selector Carousel
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(DeepSpace.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                .border(1.dp, NeonCyan.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (codex.category) {
                CodexCategory.HEROES -> items(CharacterId.entries) { ch ->
                    val sel = ch == codex.character
                    val c = Color(ch.primaryColor[0], ch.primaryColor[1], ch.primaryColor[2])
                    CodexChip(ch.displayName, sel, c) { onSelectHero(ch) }
                }
                CodexCategory.VEHICLES_PETS -> {
                    item {
                        CodexChip("HOVERBIKE", codex.showHoverbike, NeonCyan) { onSelectHoverbike() }
                    }
                    items(PetId.entries.filter { it != PetId.NONE }) { pet ->
                        val sel = !codex.showHoverbike && pet == codex.pet
                        val c = Color(pet.glowColor[0], pet.glowColor[1], pet.glowColor[2])
                        CodexChip(pet.displayName, sel, c) { onSelectPet(pet) }
                    }
                }
                CodexCategory.ENEMIES -> items(EnemyType.entries) { e ->
                    val sel = e == codex.enemy
                    val kills = progress.enemyDefeatCounts[e] ?: 0
                    val c = Color(e.accentColor[0], e.accentColor[1], e.accentColor[2])
                    CodexChip("${e.displayName} ($kills)", sel, c) { onSelectEnemy(e) }
                }
                CodexCategory.BOSSES -> items(BossType.entries) { b ->
                    val sel = b == codex.boss
                    val kills = progress.bossDefeatCounts[b] ?: 0
                    val c = Color(b.glowColor[0], b.glowColor[1], b.glowColor[2])
                    CodexChip("${b.displayName} ($kills)", sel, c) { onSelectBoss(b) }
                }
            }
        }
    }
}

@Composable
private fun CodexChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent else ObsidianPanel.copy(alpha = 0.85f))
            .border(1.dp, if (selected) FrostWhite else accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) DeepSpace else FrostWhite,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
        )
    }
}

private data class CodexDisplayInfo(
    val title: String,
    val subtitle: String,
    val detail: String,
    val statBadge: String,
    val accentColor: Color
)
