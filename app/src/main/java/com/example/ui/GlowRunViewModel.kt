package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.AppSettings
import com.example.data.GameRepository
import com.example.data.PlayerProgress
import com.example.game.GameWorld
import com.example.game.model.AiSettings
import com.example.game.model.AuraId
import com.example.game.model.BackpackId
import com.example.game.model.BossType
import com.example.game.model.CharacterId
import com.example.game.model.CodexCategory
import com.example.game.model.ControlSettings
import com.example.game.model.CostumeId
import com.example.game.model.EnemyType
import com.example.game.model.GameMode
import com.example.game.model.GraphicsConfig
import com.example.game.model.GraphicsPreset
import com.example.game.model.HudSnapshot
import com.example.game.model.PetId
import com.example.game.model.TimeOfDay
import com.example.game.model.WeaponType
import com.example.game.model.WorldId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppScreen {
    HUB,
    PLAYING,
    GARAGE,
    WORLDS_MODES,
    REWARDS,
    SETTINGS,
    CODEX
}

data class CodexUiState(
    val category: CodexCategory = CodexCategory.HEROES,
    val character: CharacterId = CharacterId.PIP,
    val pet: PetId = PetId.CYBER_OWL,
    val showHoverbike: Boolean = false,
    val enemy: EnemyType = EnemyType.COMBAT_DRONE,
    val boss: BossType = BossType.TITAN_MECHA
)

class GlowRunViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = GameRepository(application)
    val soundEngine = SoundEngine(application)
    val gameWorld = GameWorld(soundEngine)

    val progress: StateFlow<PlayerProgress> = repo.progressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerProgress())

    val settings: StateFlow<AppSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _screen = MutableStateFlow(AppScreen.HUB)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _logoTapCount = MutableStateFlow(0)
    val logoTapCount: StateFlow<Int> = _logoTapCount.asStateFlow()

    private val _secretPanelVisible = MutableStateFlow(false)
    val secretPanelVisible: StateFlow<Boolean> = _secretPanelVisible.asStateFlow()

    private val _codexState = MutableStateFlow(CodexUiState())
    val codexState: StateFlow<CodexUiState> = _codexState.asStateFlow()

    private var runRecorded = false

    init {
        soundEngine.start()
        viewModelScope.launch {
            repo.ensureInitialized()
            progress.collect { p ->
                if (_screen.value == AppScreen.HUB) {
                    gameWorld.startHubPreview(p, settings.value.timeOfDay)
                }
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                soundEngine.bgmEnabled = s.bgmEnabled
                soundEngine.bgmVolume = s.bgmVolume
                soundEngine.sfxVolume = s.sfxVolume
                soundEngine.vibrationEnabled = s.controls.vibration
                gameWorld.aiSettings = s.ai.copy(active = gameWorld.aiSettings.active)
            }
        }
    }

    fun onRendererSnapshot(fps: Int) {
        val snap = gameWorld.snapshot(fps)
        _hud.value = snap
        if ((snap.gameOver || snap.victory) && !runRecorded && _screen.value == AppScreen.PLAYING) {
            runRecorded = true
            viewModelScope.launch {
                repo.recordRunResult(
                    score = snap.score,
                    distance = snap.distanceMeters,
                    coins = snap.coinsRun,
                    gems = snap.gemsRun,
                    xpGained = snap.xpRun + (snap.distanceMeters / 5),
                    bossesDefeated = snap.bossesDefeatedRun,
                    enemiesDefeated = snap.enemiesDefeatedRun,
                    enemyKills = gameWorld.runEnemyKills.toMap(),
                    bossKills = gameWorld.runBossKills.toMap()
                )
            }
        }
    }

    fun navigate(target: AppScreen) {
        _screen.value = target
        when (target) {
            AppScreen.HUB -> {
                _isPaused.value = false
                gameWorld.isPaused = false
                soundEngine.paused = false
                gameWorld.startHubPreview(progress.value, settings.value.timeOfDay)
            }
            AppScreen.CODEX -> {
                _isPaused.value = false
                gameWorld.isPaused = false
                gameWorld.startCodexPreview(progress.value, settings.value.timeOfDay)
                _codexState.value = CodexUiState(
                    category = gameWorld.codexCategory,
                    character = gameWorld.codexCharacter,
                    pet = gameWorld.codexPet,
                    showHoverbike = gameWorld.codexShowHoverbike,
                    enemy = gameWorld.codexEnemy,
                    boss = gameWorld.codexBoss
                )
            }
            else -> {}
        }
    }

    fun selectCodexCategory(cat: CodexCategory) {
        gameWorld.codexCategory = cat
        gameWorld.codexYaw = 0.40f
        gameWorld.codexPitch = 0.16f
        gameWorld.codexZoom = 1.0f
        _codexState.value = _codexState.value.copy(category = cat)
    }

    fun selectCodexHero(ch: CharacterId) {
        gameWorld.codexCategory = CodexCategory.HEROES
        gameWorld.codexCharacter = ch
        _codexState.value = _codexState.value.copy(category = CodexCategory.HEROES, character = ch)
    }

    fun selectCodexPet(pet: PetId) {
        gameWorld.codexCategory = CodexCategory.VEHICLES_PETS
        gameWorld.codexShowHoverbike = false
        gameWorld.codexPet = pet
        _codexState.value = _codexState.value.copy(category = CodexCategory.VEHICLES_PETS, showHoverbike = false, pet = pet)
    }

    fun selectCodexHoverbike() {
        gameWorld.codexCategory = CodexCategory.VEHICLES_PETS
        gameWorld.codexShowHoverbike = true
        _codexState.value = _codexState.value.copy(category = CodexCategory.VEHICLES_PETS, showHoverbike = true)
    }

    fun selectCodexEnemy(e: EnemyType) {
        gameWorld.codexCategory = CodexCategory.ENEMIES
        gameWorld.codexEnemy = e
        _codexState.value = _codexState.value.copy(category = CodexCategory.ENEMIES, enemy = e)
    }

    fun selectCodexBoss(b: BossType) {
        gameWorld.codexCategory = CodexCategory.BOSSES
        gameWorld.codexBoss = b
        _codexState.value = _codexState.value.copy(category = CodexCategory.BOSSES, boss = b)
    }

    fun triggerCodexAction() = gameWorld.triggerCodexAction()
    fun zoomCodex(factor: Float) = gameWorld.zoomCodex(factor)

    fun launchRun() {
        runRecorded = false
        _isPaused.value = false
        _logoTapCount.value = 0
        _secretPanelVisible.value = false
        val ai = settings.value.ai
        gameWorld.startRun(progress.value, settings.value.timeOfDay, ai)
        soundEngine.paused = false
        _screen.value = AppScreen.PLAYING
    }

    fun togglePause() {
        val next = !_isPaused.value
        _isPaused.value = next
        gameWorld.isPaused = next
        soundEngine.paused = next
        if (!next) {
            _logoTapCount.value = 0
        }
    }

    fun onPauseLogoTapped() {
        val next = _logoTapCount.value + 1
        _logoTapCount.value = next
        if (next >= 5) {
            _secretPanelVisible.value = true
            viewModelScope.launch {
                repo.updateSettings { it.copy(ai = it.ai.copy(secretUnlocked = true)) }
            }
        }
    }

    fun toggleAiAutopilot(enabled: Boolean) {
        val updated = gameWorld.aiSettings.copy(active = enabled, secretUnlocked = true)
        gameWorld.aiSettings = updated
        viewModelScope.launch {
            repo.updateSettings { it.copy(ai = updated) }
        }
    }

    fun updateAiSubSettings(transform: (AiSettings) -> AiSettings) {
        val updated = transform(gameWorld.aiSettings)
        gameWorld.aiSettings = updated
        viewModelScope.launch {
            repo.updateSettings { it.copy(ai = updated) }
        }
    }

    fun selectOrUnlockCharacter(char: CharacterId) {
        viewModelScope.launch {
            repo.updateProgress { p ->
                if (char in p.unlockedCharacters) {
                    p.copy(selectedCharacter = char)
                } else if (p.coins >= char.unlockCoins) {
                    p.copy(
                        coins = p.coins - char.unlockCoins,
                        unlockedCharacters = p.unlockedCharacters + char,
                        selectedCharacter = char
                    )
                } else p
            }
        }
    }

    fun selectOrUnlockPet(pet: PetId) {
        viewModelScope.launch {
            repo.updateProgress { p ->
                if (pet in p.unlockedPets) {
                    p.copy(selectedPet = pet)
                } else if (p.coins >= pet.unlockCoins) {
                    p.copy(
                        coins = p.coins - pet.unlockCoins,
                        unlockedPets = p.unlockedPets + pet,
                        selectedPet = pet
                    )
                } else p
            }
        }
    }

    fun selectCostume(c: CostumeId) = viewModelScope.launch { repo.updateProgress { it.copy(selectedCostume = c) } }
    fun selectBackpack(b: BackpackId) = viewModelScope.launch { repo.updateProgress { it.copy(selectedBackpack = b) } }
    fun selectAura(a: AuraId) = viewModelScope.launch { repo.updateProgress { it.copy(selectedAura = a) } }
    fun selectWeapon(w: WeaponType) = viewModelScope.launch { repo.updateProgress { it.copy(selectedWeapon = w) } }
    fun selectWorld(w: WorldId) = viewModelScope.launch { repo.updateProgress { it.copy(selectedWorld = w) } }
    fun selectMode(m: GameMode) = viewModelScope.launch { repo.updateProgress { it.copy(selectedMode = m) } }

    fun upgradeWeapon(w: WeaponType) {
        viewModelScope.launch {
            repo.updateProgress { p ->
                val curLvl = p.weaponLevels.getOrElse(w.ordinal) { 1 }
                val cost = curLvl * 180
                if (p.coins >= cost && curLvl < 10) {
                    val mutable = p.weaponLevels.toMutableList()
                    mutable[w.ordinal] = curLvl + 1
                    p.copy(coins = p.coins - cost, weaponLevels = mutable)
                } else p
            }
        }
    }

    fun upgradeStat(stat: String) {
        viewModelScope.launch {
            repo.updateProgress { p ->
                when (stat) {
                    "HEALTH" -> {
                        val cost = p.healthUpgradeLevel * 150
                        if (p.coins >= cost && p.healthUpgradeLevel < 10)
                            p.copy(coins = p.coins - cost, healthUpgradeLevel = p.healthUpgradeLevel + 1) else p
                    }
                    "ARMOR" -> {
                        val cost = p.armorUpgradeLevel * 150
                        if (p.coins >= cost && p.armorUpgradeLevel < 10)
                            p.copy(coins = p.coins - cost, armorUpgradeLevel = p.armorUpgradeLevel + 1) else p
                    }
                    else -> {
                        val cost = p.skillUpgradeLevel * 200
                        if (p.coins >= cost && p.skillUpgradeLevel < 10)
                            p.copy(coins = p.coins - cost, skillUpgradeLevel = p.skillUpgradeLevel + 1) else p
                    }
                }
            }
        }
    }

    fun claimDailyReward() {
        val today = System.currentTimeMillis() / 86_400_000L
        viewModelScope.launch {
            repo.updateProgress { p ->
                if (p.lastDailyClaimEpochDay < today) {
                    val streak = if (p.lastDailyClaimEpochDay == today - 1) p.dailyStreak + 1 else 1
                    p.copy(
                        coins = p.coins + 250 + streak * 50,
                        gems = p.gems + 10 + streak * 2,
                        dailyStreak = streak,
                        lastDailyClaimEpochDay = today
                    )
                } else p
            }
        }
    }

    fun applyGraphicsPreset(preset: GraphicsPreset) {
        val cfg = GraphicsConfig.forPreset(preset)
        viewModelScope.launch {
            repo.updateSettings { it.copy(graphics = cfg) }
        }
    }

    fun updateGraphics(transform: (GraphicsConfig) -> GraphicsConfig) {
        viewModelScope.launch {
            repo.updateSettings { it.copy(graphics = transform(it.graphics)) }
        }
    }

    fun updateControls(transform: (ControlSettings) -> ControlSettings) {
        viewModelScope.launch {
            repo.updateSettings { it.copy(controls = transform(it.controls)) }
        }
    }

    fun updateAudio(bgm: Float, sfx: Float) {
        viewModelScope.launch {
            repo.updateSettings { it.copy(bgmVolume = bgm, sfxVolume = sfx) }
        }
    }

    fun setBgmEnabled(enabled: Boolean) {
        soundEngine.bgmEnabled = enabled
        viewModelScope.launch {
            repo.updateSettings { it.copy(bgmEnabled = enabled) }
        }
    }

    fun updateTimeOfDay(tod: TimeOfDay) {
        gameWorld.timeOfDay = tod
        viewModelScope.launch {
            repo.updateSettings { it.copy(timeOfDay = tod) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.stop()
    }
}
