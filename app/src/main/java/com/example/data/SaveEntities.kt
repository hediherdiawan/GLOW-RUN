package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_save")
data class PlayerSaveEntity(
    @PrimaryKey val id: Int = 1,
    val xp: Long = 0L,
    val level: Int = 1,
    val coins: Int = 500,
    val gems: Int = 25,
    val selectedCharacter: String = "PIP",
    val unlockedCharactersCsv: String = "PIP",
    val selectedCostume: String = "CLASSIC",
    val selectedBackpack: String = "AERO_PACK",
    val selectedAura: String = "CYAN_PULSE",
    val selectedPet: String = "CYBER_OWL",
    val unlockedPetsCsv: String = "CYBER_OWL",
    val selectedWeapon: String = "PLASMA_BLASTER",
    val selectedWorld: String = "NEON_CYBER_CITY",
    val selectedMode: String = "ENDLESS_RUN",
    val weaponLevelsCsv: String = "1,1,1,1,1,1,1,1",
    val armorUpgradeLevel: Int = 1,
    val healthUpgradeLevel: Int = 1,
    val skillUpgradeLevel: Int = 1,
    val bestScore: Long = 0L,
    val bestDistance: Int = 0,
    val totalBossesDefeated: Int = 0,
    val totalEnemiesDefeated: Int = 0,
    val enemyDefeatCountsCsv: String = "",
    val bossDefeatCountsCsv: String = "",
    val unlockedAchievementsCsv: String = "",
    val dailyStreak: Int = 0,
    val lastDailyClaimEpochDay: Long = 0L
)

@Entity(tableName = "game_settings")
data class GameSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val graphicsPreset: String = "HIGH",
    val renderScale: Float = 0.90f,
    val shadowQuality: Int = 2,
    val textureQuality: Int = 2,
    val bloom: Boolean = true,
    val volumetricEffects: Boolean = true,
    val godRays: Boolean = true,
    val reflections: Boolean = true,
    val antiAliasing: Boolean = true,
    val particleDensity: Float = 0.85f,
    val motionBlur: Boolean = true,
    val depthOfField: Boolean = false,
    val lodDistance: Float = 120f,
    val maxDynamicLights: Int = 6,
    val fpsLimit: Int = 60,
    val bgmEnabled: Boolean = true,
    val bgmVolume: Float = 0.65f,
    val sfxVolume: Float = 0.85f,
    val sensitivity: Float = 1.0f,
    val leftHanded: Boolean = false,
    val vibration: Boolean = true,
    val buttonScale: Float = 1.0f,
    val compactHud: Boolean = false,
    val aiSecretUnlocked: Boolean = false,
    val aiFullAutopilot: Boolean = true,
    val aiAutoDodgeOnly: Boolean = false,
    val aiAutoAimAndShoot: Boolean = true,
    val aiAutoItemCollection: Boolean = true,
    val aiAutoRecovery: Boolean = true,
    val timeOfDay: String = "AUTO_CYCLE"
)
