package com.example.game.world

import com.example.game.model.BossType
import com.example.game.model.EnemyType
import com.example.game.model.ItemType

enum class ObstacleKind {
    LOW_BARRIER,      // Jump over
    HIGH_BEAM,        // Slide under
    LASER_GATE,       // Shifts or needs dash/lane dodge
    MOVING_BLOCK,     // Moves horizontally across lanes
    FALLING_ROCK,     // Drops from sky with shadow telegraph
    FLOOR_TRAP,       // Glowing spike/plasma pad on floor
    RAMP,             // Launch ramp to upper/secret parkour tier
    MOVING_PLATFORM,  // Elevated platform moving left/right
    WALL_RUN_PANEL,   // Glowing outer wall panel for wall running
    ZIPLINE_RAIL,     // Overhead glowing energy rail
    GRAPPLE_ANCHOR    // Floating grapple ring over hazard/chasm
}

class ObstacleEntity {
    var active = false
    var kind = ObstacleKind.LOW_BARRIER
    var x = 0f
    var y = 0f
    var z = 0f
    var width = 1.3f
    var height = 1.1f
    var depth = 1.0f
    var vx = 0f
    var vy = 0f
    var baseX = 0f
    var phase = 0f
    var destructible = false
    var hp = 40f
}

class CollectibleEntity {
    var active = false
    var type = ItemType.GOLDEN_ORB
    var x = 0f
    var y = 0.8f
    var z = 0f
    var spin = 0f
    var bobPhase = 0f
}

class EnemyEntity {
    var active = false
    var type = EnemyType.SMALL_ROBOT
    var x = 0f
    var y = 0f
    var z = 0f
    var vx = 0f
    var hp = 50f
    var maxHp = 50f
    var attackTimer = 1.2f
    var isCharging = false
    var freezeTimer = 0f
    var hitFlash = 0f
    var animPhase = 0f
}

class BossEntity {
    var active = false
    var type = BossType.TITAN_ROBOT
    var x = 0f
    var y = 0f
    var z = 0f
    var hp = 1000f
    var maxHp = 1000f
    var phase = 1
    var attackCooldown = 2.0f
    var activeAttack = 0 // 0=idle/move, 1=sweep laser, 2=meteor barrage, 3=plasma volley
    var attackTimer = 0f
    var targetLaneX = 0f
    var weakPointExposed = false
    var hitFlash = 0f
    var animTime = 0f
    var defeatSlowMoDone = false
}

class ProjectileEntity {
    var active = false
    var fromPlayer = true
    var x = 0f
    var y = 0f
    var z = 0f
    var vx = 0f
    var vy = 0f
    var vz = 0f
    var damage = 20f
    var radius = 0.35f
    var splashRadius = 0f
    var isFreeze = false
    var isChain = false
    var isBeam = false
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
    var kind = 0 // 0=pillar/tree, 1=crystal/spire, 2=arch/building, 3=ridge
    var x = 0f
    var y = 0f
    var z = 0f
    var sx = 1f
    var sy = 1f
    var sz = 1f
    var rotY = 0f
    var r = 1f
    var g = 1f
    var b = 1f
}
