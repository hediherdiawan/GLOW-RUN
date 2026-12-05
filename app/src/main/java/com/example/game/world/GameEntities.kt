package com.example.game.world

import com.example.game.model.BossAttackKind
import com.example.game.model.BossType
import com.example.game.model.EnemyType
import com.example.game.model.ItemType

enum class ObstacleKind {
    // 14 Core 3D Obstacles
    MECHANICAL_GATE,      // Giant sliding/opening gate across lane(s)
    INDUSTRIAL_CONTAINER, // Heavy armored cargo container (jump or dodge)
    ROBOTIC_CRUSHER,      // Vertical slamming hydraulic press
    HYDRAULIC_HAMMER,     // Swinging overhead hammer pendulum
    ROTATING_BLADES,      // Spinning saw blade assembly
    LASER_GATE,           // Vertical laser barrier
    ENERGY_BARRIER,       // High beam (slide under!)
    FALLING_STRUCTURE,    // Falling metal truss / rock with ground warning ring
    COLLAPSING_BRIDGE,    // Fracturing floor trap that drops away
    MECHANICAL_PILLAR,    // Towering industrial pillar
    ARMORED_WRECKAGE,     // Destructible shattered mech hull
    FLOATING_CRYSTAL,     // Rotating hazardous crystal spire
    ENERGY_RING,          // Giant rotating plasma ring hazard
    SECURITY_TURRET,      // Animated turret that locks and fires

    // Parkour Traversal Elements
    RAMP,
    MOVING_PLATFORM,
    WALL_RUN_PANEL,
    ZIPLINE_RAIL,
    GRAPPLE_ANCHOR;

    companion object {
        // Legacy aliases for test/code clarity
        val LOW_BARRIER = INDUSTRIAL_CONTAINER
        val HIGH_BEAM = ENERGY_BARRIER
        val MOVING_BLOCK = MECHANICAL_GATE
        val FALLING_ROCK = FALLING_STRUCTURE
        val FLOOR_TRAP = COLLAPSING_BRIDGE
    }
}

class ObstacleEntity {
    var active = false
    var kind = ObstacleKind.INDUSTRIAL_CONTAINER
    var branchIndex = 1 // 0=Left split, 1=Center, 2=Right split
    var x = 0f          // local lane X relative to branch centerline
    var y = 0f          // local height above track surface
    var z = 0f          // spline distance s along track
    var width = 1.4f
    var height = 1.2f
    var depth = 1.1f
    var vx = 0f
    var vy = 0f
    var baseX = 0f
    var phase = 0f
    var destructible = false
    var hp = 50f
    var turretCooldown = 1.4f
    var collapseTriggered = false
}

class CollectibleEntity {
    var active = false
    var type = ItemType.GOLDEN_ORB
    var branchIndex = 1
    var x = 0f
    var y = 0.85f
    var z = 0f // spline distance s
    var spin = 0f
    var bobPhase = 0f
}

class EnemyEntity {
    var active = false
    var type = EnemyType.COMBAT_DRONE
    var branchIndex = 1
    var x = 0f
    var y = 0f
    var z = 0f // spline distance s
    var vx = 0f
    var hp = 50f
    var maxHp = 50f
    var attackTimer = 1.2f
    var isCharging = false
    var freezeTimer = 0f
    var hitFlash = 0f
    var animPhase = 0f
    var turnYaw = 0f
    var deathTimer = 0f
    var isDying = false
}

class BossEntity {
    var active = false
    var type = BossType.TITAN_MECHA
    var x = 0f
    var y = 0f
    var z = 0f // spline distance s
    var hp = 1550f
    var maxHp = 1550f
    var phase = 1
    var introTimer = 0f
    var attackCooldown = 2.0f
    var activeAttack = 0
    var attackKind = BossAttackKind.NONE
    var attackTimer = 0f
    var targetLaneX = 0f
    var shockwaveRadius = 0f
    var weakPointExposed = true
    var armorStage = 0 // 0=full, 1=outer shoulder/torso detached, 2=core exposed
    var hitFlash = 0f
    var animTime = 0f
    var defeatSlowMoDone = false
}

class ProjectileEntity {
    var active = false
    var fromPlayer = true
    var x = 0f
    var y = 0f
    var z = 0f // spline distance s (or world when homing)
    var vx = 0f
    var vy = 0f
    var vz = 0f
    var damage = 20f
    var radius = 0.35f
    var splashRadius = 0f
    var isFreeze = false
    var isChain = false
    var isBeam = false
    var isMissile = false
    var isCrit = false
    var homingBoss = false
    var life = 2.0f
    var r = 0f
    var g = 0.95f
    var b = 1f
}

class ParticleEntity {
    var active = false
    var x = 0f
    var y = 0f
    var z = 0f
    var vx = 0f
    var vy = 0f
    var vz = 0f
    var size = 0.3f
    var life = 0f
    var maxLife = 0.5f
    var r = 1f
    var g = 1f
    var b = 1f
    var a = 1f
    var gravity = 0f
}

class PointLightEntity {
    var active = false
    var x = 0f
    var y = 0f
    var z = 0f
    var r = 1f
    var g = 1f
    var b = 1f
    var intensity = 1f
    var decay = 2.5f
}

class SceneryProp {
    var active = false
    var kind = 0 // 0=building/factory, 1=crystal/spire, 2=sky-pillar/waterfall/arch, 3=girder/ridge
    var x = 0f
    var y = 0f
    var z = 0f // spline distance s
    var sx = 1f
    var sy = 1f
    var sz = 1f
    var rotY = 0f
    var r = 1f
    var g = 1f
    var b = 1f
}
