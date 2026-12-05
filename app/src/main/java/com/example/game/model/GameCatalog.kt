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

enum class PetId(
    val displayName: String,
    val title: String,
    val abilityDesc: String,
    val unlockCoins: Int,
    val primaryColor: FloatArray,
    val glowColor: FloatArray,
    val fireInterval: Float,
    val magnetBonus: Float,
    val shieldCooldown: Float
) {
    NONE("No Companion", "Solo Runner", "Run without drone companion", 0, floatArrayOf(0.3f, 0.3f, 0.3f), floatArrayOf(0f, 0f, 0f), 99f, 0f, 999f),
    CYBER_OWL(
        "Aegis Owl", "3D Cyber-Owl Companion",
        "Auto-fires cyan plasma bolts & +3m coin magnet",
        0, floatArrayOf(0.24f, 0.56f, 0.88f), floatArrayOf(0.0f, 0.95f, 1.0f), 1.45f, 3.0f, 18f
    ),
    SOLAR_DRAGON(
        "Ignis Drake", "3D Mini Solar Dragon",
        "Fires piercing solar bolts & +12% weapon crit chance",
        900, floatArrayOf(0.94f, 0.32f, 0.14f), floatArrayOf(1.0f, 0.78f, 0.15f), 1.25f, 2.5f, 16f
    ),
    STAR_SPRITE(
        "Lumia Sprite", "3D Crystal Guardian",
        "Periodic HP/Armor heal pulse & +5m wide magnet",
        1500, floatArrayOf(0.55f, 0.88f, 1.0f), floatArrayOf(0.88f, 0.42f, 1.0f), 1.75f, 5.0f, 14f
    ),
    MECHA_POD(
        "Valkyrie Pod", "3D Armored Interceptor",
        "Twin rapid laser fire & deflects 1 hit every 12s",
        2200, floatArrayOf(0.26f, 0.30f, 0.42f), floatArrayOf(0.25f, 1.0f, 0.65f), 0.95f, 3.5f, 12f
    )
}

enum class CodexCategory(val label: String) {
    HEROES("HEROES"),
    VEHICLES_PETS("3D PETS & BIKE"),
    ENEMIES("17 ENEMIES"),
    BOSSES("7 BOSSES")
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
    val isChain: Boolean = false,
    val isMissile: Boolean = false
) {
    PLASMA_BLASTER("Plasma Rifle", 26f, 0.16f, 74f, floatArrayOf(0.0f, 0.95f, 1.0f), 0.22f, 0f),
    DUAL_PISTOLS("Energy Blaster", 20f, 0.12f, 78f, floatArrayOf(1.0f, 0.58f, 0.10f), 0.16f, 0f, isDual = true),
    LASER_RIFLE("Twin Laser", 34f, 0.20f, 115f, floatArrayOf(1.0f, 0.18f, 0.48f), 0.18f, 0f, isBeam = true, isDual = true),
    PHOTON_CANNON("Photon Beam", 64f, 0.38f, 125f, floatArrayOf(0.98f, 0.92f, 0.25f), 0.46f, 3.4f, isBeam = true),
    MINI_ROCKET("Rocket Launcher", 92f, 0.56f, 54f, floatArrayOf(1.0f, 0.36f, 0.08f), 0.36f, 5.2f, isMissile = true),
    ELECTRIC_CHAIN("Thunder Cannon", 28f, 0.11f, 88f, floatArrayOf(0.35f, 0.78f, 1.0f), 0.20f, 3.2f, isChain = true),
    FREEZE_BLASTER("Freeze Blaster", 28f, 0.19f, 68f, floatArrayOf(0.45f, 0.96f, 1.0f), 0.26f, 2.2f, isFreeze = true),
    RAINBOW_CANNON("Prismatic Cannon", 58f, 0.25f, 96f, floatArrayOf(0.95f, 0.35f, 1.0f), 0.38f, 3.8f, isBeam = true)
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

enum class ArenaStyle {
    MECHA_CITY,
    GODDESS_TEMPLE,
    CRYSTAL_SANCTUM,
    INFERNO_CORE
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
    val arenaStyle: ArenaStyle,
    val metallic: Float,
    val roughness: Float
) {
    NEON_CYBER_CITY(
        "Neon Cyber City",
        floatArrayOf(0.03f, 0.05f, 0.16f), floatArrayOf(0.12f, 0.24f, 0.54f),
        floatArrayOf(0.07f, 0.09f, 0.17f), floatArrayOf(0.15f, 0.19f, 0.29f),
        floatArrayOf(0.0f, 0.92f, 1.0f), floatArrayOf(0.08f, 0.14f, 0.35f),
        WeatherType.RAIN, BossType.TITAN_MECHA, ArenaStyle.MECHA_CITY, 0.76f, 0.24f
    ),
    MECHANICAL_FACTORY(
        "Mechanical Factory",
        floatArrayOf(0.10f, 0.07f, 0.05f), floatArrayOf(0.44f, 0.26f, 0.12f),
        floatArrayOf(0.15f, 0.13f, 0.12f), floatArrayOf(0.24f, 0.22f, 0.20f),
        floatArrayOf(1.0f, 0.58f, 0.14f), floatArrayOf(0.28f, 0.16f, 0.09f),
        WeatherType.FOG, BossType.TITAN_MECHA, ArenaStyle.MECHA_CITY, 0.84f, 0.30f
    ),
    CRYSTAL_VALLEY(
        "Crystal Valley",
        floatArrayOf(0.07f, 0.03f, 0.20f), floatArrayOf(0.32f, 0.14f, 0.56f),
        floatArrayOf(0.10f, 0.10f, 0.22f), floatArrayOf(0.18f, 0.16f, 0.34f),
        floatArrayOf(0.76f, 0.32f, 1.0f), floatArrayOf(0.22f, 0.11f, 0.42f),
        WeatherType.FOG, BossType.GIANT_SLIME, ArenaStyle.CRYSTAL_SANCTUM, 0.55f, 0.20f
    ),
    SKY_TEMPLE(
        "Floating Sky Temple",
        floatArrayOf(0.12f, 0.42f, 0.86f), floatArrayOf(0.68f, 0.90f, 1.0f),
        floatArrayOf(0.72f, 0.76f, 0.86f), floatArrayOf(0.84f, 0.86f, 0.92f),
        floatArrayOf(1.0f, 0.82f, 0.32f), floatArrayOf(0.52f, 0.78f, 0.95f),
        WeatherType.WIND, BossType.DIVINE_GODDESS, ArenaStyle.GODDESS_TEMPLE, 0.32f, 0.36f
    ),
    DARK_INDUSTRIAL(
        "Dark Industrial Zone",
        floatArrayOf(0.03f, 0.04f, 0.07f), floatArrayOf(0.18f, 0.16f, 0.24f),
        floatArrayOf(0.09f, 0.10f, 0.13f), floatArrayOf(0.16f, 0.18f, 0.22f),
        floatArrayOf(1.0f, 0.26f, 0.18f), floatArrayOf(0.12f, 0.11f, 0.16f),
        WeatherType.STORM, BossType.TITAN_MECHA, ArenaStyle.MECHA_CITY, 0.82f, 0.28f
    ),
    CELESTIAL_PALACE(
        "Celestial Palace",
        floatArrayOf(0.14f, 0.10f, 0.38f), floatArrayOf(0.72f, 0.62f, 0.96f),
        floatArrayOf(0.68f, 0.70f, 0.84f), floatArrayOf(0.86f, 0.82f, 0.74f),
        floatArrayOf(1.0f, 0.86f, 0.40f), floatArrayOf(0.46f, 0.42f, 0.72f),
        WeatherType.CLEAR, BossType.DIVINE_GODDESS, ArenaStyle.GODDESS_TEMPLE, 0.48f, 0.24f
    ),
    FROZEN_MOUNTAIN(
        "Frozen Mountain",
        floatArrayOf(0.08f, 0.22f, 0.44f), floatArrayOf(0.56f, 0.84f, 0.98f),
        floatArrayOf(0.62f, 0.82f, 0.95f), floatArrayOf(0.32f, 0.54f, 0.74f),
        floatArrayOf(0.38f, 0.94f, 1.0f), floatArrayOf(0.48f, 0.74f, 0.90f),
        WeatherType.SNOW, BossType.MECHA_DRAGON, ArenaStyle.CRYSTAL_SANCTUM, 0.45f, 0.20f
    ),
    VOLCANIC_ARENA(
        "Volcanic Arena",
        floatArrayOf(0.14f, 0.03f, 0.03f), floatArrayOf(0.72f, 0.20f, 0.06f),
        floatArrayOf(0.14f, 0.08f, 0.07f), floatArrayOf(0.22f, 0.14f, 0.12f),
        floatArrayOf(1.0f, 0.36f, 0.06f), floatArrayOf(0.46f, 0.14f, 0.06f),
        WeatherType.STORM, BossType.MECHA_DRAGON, ArenaStyle.INFERNO_CORE, 0.38f, 0.52f
    ),
    ABANDONED_SPACEPORT(
        "Abandoned Spaceport",
        floatArrayOf(0.02f, 0.04f, 0.10f), floatArrayOf(0.16f, 0.26f, 0.42f),
        floatArrayOf(0.12f, 0.14f, 0.19f), floatArrayOf(0.20f, 0.24f, 0.32f),
        floatArrayOf(0.22f, 0.95f, 0.82f), floatArrayOf(0.10f, 0.16f, 0.26f),
        WeatherType.WIND, BossType.COSMIC_GUARDIAN, ArenaStyle.MECHA_CITY, 0.78f, 0.26f
    ),
    DIVINE_DIMENSION(
        "Divine Dimension",
        floatArrayOf(0.04f, 0.02f, 0.14f), floatArrayOf(0.42f, 0.18f, 0.72f),
        floatArrayOf(0.20f, 0.16f, 0.38f), floatArrayOf(0.74f, 0.68f, 0.92f),
        floatArrayOf(0.98f, 0.80f, 0.32f), floatArrayOf(0.28f, 0.12f, 0.52f),
        WeatherType.CLEAR, BossType.DIVINE_GODDESS, ArenaStyle.GODDESS_TEMPLE, 0.60f, 0.20f
    );

    companion object {
        fun fromSavedName(raw: String): WorldId = when (raw.trim()) {
            "FUTURE_CITY" -> NEON_CYBER_CITY
            "ENCHANTED_FOREST" -> CRYSTAL_VALLEY
            "CRYSTAL_CAVE" -> CRYSTAL_VALLEY
            "DESERT_TEMPLE" -> MECHANICAL_FACTORY
            "FROZEN_KINGDOM" -> FROZEN_MOUNTAIN
            "VOLCANIC_WORLD" -> VOLCANIC_ARENA
            "SKY_ISLAND" -> SKY_TEMPLE
            "COSMIC_ARENA" -> DIVINE_DIMENSION
            else -> runCatching { valueOf(raw.trim()) }.getOrDefault(NEON_CYBER_CITY)
        }
    }
}

enum class GameMode(val displayName: String, val description: String) {
    ENDLESS_RUN("Endless Run", "Infinite 3D spline adventure across 10 realms & colossal bosses"),
    ADVENTURE("Adventure", "Conquer each stage track and defeat Titan Mecha or Divine Goddess"),
    COMBAT_CHALLENGE("Combat Challenge", "High-intensity 17-tier enemy waves & critical combo multiplier"),
    BOSS_RUSH("Boss Rush", "Face colossal 3D bosses back-to-back in dedicated arenas"),
    TIME_ATTACK("Time Attack", "Beat the 90s clock using speed pads & time freeze orbs"),
    SURVIVAL("Survival", "Zero passive regen — scavenge crystals, potions and shields"),
    TREASURE_HUNT("Treasure Hunt", "High density of rare divine relics, gems & secret split routes"),
    DAILY_CHALLENGE("Daily Challenge", "Seeded daily run with bonus gem & XP rewards")
}

enum class ItemType(val displayName: String, val color: FloatArray, val isRecovery: Boolean = false) {
    GOLDEN_ORB("Energy Orb", floatArrayOf(1.0f, 0.82f, 0.18f)),
    BLUE_CRYSTAL("Blue Crystal", floatArrayOf(0.18f, 0.78f, 1.0f)),
    PURPLE_GEM("Purple Gem", floatArrayOf(0.78f, 0.28f, 1.0f)),
    RAINBOW_CORE("Rainbow Core", floatArrayOf(1.0f, 0.42f, 0.88f)),
    JETPACK("Jetpack", floatArrayOf(1.0f, 0.52f, 0.12f)),
    ENERGY_SHIELD("Energy Shield", floatArrayOf(0.24f, 0.88f, 1.0f), isRecovery = true),
    SPEED_SHOES("Speed Boost", floatArrayOf(0.25f, 1.0f, 0.45f)),
    POWER_GLOVES("Double Damage", floatArrayOf(1.0f, 0.30f, 0.25f)),
    HEALTH_POTION("Health Crystal", floatArrayOf(0.15f, 1.0f, 0.52f), isRecovery = true),
    ARMOR_CRYSTAL("Armor Core", floatArrayOf(0.35f, 0.72f, 1.0f), isRecovery = true),
    REGEN_CORE("Regeneration Core", floatArrayOf(0.45f, 1.0f, 0.65f), isRecovery = true),
    MINI_DRONE("Mini Drone", floatArrayOf(0.95f, 0.85f, 0.25f)),
    UFO_TRANSFORM("UFO Transform", floatArrayOf(0.55f, 0.35f, 1.0f)),
    TIME_FREEZE("Time Freeze", floatArrayOf(0.55f, 0.96f, 1.0f)),
    INVINCIBILITY("Invincibility", floatArrayOf(1.0f, 0.94f, 0.38f), isRecovery = true),
    MISSILE_PACK("Missile Pack", floatArrayOf(1.0f, 0.45f, 0.12f)),
    WEAPON_UPGRADE("Weapon Upgrade", floatArrayOf(0.12f, 0.95f, 0.72f)),
    MAGNET_CORE("Magnet Core", floatArrayOf(0.35f, 0.65f, 1.0f)),
    DIVINE_RELIC("Rare Divine Item", floatArrayOf(1.0f, 0.88f, 0.32f), isRecovery = true),
    HOVERBIKE("Hoverbike Turbo", floatArrayOf(0.0f, 0.96f, 1.0f))
}

enum class EnemyTier { LIGHT, HEAVY, ELITE }

enum class EnemyType(
    val displayName: String,
    val tier: EnemyTier,
    val maxHp: Float,
    val damage: Float,
    val color: FloatArray,
    val accentColor: FloatArray,
    val scale: Float = 1.0f,
    val isFlying: Boolean = false
) {
    // Tier 1: Light (6)
    COMBAT_DRONE("Combat Drone", EnemyTier.LIGHT, 38f, 12f, floatArrayOf(0.22f, 0.78f, 0.98f), floatArrayOf(0.0f, 0.95f, 1.0f), 0.95f, isFlying = true),
    ROBOTIC_WOLF("Robotic Wolf", EnemyTier.LIGHT, 48f, 14f, floatArrayOf(0.75f, 0.28f, 0.42f), floatArrayOf(1.0f, 0.32f, 0.45f), 1.0f),
    MECH_SPIDER("Mechanical Spider", EnemyTier.LIGHT, 50f, 13f, floatArrayOf(0.28f, 0.34f, 0.46f), floatArrayOf(1.0f, 0.55f, 0.12f), 1.05f),
    ARMORED_SOLDIER("Armored Soldier", EnemyTier.LIGHT, 55f, 14f, floatArrayOf(0.32f, 0.48f, 0.68f), floatArrayOf(0.25f, 0.95f, 0.85f), 1.0f),
    ENERGY_BEAST("Energy Beast", EnemyTier.LIGHT, 58f, 15f, floatArrayOf(0.62f, 0.24f, 0.88f), floatArrayOf(0.95f, 0.35f, 1.0f), 1.05f),
    CRYSTAL_CREATURE("Crystal Creature", EnemyTier.LIGHT, 62f, 15f, floatArrayOf(0.24f, 0.82f, 0.68f), floatArrayOf(0.45f, 1.0f, 0.88f), 1.05f, isFlying = true),

    // Tier 2: Heavy (6)
    HEAVY_MECHA_SOLDIER("Heavy Mecha Soldier", EnemyTier.HEAVY, 108f, 20f, floatArrayOf(0.82f, 0.44f, 0.18f), floatArrayOf(1.0f, 0.68f, 0.15f), 1.25f),
    ARMORED_GUARDIAN("Armored Guardian", EnemyTier.HEAVY, 125f, 22f, floatArrayOf(0.28f, 0.42f, 0.58f), floatArrayOf(0.20f, 0.88f, 1.0f), 1.30f),
    MECH_CENTAUR("Mechanical Centaur", EnemyTier.HEAVY, 132f, 23f, floatArrayOf(0.68f, 0.24f, 0.24f), floatArrayOf(1.0f, 0.52f, 0.18f), 1.32f),
    CYBERNETIC_BEAST("Giant Cybernetic Beast", EnemyTier.HEAVY, 140f, 24f, floatArrayOf(0.22f, 0.24f, 0.34f), floatArrayOf(1.0f, 0.22f, 0.48f), 1.38f),
    COMBAT_WALKER("Combat Walker", EnemyTier.HEAVY, 128f, 22f, floatArrayOf(0.45f, 0.50f, 0.58f), floatArrayOf(1.0f, 0.78f, 0.20f), 1.35f),
    FLYING_HEAVY_MECHA("Flying Heavy Mecha", EnemyTier.HEAVY, 118f, 21f, floatArrayOf(0.24f, 0.36f, 0.56f), floatArrayOf(0.0f, 0.92f, 1.0f), 1.28f, isFlying = true),

    // Tier 3: Elite (5)
    MECHA_KNIGHT("Advanced Mecha Knight", EnemyTier.ELITE, 195f, 28f, floatArrayOf(0.26f, 0.28f, 0.42f), floatArrayOf(0.85f, 0.32f, 1.0f), 1.48f),
    GIANT_MECH_GUARDIAN("Giant Mech Guardian", EnemyTier.ELITE, 225f, 30f, floatArrayOf(0.36f, 0.24f, 0.22f), floatArrayOf(1.0f, 0.40f, 0.14f), 1.58f),
    DIVINE_WARRIOR("Divine Warrior", EnemyTier.ELITE, 210f, 28f, floatArrayOf(0.88f, 0.82f, 0.64f), floatArrayOf(1.0f, 0.86f, 0.30f), 1.48f),
    CELESTIAL_SENTINEL("Celestial Sentinel", EnemyTier.ELITE, 218f, 29f, floatArrayOf(0.76f, 0.84f, 0.96f), floatArrayOf(0.30f, 0.95f, 1.0f), 1.50f, isFlying = true),
    WINGED_GUARDIAN("Giant Winged Guardian", EnemyTier.ELITE, 245f, 32f, floatArrayOf(0.92f, 0.86f, 0.74f), floatArrayOf(1.0f, 0.72f, 0.22f), 1.64f, isFlying = true);

    companion object {
        fun forDifficulty(tierRoll: Float, world: WorldId): EnemyType {
            val pool = when {
                tierRoll < 0.52f -> entries.filter { it.tier == EnemyTier.LIGHT }
                tierRoll < 0.85f -> entries.filter { it.tier == EnemyTier.HEAVY }
                else -> entries.filter { it.tier == EnemyTier.ELITE }
            }
            val divineBias = world.arenaStyle == ArenaStyle.GODDESS_TEMPLE
            val filtered = if (divineBias && tierRoll >= 0.85f) {
                listOf(DIVINE_WARRIOR, CELESTIAL_SENTINEL, WINGED_GUARDIAN)
            } else pool
            return filtered[((tierRoll * 100f).toInt().coerceAtLeast(0)) % filtered.size]
        }
    }
}

enum class BossType(
    val displayName: String,
    val subtitle: String,
    val maxHp: Float,
    val primaryColor: FloatArray,
    val glowColor: FloatArray,
    val arenaStyle: ArenaStyle
) {
    TITAN_MECHA(
        "TITAN MECHA", "Colossal Assault Behemoth", 1550f,
        floatArrayOf(0.24f, 0.28f, 0.36f), floatArrayOf(1.0f, 0.34f, 0.14f), ArenaStyle.MECHA_CITY
    ),
    DIVINE_GODDESS(
        "THE DIVINE GODDESS", "Sovereign of the Sky Temple", 1850f,
        floatArrayOf(0.94f, 0.86f, 0.74f), floatArrayOf(1.0f, 0.82f, 0.28f), ArenaStyle.GODDESS_TEMPLE
    ),
    TITAN_ROBOT(
        "Titan Vanguard", "Armored Siege Unit", 1050f,
        floatArrayOf(0.28f, 0.34f, 0.45f), floatArrayOf(1.0f, 0.32f, 0.14f), ArenaStyle.MECHA_CITY
    ),
    GIANT_SLIME(
        "Crystal Colossus", "Resonant Slime Monarch", 980f,
        floatArrayOf(0.18f, 0.88f, 0.44f), floatArrayOf(0.45f, 1.0f, 0.65f), ArenaStyle.CRYSTAL_SANCTUM
    ),
    SHADOW_BEAST(
        "Shadow Beast", "Abyssal Hunter", 1120f,
        floatArrayOf(0.16f, 0.14f, 0.24f), floatArrayOf(0.82f, 0.18f, 1.0f), ArenaStyle.CRYSTAL_SANCTUM
    ),
    MECHA_DRAGON(
        "Mecha Dragon", "Thermal Sky Wyrm", 1320f,
        floatArrayOf(0.68f, 0.18f, 0.18f), floatArrayOf(1.0f, 0.65f, 0.10f), ArenaStyle.INFERNO_CORE
    ),
    COSMIC_GUARDIAN(
        "Cosmic Guardian", "Orbital Archon", 1520f,
        floatArrayOf(0.20f, 0.26f, 0.55f), floatArrayOf(0.0f, 0.95f, 1.0f), ArenaStyle.MECHA_CITY
    )
}

enum class BossAttackKind(val label: String, val jumpToDodge: Boolean = false) {
    NONE(""),
    // Titan Mecha (7)
    MECHA_GROUND_SLAM("GROUND SLAM", jumpToDodge = true),
    MECHA_SHOULDER_CANNON("SHOULDER CANNON"),
    MECHA_GUIDED_MISSILE("GUIDED MISSILES"),
    MECHA_ENERGY_BEAM("CORE LASER BEAM"),
    MECHA_ARM_SWEEP("MECHANICAL SWEEP", jumpToDodge = true),
    MECHA_SUMMON_DRONE("DEPLOY DRONES"),
    MECHA_GIANT_SHOCKWAVE("SHOCKWAVE SURGE", jumpToDodge = true),
    // Divine Goddess (7)
    GODDESS_CELESTIAL_BEAM("CELESTIAL BEAM"),
    GODDESS_HOLY_RAIN("HOLY LIGHT RAIN"),
    GODDESS_ENERGY_SPHERE("SOLAR SPHERE"),
    GODDESS_WINGS_EXPLOSION("DIVINE WINGS BURST", jumpToDodge = true),
    GODDESS_SUMMON_GUARDIANS("LIGHT GUARDIANS"),
    GODDESS_CIRCULAR_WAVE("RADIANT WAVE", jumpToDodge = true),
    GODDESS_LIGHT_SPEAR("DIVINE LIGHT SPEAR")
}

enum class GameplayEvent(val title: String) {
    NONE(""),
    DRONE_SWARM("DRONE SWARM INBOUND"),
    AMBUSH("ELITE AMBUSH"),
    FALLING_DEBRIS("FALLING DEBRIS"),
    TRACK_COLLAPSE("TRACK COLLAPSE!"),
    ENEMY_CONVOY("ARMORED CONVOY"),
    GIANT_ROBOT("GIANT WALKER DETECTED"),
    ENERGY_STORM("ENERGY STORM"),
    BONUS_ZONE("BONUS LOOT ZONE"),
    SECRET_ROUTE("SECRET ROUTE AHEAD"),
    MINI_BOSS("ELITE GUARDIAN CHALLENGE")
}

enum class SpecialSection(val title: String) {
    STANDARD(""),
    HIGH_SPEED_CHASE("HIGH-SPEED CHASE"),
    BOSS_PURSUIT("BOSS PURSUIT"),
    COMBAT_ARENA("COMBAT ARENA"),
    TUNNEL_ESCAPE("TUNNEL ESCAPE"),
    FALLING_TRACK_ESCAPE("COLLAPSING BRIDGE"),
    AERIAL_COMBAT("AERIAL COMBAT")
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
    val shadowQuality: Int = 2, // 0=Off, 1=512, 2=1024, 3=1536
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
    val fpsLimit: Int = 60
) {
    companion object {
        fun forPreset(preset: GraphicsPreset): GraphicsConfig = when (preset) {
            GraphicsPreset.LOW -> GraphicsConfig(
                preset, 0.65f, 0, 0, bloom = false, volumetricEffects = false,
                godRays = false, reflections = false, antiAliasing = false,
                particleDensity = 0.35f, motionBlur = false, depthOfField = false,
                lodDistance = 75f, maxDynamicLights = 2, fpsLimit = 30
            )
            GraphicsPreset.MEDIUM -> GraphicsConfig(
                preset, 0.78f, 1, 1, bloom = true, volumetricEffects = false,
                godRays = false, reflections = false, antiAliasing = false,
                particleDensity = 0.60f, motionBlur = false, depthOfField = false,
                lodDistance = 95f, maxDynamicLights = 4, fpsLimit = 60
            )
            GraphicsPreset.HIGH -> GraphicsConfig(
                preset, 0.90f, 2, 2, bloom = true, volumetricEffects = true,
                godRays = true, reflections = true, antiAliasing = true,
                particleDensity = 0.85f, motionBlur = true, depthOfField = false,
                lodDistance = 120f, maxDynamicLights = 6, fpsLimit = 60
            )
            GraphicsPreset.ULTRA -> GraphicsConfig(
                preset, 1.0f, 3, 2, bloom = true, volumetricEffects = true,
                godRays = true, reflections = true, antiAliasing = true,
                particleDensity = 1.0f, motionBlur = true, depthOfField = true,
                lodDistance = 145f, maxDynamicLights = 8, fpsLimit = 60
            )
            GraphicsPreset.CINEMATIC -> GraphicsConfig(
                preset, 1.0f, 3, 2, bloom = true, volumetricEffects = true,
                godRays = true, reflections = true, antiAliasing = true,
                particleDensity = 1.25f, motionBlur = true, depthOfField = true,
                lodDistance = 160f, maxDynamicLights = 8, fpsLimit = 60
            )
            GraphicsPreset.AUTO -> GraphicsConfig(
                preset, 0.88f, 2, 2, bloom = true, volumetricEffects = true,
                godRays = true, reflections = true, antiAliasing = true,
                particleDensity = 0.85f, motionBlur = true, depthOfField = false,
                lodDistance = 120f, maxDynamicLights = 6, fpsLimit = 60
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
    EVADE("EVADING"),
    COMBAT("COMBAT"),
    LOCK_ON("LOCK-ON WEAK POINT"),
    SECRET_ROUTE("SECRET ROUTE"),
    RECOVERY("RECOVERING"),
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
    val critCountRun: Int = 0,
    val lastCritTimer: Float = 0f,
    val weapon: WeaponType = WeaponType.PLASMA_BLASTER,
    val skillCharge: Float = 1f,
    val dashCooldown: Float = 0f,
    val activeShieldTime: Float = 0f,
    val hoverbikeTime: Float = 0f,
    val petName: String = "",
    val petShieldReady: Boolean = false,
    val activePowerLabel: String = "",
    val bossActive: Boolean = false,
    val bossName: String = "",
    val bossSubtitle: String = "",
    val bossHealth: Float = 0f,
    val bossMaxHealth: Float = 1f,
    val bossPhase: Int = 1,
    val bossAttackWarning: String = "",
    val bossIntroBanner: String = "",
    val lockOnActive: Boolean = false,
    val weakPointLock: Boolean = false,
    val trackSectionLabel: String = "",
    val activeEventLabel: String = "",
    val specialSectionLabel: String = "",
    val world: WorldId = WorldId.NEON_CYBER_CITY,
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
