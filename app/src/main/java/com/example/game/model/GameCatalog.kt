package com.example.game.model

enum class CharacterId(
    val displayName: String,
    val title: String,
    val unlockCoins: Int,
    val primaryColor: FloatArray,
    val secondaryColor: FloatArray,
    val eyeGlowColor: FloatArray,
    val speedBonus: Float,
    val hpBonus: Float
) {
    PIP(
        "PIP", "Cyber Red-Panda Fox", 0,
        floatArrayOf(0.95f, 0.38f, 0.14f), floatArrayOf(0.96f, 0.94f, 0.90f),
        floatArrayOf(0.0f, 0.95f, 1.0f), 1.0f, 0f
    ),
    KIKO(
        "KIKO", "Bamboo Guardian Panda", 600,
        floatArrayOf(0.94f, 0.96f, 0.98f), floatArrayOf(0.10f, 0.12f, 0.16f),
        floatArrayOf(0.25f, 1.0f, 0.55f), 0.98f, 25f
    ),
    BOLT(
        "BOLT", "Turbo Micro-Bot", 1200,
        floatArrayOf(0.20f, 0.72f, 0.98f), floatArrayOf(0.85f, 0.88f, 0.94f),
        floatArrayOf(1.0f, 0.82f, 0.15f), 1.06f, 10f
    ),
    LUNA(
        "LUNA", "Starlight Hopper", 1800,
        floatArrayOf(0.92f, 0.84f, 0.98f), floatArrayOf(1.0f, 0.42f, 0.76f),
        floatArrayOf(0.82f, 0.45f, 1.0f), 1.08f, 5f
    ),
    REX(
        "REX", "Plasma Mini-Rex", 2500,
        floatArrayOf(0.18f, 0.84f, 0.44f), floatArrayOf(1.0f, 0.62f, 0.12f),
        floatArrayOf(1.0f, 0.35f, 0.15f), 1.02f, 35f
    ),
    MOCHI(
        "MOCHI", "Honeycomb Bear", 3200,
        floatArrayOf(0.88f, 0.64f, 0.38f), floatArrayOf(1.0f, 0.88f, 0.60f),
        floatArrayOf(1.0f, 0.75f, 0.20f), 1.0f, 40f
    ),
    NOVA(
        "NOVA", "Luminous Star-Alien", 4200,
        floatArrayOf(0.32f, 0.92f, 0.88f), floatArrayOf(0.55f, 0.25f, 0.95f),
        floatArrayOf(0.95f, 1.0f, 0.40f), 1.10f, 20f
    ),
    SHADOW(
        "SHADOW", "Eclipse Twin-Tail Fox", 5500,
        floatArrayOf(0.14f, 0.16f, 0.24f), floatArrayOf(0.68f, 0.18f, 0.96f),
        floatArrayOf(1.0f, 0.18f, 0.55f), 1.14f, 30f
    )
}

enum class CostumeId(val displayName: String, val tint: FloatArray) {
    CLASSIC("Classic Runner", floatArrayOf(1.0f, 1.0f, 1.0f)),
    CYBER_NEON("Cyber Neon", floatArrayOf(0.15f, 0.95f, 1.0f)),
    SOLAR_GOLD("Solar Gold", floatArrayOf(1.0f, 0.78f, 0.20f)),
    CRIMSON_BLAZE("Crimson Blaze", floatArrayOf(1.0f, 0.24f, 0.38f))
}

enum class BackpackId(val displayName: String, val color: FloatArray) {
    AERO_PACK("Aero Thruster", floatArrayOf(0.20f, 0.85f, 1.0f)),
    PLASMA_CORE("Plasma Core", floatArrayOf(1.0f, 0.45f, 0.10f)),
    CRYSTAL_WING("Crystal Wing", floatArrayOf(0.75f, 0.35f, 1.0f))
}

enum class AuraId(val displayName: String, val color: FloatArray) {
    NONE("No Aura", floatArrayOf(0f, 0f, 0f)),
    CYAN_PULSE("Cyan Pulse", floatArrayOf(0.0f, 0.95f, 1.0f)),
    SOLAR_FLARE("Solar Flare", floatArrayOf(1.0f, 0.65f, 0.10f)),
    RAINBOW_PRISM("Rainbow Prism", floatArrayOf(0.95f, 0.30f, 0.90f))
}

enum class WeaponType(
    val displayName: String,
    val baseDamage: Float,
    val fireInterval: Float,
    val projectileSpeed: Float,
    val color: FloatArray,
    val beamWidth: Float,
    val splashRadius: Float,
    val isBeam: Boolean = false,
    val isDual: Boolean = false,
    val isFreeze: Boolean = false,
    val isChain: Boolean = false
) {
    PLASMA_BLASTER("Plasma Blaster", 24f, 0.18f, 68f, floatArrayOf(0.0f, 0.95f, 1.0f), 0.20f, 0f),
    DUAL_PISTOLS("Dual Energy Pistols", 16f, 0.12f, 74f, floatArrayOf(1.0f, 0.58f, 0.10f), 0.14f, 0f, isDual = true),
    LASER_RIFLE("Laser Rifle", 36f, 0.24f, 110f, floatArrayOf(1.0f, 0.18f, 0.45f), 0.18f, 0f, isBeam = true),
    PHOTON_CANNON("Photon Cannon", 68f, 0.48f, 56f, floatArrayOf(0.95f, 0.92f, 0.25f), 0.44f, 3.2f),
    MINI_ROCKET("Mini Rocket Launcher", 85f, 0.62f, 48f, floatArrayOf(1.0f, 0.38f, 0.08f), 0.35f, 4.8f),
    ELECTRIC_CHAIN("Electric Chain Gun", 20f, 0.10f, 84f, floatArrayOf(0.35f, 0.72f, 1.0f), 0.16f, 2.8f, isChain = true),
    FREEZE_BLASTER("Freeze Blaster", 26f, 0.20f, 66f, floatArrayOf(0.45f, 0.96f, 1.0f), 0.26f, 2.0f, isFreeze = true),
    RAINBOW_CANNON("Rainbow Energy Cannon", 55f, 0.26f, 92f, floatArrayOf(0.95f, 0.35f, 1.0f), 0.38f, 3.6f, isBeam = true)
}

enum class WeatherType(val displayName: String) {
    CLEAR("Clear"),
    RAIN("Neon Rain"),
    SNOW("Crystal Snow"),
    FOG("Mystic Fog"),
    STORM("Lightning Storm"),
    WIND("Solar Wind")
}

enum class TimeOfDay(val displayName: String, val sunElevation: Float, val ambientScale: Float) {
    MORNING("Morning", 0.45f, 0.85f),
    NOON("High Noon", 0.92f, 1.0f),
    SUNSET("Golden Sunset", 0.24f, 0.78f),
    NIGHT("Starlight Night", 0.14f, 0.56f),
    AUTO_CYCLE("Dynamic Cycle", 0.60f, 0.85f)
}

enum class WorldId(
    val displayName: String,
    val skyTop: FloatArray,
    val skyHorizon: FloatArray,
    val groundColor: FloatArray,
    val trackColor: FloatArray,
    val accentGlow: FloatArray,
    val fogColor: FloatArray,
    val defaultWeather: WeatherType,
    val bossType: BossType,
    val metallic: Float,
    val roughness: Float
) {
    ENCHANTED_FOREST(
        "Enchanted Forest",
        floatArrayOf(0.06f, 0.22f, 0.32f), floatArrayOf(0.22f, 0.68f, 0.56f),
        floatArrayOf(0.08f, 0.24f, 0.14f), floatArrayOf(0.18f, 0.26f, 0.20f),
        floatArrayOf(0.20f, 1.0f, 0.65f), floatArrayOf(0.14f, 0.42f, 0.36f),
        WeatherType.FOG, BossType.SHADOW_BEAST, 0.18f, 0.62f
    ),
    FUTURE_CITY(
        "Future City",
        floatArrayOf(0.04f, 0.06f, 0.18f), floatArrayOf(0.14f, 0.26f, 0.56f),
        floatArrayOf(0.08f, 0.10f, 0.18f), floatArrayOf(0.16f, 0.20f, 0.30f),
        floatArrayOf(0.0f, 0.92f, 1.0f), floatArrayOf(0.09f, 0.16f, 0.38f),
        WeatherType.RAIN, BossType.TITAN_ROBOT, 0.72f, 0.26f
    ),
    CRYSTAL_CAVE(
        "Crystal Cave",
        floatArrayOf(0.08f, 0.03f, 0.20f), floatArrayOf(0.32f, 0.12f, 0.52f),
        floatArrayOf(0.12f, 0.09f, 0.22f), floatArrayOf(0.20f, 0.16f, 0.34f),
        floatArrayOf(0.78f, 0.28f, 1.0f), floatArrayOf(0.22f, 0.10f, 0.40f),
        WeatherType.FOG, BossType.GIANT_SLIME, 0.55f, 0.22f
    ),
    DESERT_TEMPLE(
        "Desert Temple",
        floatArrayOf(0.18f, 0.36f, 0.64f), floatArrayOf(0.95f, 0.62f, 0.30f),
        floatArrayOf(0.58f, 0.42f, 0.22f), floatArrayOf(0.46f, 0.34f, 0.20f),
        floatArrayOf(1.0f, 0.78f, 0.20f), floatArrayOf(0.76f, 0.52f, 0.28f),
        WeatherType.WIND, BossType.TITAN_ROBOT, 0.22f, 0.70f
    ),
    FROZEN_KINGDOM(
        "Frozen Kingdom",
        floatArrayOf(0.08f, 0.22f, 0.44f), floatArrayOf(0.56f, 0.84f, 0.98f),
        floatArrayOf(0.62f, 0.82f, 0.95f), floatArrayOf(0.32f, 0.54f, 0.74f),
        floatArrayOf(0.38f, 0.94f, 1.0f), floatArrayOf(0.48f, 0.74f, 0.90f),
        WeatherType.SNOW, BossType.MECHA_DRAGON, 0.45f, 0.20f
    ),
    VOLCANIC_WORLD(
        "Volcanic World",
        floatArrayOf(0.14f, 0.03f, 0.03f), floatArrayOf(0.72f, 0.20f, 0.06f),
        floatArrayOf(0.14f, 0.08f, 0.07f), floatArrayOf(0.22f, 0.14f, 0.12f),
        floatArrayOf(1.0f, 0.36f, 0.06f), floatArrayOf(0.46f, 0.14f, 0.06f),
        WeatherType.STORM, BossType.MECHA_DRAGON, 0.38f, 0.52f
    ),
    SKY_ISLAND(
        "Sky Island",
        floatArrayOf(0.12f, 0.44f, 0.88f), floatArrayOf(0.68f, 0.92f, 1.0f),
        floatArrayOf(0.24f, 0.58f, 0.36f), floatArrayOf(0.76f, 0.82f, 0.90f),
        floatArrayOf(0.25f, 0.95f, 0.90f), floatArrayOf(0.54f, 0.80f, 0.96f),
        WeatherType.WIND, BossType.COSMIC_GUARDIAN, 0.30f, 0.42f
    ),
    COSMIC_ARENA(
        "Cosmic Arena",
        floatArrayOf(0.02f, 0.02f, 0.09f), floatArrayOf(0.26f, 0.08f, 0.48f),
        floatArrayOf(0.08f, 0.08f, 0.18f), floatArrayOf(0.14f, 0.18f, 0.34f),
        floatArrayOf(0.95f, 0.25f, 0.88f), floatArrayOf(0.14f, 0.06f, 0.30f),
        WeatherType.CLEAR, BossType.COSMIC_GUARDIAN, 0.82f, 0.18f
    )
}

enum class GameMode(val displayName: String, val description: String) {
    ENDLESS_RUN("Endless Run", "Infinite 3D run across shifting realms & dynamic bosses"),
    ADVENTURE("Adventure", "Conquer each world stage and defeat its guardian boss"),
    COMBAT_CHALLENGE("Combat Challenge", "High-intensity enemy waves & combo multiplier"),
    BOSS_RUSH("Boss Rush", "Face all 5 colossal bosses back-to-back"),
    TIME_ATTACK("Time Attack", "Beat the 90s clock using speed pads & time orbs"),
    SURVIVAL("Survival", "Zero passive regen — scavenge potions and shields"),
    TREASURE_HUNT("Treasure Hunt", "High density of gems, rainbow cores & secret paths"),
    DAILY_CHALLENGE("Daily Challenge", "Seeded daily run with bonus gem & XP rewards")
}

enum class ItemType(val displayName: String, val color: FloatArray, val isRecovery: Boolean = false) {
    GOLDEN_ORB("Golden Energy Orb", floatArrayOf(1.0f, 0.82f, 0.18f)),
    BLUE_CRYSTAL("Blue Crystal", floatArrayOf(0.18f, 0.78f, 1.0f)),
    PURPLE_GEM("Purple Gem", floatArrayOf(0.78f, 0.28f, 1.0f)),
    RAINBOW_CORE("Rainbow Core", floatArrayOf(1.0f, 0.42f, 0.88f)),
    JETPACK("Jetpack", floatArrayOf(1.0f, 0.52f, 0.12f)),
    ENERGY_SHIELD("Energy Shield", floatArrayOf(0.24f, 0.88f, 1.0f), isRecovery = true),
    SPEED_SHOES("Speed Shoes", floatArrayOf(0.25f, 1.0f, 0.45f)),
    POWER_GLOVES("Power Gloves", floatArrayOf(1.0f, 0.30f, 0.25f)),
    HEALTH_POTION("Health Potion", floatArrayOf(0.15f, 1.0f, 0.52f), isRecovery = true),
    ARMOR_CRYSTAL("Armor Crystal", floatArrayOf(0.35f, 0.72f, 1.0f), isRecovery = true),
    REGEN_CORE("Regeneration Core", floatArrayOf(0.45f, 1.0f, 0.65f), isRecovery = true),
    MINI_DRONE("Mini Drone", floatArrayOf(0.95f, 0.85f, 0.25f)),
    UFO_TRANSFORM("UFO Transform", floatArrayOf(0.55f, 0.35f, 1.0f)),
    TIME_FREEZE("Time Freeze", floatArrayOf(0.55f, 0.96f, 1.0f)),
    INVINCIBILITY("Invincibility Star", floatArrayOf(1.0f, 0.94f, 0.38f), isRecovery = true)
}

enum class EnemyType(val displayName: String, val maxHp: Float, val damage: Float, val color: FloatArray) {
    SMALL_ROBOT("Scout Bot", 45f, 12f, floatArrayOf(0.85f, 0.32f, 0.28f)),
    DRONE("Laser Drone", 38f, 14f, floatArrayOf(0.22f, 0.80f, 1.0f)),
    SLIME_MONSTER("Neon Slime", 55f, 10f, floatArrayOf(0.30f, 0.95f, 0.42f)),
    ALIEN_SCOUT("Void Alien", 65f, 16f, floatArrayOf(0.75f, 0.25f, 1.0f)),
    ARMORED_BOT("Heavy Mech", 120f, 22f, floatArrayOf(0.95f, 0.62f, 0.14f)),
    FOREST_MONSTER("Bramble Beast", 90f, 18f, floatArrayOf(0.24f, 0.72f, 0.32f)),
    MECH_CREATURE("Cyber Hound", 78f, 17f, floatArrayOf(1.0f, 0.22f, 0.58f))
}

enum class BossType(val displayName: String, val maxHp: Float, val primaryColor: FloatArray, val glowColor: FloatArray) {
    TITAN_ROBOT("Titan Robot", 950f, floatArrayOf(0.28f, 0.34f, 0.45f), floatArrayOf(1.0f, 0.32f, 0.14f)),
    GIANT_SLIME("Giant Slime", 880f, floatArrayOf(0.18f, 0.88f, 0.44f), floatArrayOf(0.45f, 1.0f, 0.65f)),
    SHADOW_BEAST("Shadow Beast", 1050f, floatArrayOf(0.14f, 0.12f, 0.22f), floatArrayOf(0.82f, 0.18f, 1.0f)),
    MECHA_DRAGON("Mecha Dragon", 1200f, floatArrayOf(0.68f, 0.18f, 0.18f), floatArrayOf(1.0f, 0.65f, 0.10f)),
    COSMIC_GUARDIAN("Cosmic Guardian", 1450f, floatArrayOf(0.20f, 0.26f, 0.55f), floatArrayOf(0.0f, 0.95f, 1.0f))
}

enum class GraphicsPreset(val displayName: String) {
    LOW("Low (Entry)"),
    MEDIUM("Medium"),
    HIGH("High"),
    ULTRA("Ultra GLES 3.0"),
    CINEMATIC("Cinematic"),
    AUTO("Auto Adaptive")
}

data class GraphicsConfig(
    val preset: GraphicsPreset = GraphicsPreset.HIGH,
    val renderScale: Float = 0.88f,
    val shadowQuality: Int = 2, // 0=Off, 1=512, 2=1024, 3=2048
    val textureQuality: Int = 2, // 0=Low, 1=Med, 2=High
    val bloom: Boolean = true,
    val volumetricEffects: Boolean = true,
    val godRays: Boolean = true,
    val reflections: Boolean = true,
    val antiAliasing: Boolean = true,
    val particleDensity: Float = 0.85f,
    val motionBlur: Boolean = true,
    val depthOfField: Boolean = false,
    val maxDynamicLights: Int = 6,
    val fpsLimit: Int = 60
) {
    companion object {
        fun forPreset(preset: GraphicsPreset): GraphicsConfig = when (preset) {
            GraphicsPreset.LOW -> GraphicsConfig(
                preset, 0.65f, 0, 0, bloom = false, volumetricEffects = false,
                godRays = false, reflections = false, antiAliasing = false,
                particleDensity = 0.35f, motionBlur = false, depthOfField = false,
                maxDynamicLights = 2, fpsLimit = 30
            )
            GraphicsPreset.MEDIUM -> GraphicsConfig(
                preset, 0.78f, 1, 1, bloom = true, volumetricEffects = false,
                godRays = false, reflections = false, antiAliasing = false,
                particleDensity = 0.60f, motionBlur = false, depthOfField = false,
                maxDynamicLights = 4, fpsLimit = 60
            )
            GraphicsPreset.HIGH -> GraphicsConfig(
                preset, 0.90f, 2, 2, bloom = true, volumetricEffects = true,
                godRays = true, reflections = true, antiAliasing = true,
                particleDensity = 0.85f, motionBlur = true, depthOfField = false,
                maxDynamicLights = 6, fpsLimit = 60
            )
            GraphicsPreset.ULTRA -> GraphicsConfig(
                preset, 1.0f, 3, 2, bloom = true, volumetricEffects = true,
                godRays = true, reflections = true, antiAliasing = true,
                particleDensity = 1.0f, motionBlur = true, depthOfField = true,
                maxDynamicLights = 8, fpsLimit = 60
            )
            GraphicsPreset.CINEMATIC -> GraphicsConfig(
                preset, 1.0f, 3, 2, bloom = true, volumetricEffects = true,
                godRays = true, reflections = true, antiAliasing = true,
                particleDensity = 1.25f, motionBlur = true, depthOfField = true,
                maxDynamicLights = 8, fpsLimit = 60
            )
            GraphicsPreset.AUTO -> GraphicsConfig(
                preset, 0.88f, 2, 2, bloom = true, volumetricEffects = true,
                godRays = true, reflections = true, antiAliasing = true,
                particleDensity = 0.85f, motionBlur = true, depthOfField = false,
                maxDynamicLights = 6, fpsLimit = 60
            )
        }
    }
}

enum class PlayerAnimState {
    IDLE, RUNNING, JUMPING, DOUBLE_JUMP, SLIDING, DASH, DODGE,
    SHOOTING, RELOADING, HIT, VICTORY, DEFEAT, WALL_RUN, ZIPLINE, UFO
}

enum class AiState(val label: String) {
    EXPLORE("EXPLORE"),
    RUN("RUN"),
    COLLECT("COLLECT"),
    EVADE("EVADE"),
    COMBAT("COMBAT"),
    RECOVERY("RECOVERY"),
    BOSS_FIGHT("BOSS FIGHT"),
    VICTORY("VICTORY")
}

data class AiSettings(
    val secretUnlocked: Boolean = false,
    val active: Boolean = false,
    val fullAutopilot: Boolean = true,
    val autoDodgeOnly: Boolean = false,
    val autoAimAndShoot: Boolean = true,
    val autoItemCollection: Boolean = true,
    val autoRecovery: Boolean = true
)

data class ControlSettings(
    val sensitivity: Float = 1.0f,
    val leftHanded: Boolean = false,
    val vibration: Boolean = true,
    val buttonScale: Float = 1.0f,
    val compactHud: Boolean = false
)

data class HudSnapshot(
    val health: Float = 100f,
    val maxHealth: Float = 100f,
    val armor: Float = 50f,
    val maxArmor: Float = 50f,
    val score: Long = 0L,
    val distanceMeters: Int = 0,
    val coinsRun: Int = 0,
    val gemsRun: Int = 0,
    val xpRun: Int = 0,
    val combo: Int = 0,
    val weapon: WeaponType = WeaponType.PLASMA_BLASTER,
    val skillCharge: Float = 1f,
    val dashCooldown: Float = 0f,
    val activeShieldTime: Float = 0f,
    val activePowerLabel: String = "",
    val bossActive: Boolean = false,
    val bossName: String = "",
    val bossHealth: Float = 0f,
    val bossMaxHealth: Float = 1f,
    val bossPhase: Int = 1,
    val world: WorldId = WorldId.FUTURE_CITY,
    val timeOfDay: TimeOfDay = TimeOfDay.AUTO_CYCLE,
    val weather: WeatherType = WeatherType.CLEAR,
    val aiActive: Boolean = false,
    val aiState: AiState = AiState.RUN,
    val aiThreatText: String = "",
    val manualOverrideActive: Boolean = false,
    val slowMoActive: Boolean = false,
    val fps: Int = 60,
    val timeAttackRemaining: Float = 90f,
    val gameOver: Boolean = false,
    val victory: Boolean = false,
    val bossesDefeatedRun: Int = 0,
    val enemiesDefeatedRun: Int = 0
)
