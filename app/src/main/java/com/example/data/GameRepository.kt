package com.example.data

import android.content.Context
import androidx.room.Room
import com.example.game.model.AiSettings
import com.example.game.model.AuraId
import com.example.game.model.BackpackId
import com.example.game.model.BossType
import com.example.game.model.CharacterId
import com.example.game.model.ControlSettings
import com.example.game.model.CostumeId
import com.example.game.model.EnemyType
import com.example.game.model.GameMode
import com.example.game.model.GraphicsConfig
import com.example.game.model.GraphicsPreset
import com.example.game.model.PetId
import com.example.game.model.TimeOfDay
import com.example.game.model.WeaponType
import com.example.game.model.WorldId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class PlayerProgress(
    val xp: Long = 0L,
    val level: Int = 1,
    val coins: Int = 500,
    val gems: Int = 25,
    val selectedCharacter: CharacterId = CharacterId.PIP,
    val unlockedCharacters: Set<CharacterId> = setOf(CharacterId.PIP),
    val selectedCostume: CostumeId = CostumeId.CLASSIC,
    val selectedBackpack: BackpackId = BackpackId.AERO_PACK,
    val selectedAura: AuraId = AuraId.CYAN_PULSE,
    val selectedPet: PetId = PetId.CYBER_OWL,
    val unlockedPets: Set<PetId> = setOf(PetId.CYBER_OWL, PetId.NONE),
    val selectedWeapon: WeaponType = WeaponType.PLASMA_BLASTER,
    val selectedWorld: WorldId = WorldId.NEON_CYBER_CITY,
    val selectedMode: GameMode = GameMode.ENDLESS_RUN,
    val weaponLevels: List<Int> = List(WeaponType.entries.size) { 1 },
    val armorUpgradeLevel: Int = 1,
    val healthUpgradeLevel: Int = 1,
    val skillUpgradeLevel: Int = 1,
    val bestScore: Long = 0L,
    val bestDistance: Int = 0,
    val totalBossesDefeated: Int = 0,
    val totalEnemiesDefeated: Int = 0,
    val enemyDefeatCounts: Map<EnemyType, Int> = emptyMap(),
    val bossDefeatCounts: Map<BossType, Int> = emptyMap(),
    val unlockedAchievements: Set<String> = emptySet(),
    val dailyStreak: Int = 0,
    val lastDailyClaimEpochDay: Long = 0L
)

data class AppSettings(
    val graphics: GraphicsConfig = GraphicsConfig.forPreset(GraphicsPreset.HIGH),
    val bgmEnabled: Boolean = true,
    val bgmVolume: Float = 0.65f,
    val sfxVolume: Float = 0.85f,
    val controls: ControlSettings = ControlSettings(),
    val ai: AiSettings = AiSettings(),
    val timeOfDay: TimeOfDay = TimeOfDay.AUTO_CYCLE
)

class GameRepository(context: Context) {
    private val db = Room.databaseBuilder(
        context.applicationContext,
        GlowRunDatabase::class.java,
        "glow_run_save.db"
    ).fallbackToDestructiveMigration(true).build()

    private val dao = db.saveDao()

    val progressFlow: Flow<PlayerProgress> = dao.observePlayerSave().map { entity ->
        (entity ?: PlayerSaveEntity()).toDomain()
    }

    val settingsFlow: Flow<AppSettings> = dao.observeSettings().map { entity ->
        (entity ?: GameSettingsEntity()).toDomain()
    }

    suspend fun ensureInitialized() {
        if (dao.getPlayerSaveOnce() == null) {
            dao.upsertPlayerSave(PlayerSaveEntity())
        }
        if (dao.getSettingsOnce() == null) {
            dao.upsertSettings(GameSettingsEntity())
        }
    }

    suspend fun updateProgress(transform: (PlayerProgress) -> PlayerProgress) {
        val current = (dao.getPlayerSaveOnce() ?: PlayerSaveEntity()).toDomain()
        val updated = transform(current)
        dao.upsertPlayerSave(updated.toEntity())
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = (dao.getSettingsOnce() ?: GameSettingsEntity()).toDomain()
        val updated = transform(current)
        dao.upsertSettings(updated.toEntity())
    }

    suspend fun recordRunResult(
        score: Long,
        distance: Int,
        coins: Int,
        gems: Int,
        xpGained: Int,
        bossesDefeated: Int,
        enemiesDefeated: Int,
        enemyKills: Map<EnemyType, Int> = emptyMap(),
        bossKills: Map<BossType, Int> = emptyMap()
    ) {
        updateProgress { p ->
            val newXp = p.xp + xpGained
            val newLevel = (1 + (newXp / 450L).toInt()).coerceAtLeast(1)
            val newAchievements = p.unlockedAchievements.toMutableSet()
            if (distance >= 250) newAchievements.add("FIRST_250M")
            if (distance >= 1000) newAchievements.add("MARATHON_1KM")
            if (p.totalBossesDefeated + bossesDefeated >= 1) newAchievements.add("BOSS_SLAYER")
            if (p.totalBossesDefeated + bossesDefeated >= 5) newAchievements.add("TITAN_BREAKER")
            if (p.totalEnemiesDefeated + enemiesDefeated >= 50) newAchievements.add("SHARPSHOOTER")
            if (score >= 10000L) newAchievements.add("GLOW_LEGEND")

            val updatedEnemyCounts = p.enemyDefeatCounts.toMutableMap()
            for ((k, v) in enemyKills) updatedEnemyCounts[k] = (updatedEnemyCounts[k] ?: 0) + v
            val updatedBossCounts = p.bossDefeatCounts.toMutableMap()
            for ((k, v) in bossKills) updatedBossCounts[k] = (updatedBossCounts[k] ?: 0) + v

            p.copy(
                xp = newXp,
                level = newLevel,
                coins = p.coins + coins,
                gems = p.gems + gems,
                bestScore = maxOf(p.bestScore, score),
                bestDistance = maxOf(p.bestDistance, distance),
                totalBossesDefeated = p.totalBossesDefeated + bossesDefeated,
                totalEnemiesDefeated = p.totalEnemiesDefeated + enemiesDefeated,
                enemyDefeatCounts = updatedEnemyCounts,
                bossDefeatCounts = updatedBossCounts,
                unlockedAchievements = newAchievements
            )
        }
    }

    private fun PlayerSaveEntity.toDomain(): PlayerProgress {
        val unlocked = unlockedCharactersCsv.split(",")
            .mapNotNull { runCatching { CharacterId.valueOf(it.trim()) }.getOrNull() }
            .toSet()
            .ifEmpty { setOf(CharacterId.PIP) }
        val unlockedPetSet = (unlockedPetsCsv.split(",")
            .mapNotNull { runCatching { PetId.valueOf(it.trim()) }.getOrNull() }
            .toSet() + PetId.CYBER_OWL + PetId.NONE)
        val enemyCounts = parseCountMap(enemyDefeatCountsCsv) { EnemyType.valueOf(it) }
        val bossCounts = parseCountMap(bossDefeatCountsCsv) { BossType.valueOf(it) }

        val weaponCount = WeaponType.entries.size
        val levels = weaponLevelsCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .let { parsed ->
                if (parsed.size == weaponCount) parsed
                else List(weaponCount) { i -> parsed.getOrElse(i) { 1 } }
            }
        val achievements = unlockedAchievementsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        return PlayerProgress(
            xp = xp,
            level = level,
            coins = coins,
            gems = gems,
            selectedCharacter = runCatching { CharacterId.valueOf(selectedCharacter) }.getOrDefault(CharacterId.PIP),
            unlockedCharacters = unlocked,
            selectedCostume = runCatching { CostumeId.valueOf(selectedCostume) }.getOrDefault(CostumeId.CLASSIC),
            selectedBackpack = runCatching { BackpackId.valueOf(selectedBackpack) }.getOrDefault(BackpackId.AERO_PACK),
            selectedAura = runCatching { AuraId.valueOf(selectedAura) }.getOrDefault(AuraId.CYAN_PULSE),
            selectedPet = runCatching { PetId.valueOf(selectedPet) }.getOrDefault(PetId.CYBER_OWL),
            unlockedPets = unlockedPetSet,
            selectedWeapon = runCatching { WeaponType.valueOf(selectedWeapon) }.getOrDefault(WeaponType.PLASMA_BLASTER),
            selectedWorld = WorldId.fromSavedName(selectedWorld),
            selectedMode = runCatching { GameMode.valueOf(selectedMode) }.getOrDefault(GameMode.ENDLESS_RUN),
            weaponLevels = levels,
            armorUpgradeLevel = armorUpgradeLevel,
            healthUpgradeLevel = healthUpgradeLevel,
            skillUpgradeLevel = skillUpgradeLevel,
            bestScore = bestScore,
            bestDistance = bestDistance,
            totalBossesDefeated = totalBossesDefeated,
            totalEnemiesDefeated = totalEnemiesDefeated,
            enemyDefeatCounts = enemyCounts,
            bossDefeatCounts = bossCounts,
            unlockedAchievements = achievements,
            dailyStreak = dailyStreak,
            lastDailyClaimEpochDay = lastDailyClaimEpochDay
        )
    }

    private fun PlayerProgress.toEntity(): PlayerSaveEntity = PlayerSaveEntity(
        id = 1,
        xp = xp,
        level = level,
        coins = coins,
        gems = gems,
        selectedCharacter = selectedCharacter.name,
        unlockedCharactersCsv = unlockedCharacters.joinToString(",") { it.name },
        selectedCostume = selectedCostume.name,
        selectedBackpack = selectedBackpack.name,
        selectedAura = selectedAura.name,
        selectedPet = selectedPet.name,
        unlockedPetsCsv = unlockedPets.joinToString(",") { it.name },
        selectedWeapon = selectedWeapon.name,
        selectedWorld = selectedWorld.name,
        selectedMode = selectedMode.name,
        weaponLevelsCsv = weaponLevels.joinToString(","),
        armorUpgradeLevel = armorUpgradeLevel,
        healthUpgradeLevel = healthUpgradeLevel,
        skillUpgradeLevel = skillUpgradeLevel,
        bestScore = bestScore,
        bestDistance = bestDistance,
        totalBossesDefeated = totalBossesDefeated,
        totalEnemiesDefeated = totalEnemiesDefeated,
        enemyDefeatCountsCsv = enemyDefeatCounts.entries.joinToString(",") { "${it.key.name}:${it.value}" },
        bossDefeatCountsCsv = bossDefeatCounts.entries.joinToString(",") { "${it.key.name}:${it.value}" },
        unlockedAchievementsCsv = unlockedAchievements.joinToString(","),
        dailyStreak = dailyStreak,
        lastDailyClaimEpochDay = lastDailyClaimEpochDay
    )

    private inline fun <K : Enum<K>> parseCountMap(csv: String, parser: (String) -> K): Map<K, Int> {
        if (csv.isBlank()) return emptyMap()
        val result = mutableMapOf<K, Int>()
        for (entry in csv.split(",")) {
            val parts = entry.split(":")
            if (parts.size == 2) {
                val key = runCatching { parser(parts[0].trim()) }.getOrNull()
                val count = parts[1].trim().toIntOrNull()
                if (key != null && count != null && count > 0) {
                    result[key] = count
                }
            }
        }
        return result
    }

    private fun GameSettingsEntity.toDomain(): AppSettings = AppSettings(
        graphics = GraphicsConfig(
            preset = runCatching { GraphicsPreset.valueOf(graphicsPreset) }.getOrDefault(GraphicsPreset.HIGH),
            renderScale = renderScale,
            shadowQuality = shadowQuality,
            textureQuality = textureQuality,
            bloom = bloom,
            volumetricEffects = volumetricEffects,
            godRays = godRays,
            reflections = reflections,
            antiAliasing = antiAliasing,
            particleDensity = particleDensity,
            motionBlur = motionBlur,
            depthOfField = depthOfField,
            lodDistance = lodDistance,
            maxDynamicLights = maxDynamicLights,
            fpsLimit = fpsLimit
        ),
        bgmEnabled = bgmEnabled,
        bgmVolume = bgmVolume,
        sfxVolume = sfxVolume,
        controls = ControlSettings(
            sensitivity = sensitivity,
            leftHanded = leftHanded,
            vibration = vibration,
            buttonScale = buttonScale,
            compactHud = compactHud
        ),
        ai = AiSettings(
            secretUnlocked = aiSecretUnlocked,
            active = false,
            fullAutopilot = aiFullAutopilot,
            autoDodgeOnly = aiAutoDodgeOnly,
            autoAimAndShoot = aiAutoAimAndShoot,
            autoItemCollection = aiAutoItemCollection,
            autoRecovery = aiAutoRecovery
        ),
        timeOfDay = runCatching { TimeOfDay.valueOf(timeOfDay) }.getOrDefault(TimeOfDay.AUTO_CYCLE)
    )

    private fun AppSettings.toEntity(): GameSettingsEntity = GameSettingsEntity(
        id = 1,
        graphicsPreset = graphics.preset.name,
        renderScale = graphics.renderScale,
        shadowQuality = graphics.shadowQuality,
        textureQuality = graphics.textureQuality,
        bloom = graphics.bloom,
        volumetricEffects = graphics.volumetricEffects,
        godRays = graphics.godRays,
        reflections = graphics.reflections,
        antiAliasing = graphics.antiAliasing,
        particleDensity = graphics.particleDensity,
        motionBlur = graphics.motionBlur,
        depthOfField = graphics.depthOfField,
        lodDistance = graphics.lodDistance,
        maxDynamicLights = graphics.maxDynamicLights,
        fpsLimit = graphics.fpsLimit,
        bgmEnabled = bgmEnabled,
        bgmVolume = bgmVolume,
        sfxVolume = sfxVolume,
        sensitivity = controls.sensitivity,
        leftHanded = controls.leftHanded,
        vibration = controls.vibration,
        buttonScale = controls.buttonScale,
        compactHud = controls.compactHud,
        aiSecretUnlocked = ai.secretUnlocked,
        aiFullAutopilot = ai.fullAutopilot,
        aiAutoDodgeOnly = ai.autoDodgeOnly,
        aiAutoAimAndShoot = ai.autoAimAndShoot,
        aiAutoItemCollection = ai.autoItemCollection,
        aiAutoRecovery = ai.autoRecovery,
        timeOfDay = timeOfDay.name
    )
}
