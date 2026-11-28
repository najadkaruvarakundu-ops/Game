package com.example.engine

import com.example.data.BuiltHouseTier
import com.example.data.GameCatalog
import com.example.data.HatStyle
import com.example.data.MissionDefinition
import com.example.data.OwnedProperty
import com.example.data.OwnedVehicle
import com.example.data.PlayerProfile
import com.example.data.VehicleModelKey
import com.example.data.WorldZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class HudTelemetry(
    val playerX: Float = -72f,
    val playerZ: Float = 12f,
    val playerYawRad: Float = 0f,
    val currentZone: WorldZone = WorldZone.VILLAGE,
    val inVehicle: Boolean = false,
    val activeVehicleName: String = "",
    val speedKmh: Int = 0,
    val timeOfDayHours: Float = 9.5f,
    val nearbyActionLabel: String? = null,
    val nearbyVehicleId: String? = null,
    val nearbyPropertyLotId: String? = null,
    val activeMissionTitle: String? = null,
    val activeCheckpointLabel: String? = null,
    val checkpointDistanceMeters: Int = 0,
    val missionTimeRemainingSec: Int? = null,
    val checkpointIndex: Int = 0,
    val checkpointTotal: Int = 0,
    val activeMissionTargetX: Float? = null,
    val activeMissionTargetZ: Float? = null
)

data class PlayerVisualAppearance(
    val shirtColor: RgbaColor = RgbaColor.fromHex("#E86A33"),
    val pantsColor: RgbaColor = RgbaColor.fromHex("#283655"),
    val skinTone: RgbaColor = RgbaColor.fromHex("#C68642"),
    val hatStyle: HatStyle = HatStyle.NONE
)

class GameWorldState {
    private val lock = Any()

    // Static world geometry
    val groundPatches: List<GroundPatch> = WorldSceneBuilder.buildGroundPatches()
    val staticBuildings: List<StaticBuilding> = WorldSceneBuilder.buildStaticBuildings()
    val trees: List<WorldTree> = WorldSceneBuilder.buildTrees()
    val streetLamps: List<StreetLamp> = WorldSceneBuilder.buildStreetLamps()
    private val colliders: List<ColliderBox> = WorldSceneBuilder.buildStaticColliders(staticBuildings)

    // Dynamic world entities
    val trafficVehicles: MutableList<TrafficVehicle> = WorldSceneBuilder.buildInitialTraffic()
    val worldVehicles: MutableList<WorldVehicleState> = WorldSceneBuilder.buildDefaultWorldVehicles()
    @Volatile
    var dynamicProperties: List<DynamicPropertyVisual> = WorldSceneBuilder.buildDefaultDynamicProperties()
        private set

    // Player physical state
    var playerX: Float = WorldZone.VILLAGE.spawnX
    var playerY: Float = 0f
    var playerZ: Float = WorldZone.VILLAGE.spawnZ
    var playerVelY: Float = 0f
    var playerYawRad: Float = 0f
    var walkAnimPhase: Float = 0f
    var currentMoveSpeed: Float = 0f
    var appearance: PlayerVisualAppearance = PlayerVisualAppearance()

    // Driving state
    var activeVehicleId: String? = null

    // Third-person camera state
    var cameraYawRad: Float = 0f
    var cameraPitchRad: Float = 0.34f
    var cameraDistance: Float = 11.5f
    var cameraSensitivity: Float = 1.0f

    // Input controls (updated from Compose UI / keyboard)
    @Volatile var joyX: Float = 0f
    @Volatile var joyY: Float = 0f
    @Volatile var sprintEnabled: Boolean = false
    @Volatile var boostPressed: Boolean = false
    @Volatile var brakePressed: Boolean = false
    @Volatile private var jumpRequested: Boolean = false

    // Day/Night & graphics settings
    @Volatile var timeOfDayHours: Float = 10.0f // 0..24
    @Volatile var autoDayNightCycle: Boolean = true
    @Volatile var shadowsEnabled: Boolean = true
    @Volatile var fogEnabled: Boolean = true
    @Volatile var trafficEnabled: Boolean = true

    // Active Mission state
    private var activeMission: MissionDefinition? = null
    private var activeCheckpointIdx: Int = 0
    private var missionTimerSec: Float = 0f
    var beaconPulseTime: Float = 0f
        private set

    // Callbacks back to ViewModel
    var onZoneEntered: ((WorldZone) -> Unit)? = null
    var onMissionCompleted: ((MissionDefinition) -> Unit)? = null
    var onMissionFailed: ((MissionDefinition) -> Unit)? = null
    var onMissionCheckpointReached: ((String, Int, Int) -> Unit)? = null

    private var lastReportedZone: WorldZone = WorldZone.VILLAGE

    fun setJoystick(x: Float, y: Float) {
        joyX = x.coerceIn(-1f, 1f)
        joyY = y.coerceIn(-1f, 1f)
    }

    fun requestJump() {
        jumpRequested = true
    }

    fun rotateCamera(deltaYawPx: Float, deltaPitchPx: Float) {
        synchronized(lock) {
            val scale = 0.0055f * cameraSensitivity
            cameraYawRad -= deltaYawPx * scale
            cameraPitchRad = (cameraPitchRad + deltaPitchPx * scale * 0.7f).coerceIn(0.14f, 1.05f)
        }
    }

    fun resetCameraBehindPlayer() {
        synchronized(lock) {
            val targetYaw = activeVehicle()?.yawRad ?: playerYawRad
            cameraYawRad = targetYaw
            cameraPitchRad = 0.34f
        }
    }

    fun applyProfile(profile: PlayerProfile, teleportToSaved: Boolean) {
        synchronized(lock) {
            appearance = PlayerVisualAppearance(
                shirtColor = RgbaColor.fromHex(profile.shirtColor),
                pantsColor = RgbaColor.fromHex(profile.pantsColor),
                skinTone = RgbaColor.fromHex(profile.skinTone),
                hatStyle = HatStyle.safeValueOf(profile.hatStyle)
            )
            if (teleportToSaved) {
                activeVehicleId = null
                playerX = profile.posX.toFloat().coerceIn(-132f, 132f)
                playerZ = profile.posZ.toFloat().coerceIn(-132f, 132f)
                playerY = 0f
                playerVelY = 0f
                lastReportedZone = WorldSceneBuilder.detectZone(playerX, playerZ)
            }
        }
    }

    fun syncOwnedProperties(ownedList: List<OwnedProperty>) {
        val byCatalog = ownedList.associateBy { it.catalogId }
        val updated = GameCatalog.propertyLots.map { lot ->
            val owned = byCatalog[lot.catalogId]
            if (owned != null) {
                DynamicPropertyVisual(
                    catalogId = lot.catalogId,
                    name = owned.propertyName,
                    x = lot.worldX,
                    z = lot.worldZ,
                    owned = true,
                    builtTier = BuiltHouseTier.safeValueOf(owned.builtHouseTier),
                    wallColor = RgbaColor.fromHex(owned.wallColor),
                    roofColor = RgbaColor.fromHex(owned.roofColor),
                    gardenEnabled = owned.gardenEnabled,
                    garageEnabled = owned.garageEnabled
                )
            } else {
                DynamicPropertyVisual(
                    catalogId = lot.catalogId,
                    name = lot.name,
                    x = lot.worldX,
                    z = lot.worldZ,
                    owned = false,
                    builtTier = lot.initialTier,
                    wallColor = RgbaColor.fromHex(lot.defaultWallHex),
                    roofColor = RgbaColor.fromHex(lot.defaultRoofHex),
                    gardenEnabled = false,
                    garageEnabled = false
                )
            }
        }
        dynamicProperties = updated
    }

    fun syncOwnedVehicles(ownedVehicles: List<OwnedVehicle>) {
        synchronized(lock) {
            for (ov in ownedVehicles) {
                val existing = worldVehicles.firstOrNull { it.id == ov.id }
                val model = VehicleModelKey.safeValueOf(ov.modelKey)
                val paint = RgbaColor.fromHex(ov.paintColor)
                val accent = RgbaColor.fromHex(ov.accentColor)
                if (existing != null) {
                    existing.nickname = ov.nickname
                    existing.paintColor = paint
                    existing.accentColor = accent
                    existing.speedUpgrade = ov.speedUpgrade.toInt().coerceIn(1, 5)
                } else {
                    val zone = WorldZone.safeValueOf(ov.parkedZone)
                    worldVehicles += WorldVehicleState(
                        id = ov.id,
                        modelKey = model,
                        nickname = ov.nickname,
                        x = (zone.spawnX + 6f).coerceIn(-126f, 126f),
                        z = (zone.spawnZ + 5f).coerceIn(-126f, 126f),
                        yawRad = 0f,
                        paintColor = paint,
                        accentColor = accent,
                        speedUpgrade = ov.speedUpgrade.toInt().coerceIn(1, 5),
                        isOwned = true
                    )
                }
            }
        }
    }

    fun spawnVehicleNearPlayer(ownedVehicle: OwnedVehicle) {
        synchronized(lock) {
            val model = VehicleModelKey.safeValueOf(ownedVehicle.modelKey)
            val spawnX = (playerX + sin(playerYawRad) * 5.5f).coerceIn(-130f, 130f)
            val spawnZ = (playerZ + cos(playerYawRad) * 5.5f).coerceIn(-130f, 130f)
            val existing = worldVehicles.firstOrNull { it.id == ownedVehicle.id }
            if (existing != null) {
                existing.x = spawnX
                existing.z = spawnZ
                existing.yawRad = playerYawRad
                existing.speed = 0f
                existing.nickname = ownedVehicle.nickname
                existing.paintColor = RgbaColor.fromHex(ownedVehicle.paintColor)
                existing.accentColor = RgbaColor.fromHex(ownedVehicle.accentColor)
                existing.speedUpgrade = ownedVehicle.speedUpgrade.toInt().coerceIn(1, 5)
            } else {
                worldVehicles += WorldVehicleState(
                    id = ownedVehicle.id,
                    modelKey = model,
                    nickname = ownedVehicle.nickname,
                    x = spawnX,
                    z = spawnZ,
                    yawRad = playerYawRad,
                    paintColor = RgbaColor.fromHex(ownedVehicle.paintColor),
                    accentColor = RgbaColor.fromHex(ownedVehicle.accentColor),
                    speedUpgrade = ownedVehicle.speedUpgrade.toInt().coerceIn(1, 5),
                    isOwned = true
                )
            }
        }
    }

    fun teleportTo(x: Float, z: Float) {
        synchronized(lock) {
            activeVehicleId = null
            playerX = x.coerceIn(-132f, 132f)
            playerZ = z.coerceIn(-132f, 132f)
            playerY = 0f
            playerVelY = 0f
            cameraYawRad = playerYawRad
            val zone = WorldSceneBuilder.detectZone(playerX, playerZ)
            if (zone != lastReportedZone) {
                lastReportedZone = zone
                onZoneEntered?.invoke(zone)
            }
        }
    }

    fun startMission(mission: MissionDefinition) {
        synchronized(lock) {
            activeMission = mission
            activeCheckpointIdx = 0
            missionTimerSec = mission.timeLimitSeconds?.toFloat() ?: 0f
        }
    }

    fun cancelMission() {
        synchronized(lock) {
            activeMission = null
            activeCheckpointIdx = 0
            missionTimerSec = 0f
        }
    }

    fun triggerInteract(onOpenPropertyLot: (String) -> Unit): String? {
        synchronized(lock) {
            val currentVeh = activeVehicle()
            if (currentVeh != null) {
                // Exit vehicle safely to the left side
                currentVeh.speed *= 0.25f
                playerX = (currentVeh.x - cos(currentVeh.yawRad) * 2.8f).coerceIn(-134f, 134f)
                playerZ = (currentVeh.z + sin(currentVeh.yawRad) * 2.8f).coerceIn(-134f, 134f)
                playerY = 0f
                playerVelY = 0f
                activeVehicleId = null
                return "Exited ${currentVeh.nickname}"
            }

            // Check nearby vehicle first
            val nearVeh = findNearestVehicle(6.5f)
            if (nearVeh != null) {
                activeVehicleId = nearVeh.id
                playerX = nearVeh.x
                playerZ = nearVeh.z
                playerY = 0f
                cameraYawRad = nearVeh.yawRad
                return "Driving ${nearVeh.nickname}"
            }

            // Check nearby property plot signpost
            val nearPlot = findNearestPropertyLot(12.5f)
            if (nearPlot != null) {
                onOpenPropertyLot(nearPlot.catalogId)
                return null
            }
            return null
        }
    }

    fun stepSimulation(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        var reachedZone: WorldZone? = null
        var completedMission: MissionDefinition? = null
        var failedMission: MissionDefinition? = null
        var checkpointEvent: Triple<String, Int, Int>? = null

        synchronized(lock) {
            beaconPulseTime += dt

            // Advance Day/Night cycle (1 full 24h game day ≈ 4 minutes real time)
            if (autoDayNightCycle) {
                timeOfDayHours = (timeOfDayHours + dt * 0.10f) % 24f
            }

            // Update AI Highway Traffic
            if (trafficEnabled) {
                for (car in trafficVehicles) {
                    car.z += car.laneDirZ * car.speed * dt
                    if (car.z > 136f) car.z = -136f
                    if (car.z < -136f) car.z = 136f
                }
            }

            val drivingVehicle = activeVehicle()
            if (drivingVehicle != null) {
                stepVehiclePhysics(drivingVehicle, dt)
                playerX = drivingVehicle.x
                playerZ = drivingVehicle.z
                playerY = 0f
                playerYawRad = drivingVehicle.yawRad
                currentMoveSpeed = abs(drivingVehicle.speed)

                // Gently follow behind vehicle when moving forward
                if (abs(drivingVehicle.speed) > 1.5f) {
                    val diff = wrapAngle(drivingVehicle.yawRad - cameraYawRad)
                    cameraYawRad += diff * (dt * 2.4f).coerceAtMost(1f)
                }
            } else {
                stepCharacterPhysics(dt)
            }

            // Detect Zone transitions
            val currentZone = WorldSceneBuilder.detectZone(playerX, playerZ)
            if (currentZone != lastReportedZone) {
                lastReportedZone = currentZone
                reachedZone = currentZone
            }

            // Update Mission timer & checkpoints
            val mission = activeMission
            if (mission != null) {
                if (mission.timeLimitSeconds != null) {
                    missionTimerSec -= dt
                    if (missionTimerSec <= 0f) {
                        failedMission = mission
                        activeMission = null
                    }
                }
                val cp = mission.checkpoints.getOrNull(activeCheckpointIdx)
                if (cp != null && failedMission == null) {
                    val dist = hypot(playerX - cp.x, playerZ - cp.z)
                    if (dist <= cp.radius) {
                        activeCheckpointIdx++
                        if (activeCheckpointIdx >= mission.checkpoints.size) {
                            completedMission = mission
                            activeMission = null
                        } else {
                            checkpointEvent = Triple(cp.label, activeCheckpointIdx, mission.checkpoints.size)
                        }
                    }
                }
            }
        }

        // Dispatch callbacks outside lock
        reachedZone?.let { onZoneEntered?.invoke(it) }
        checkpointEvent?.let { (label, idx, total) -> onMissionCheckpointReached?.invoke(label, idx, total) }
        completedMission?.let { onMissionCompleted?.invoke(it) }
        failedMission?.let { onMissionFailed?.invoke(it) }
    }

    private fun stepCharacterPhysics(dt: Float) {
        val inputMag = sqrt(joyX * joyX + joyY * joyY).coerceAtMost(1f)
        val maxSpeed = if (sprintEnabled) 13.5f else 7.6f

        if (inputMag > 0.06f) {
            // Camera-relative movement: forward is along (sin(camYaw), cos(camYaw))
            val forwardX = sin(cameraYawRad)
            val forwardZ = cos(cameraYawRad)
            val rightX = -cos(cameraYawRad)
            val rightZ = sin(cameraYawRad)

            val moveX = forwardX * joyY + rightX * joyX
            val moveZ = forwardZ * joyY + rightZ * joyX
            val moveLen = hypot(moveX, moveZ).coerceAtLeast(0.001f)
            val dirX = moveX / moveLen
            val dirZ = moveZ / moveLen

            val speed = maxSpeed * inputMag
            currentMoveSpeed = speed

            val nextX = (playerX + dirX * speed * dt).coerceIn(-134f, 134f)
            val nextZ = (playerZ + dirZ * speed * dt).coerceIn(-134f, 134f)
            resolveCollision(nextX, nextZ, radius = 0.9f)

            val targetYaw = atan2(dirX, dirZ)
            val angleDelta = wrapAngle(targetYaw - playerYawRad)
            playerYawRad += angleDelta * (dt * 11f).coerceAtMost(1f)

            walkAnimPhase += dt * (if (sprintEnabled) 13.5f else 8.8f) * inputMag
        } else {
            currentMoveSpeed *= (1f - dt * 10f).coerceAtLeast(0f)
        }

        // Jump & Gravity
        if (jumpRequested && playerY <= 0.01f) {
            playerVelY = 9.4f
            jumpRequested = false
        } else {
            jumpRequested = false
        }
        playerVelY -= 24.0f * dt
        playerY += playerVelY * dt
        if (playerY < 0f) {
            playerY = 0f
            playerVelY = 0f
        }
    }

    private fun stepVehiclePhysics(v: WorldVehicleState, dt: Float) {
        val upgradeBonus = 1f + (v.speedUpgrade - 1) * 0.12f
        val boostBonus = if (boostPressed) 1.32f else 1f
        val topSpeed = v.modelKey.baseTopSpeed * upgradeBonus * boostBonus
        val accel = v.modelKey.acceleration * upgradeBonus * (if (boostPressed) 1.4f else 1f)

        val throttle = if (brakePressed) -1f else joyY
        if (abs(throttle) > 0.05f) {
            if (throttle > 0f) {
                v.speed += throttle * accel * dt
            } else {
                val brakeForce = if (v.speed > 0f) accel * 2.1f else accel * 0.85f
                v.speed += throttle * brakeForce * dt
            }
        } else {
            // Natural rolling drag
            val drag = 9.5f * dt
            when {
                v.speed > drag -> v.speed -= drag
                v.speed < -drag -> v.speed += drag
                else -> v.speed = 0f
            }
        }
        v.speed = v.speed.coerceIn(-topSpeed * 0.42f, topSpeed)

        // Steering scales smoothly with vehicle velocity
        val speedFactor = (abs(v.speed) / 5.0f).coerceIn(0f, 1f)
        val reverseFlip = if (v.speed >= -0.1f) 1f else -1f
        v.steerAngle = -joyX * 0.6f
        v.yawRad -= joyX * v.modelKey.turnRate * speedFactor * reverseFlip * dt

        val dirX = sin(v.yawRad)
        val dirZ = cos(v.yawRad)
        val nextX = (v.x + dirX * v.speed * dt).coerceIn(-132f, 132f)
        val nextZ = (v.z + dirZ * v.speed * dt).coerceIn(-132f, 132f)

        val prevX = v.x
        val prevZ = v.z
        val resolved = resolvePointAgainstColliders(nextX, nextZ, radius = 2.0f)
        v.x = resolved.first
        v.z = resolved.second
        if (abs(v.x - nextX) > 0.05f || abs(v.z - nextZ) > 0.05f) {
            v.speed *= 0.45f
        }
        val movedDist = hypot(v.x - prevX, v.z - prevZ)
        v.wheelSpin += movedDist * (if (v.speed >= 0f) 2.2f else -2.2f)
    }

    private fun resolveCollision(targetX: Float, targetZ: Float, radius: Float) {
        val resolved = resolvePointAgainstColliders(targetX, targetZ, radius)
        playerX = resolved.first
        playerZ = resolved.second
    }

    private fun resolvePointAgainstColliders(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var rx = x
        var rz = z
        for (c in colliders) {
            val closestX = rx.coerceIn(c.minX, c.maxX)
            val closestZ = rz.coerceIn(c.minZ, c.maxZ)
            val dx = rx - closestX
            val dz = rz - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < radius * radius) {
                if (distSq > 0.0001f) {
                    val dist = sqrt(distSq)
                    val push = radius - dist
                    rx += (dx / dist) * push
                    rz += (dz / dist) * push
                } else {
                    // Inside box: push out along nearest edge
                    val dLeft = abs(rx - c.minX)
                    val dRight = abs(c.maxX - rx)
                    val dTop = abs(rz - c.minZ)
                    val dBottom = abs(c.maxZ - rz)
                    val minD = minOf(dLeft, dRight, dTop, dBottom)
                    when (minD) {
                        dLeft -> rx = c.minX - radius
                        dRight -> rx = c.maxX + radius
                        dTop -> rz = c.minZ - radius
                        else -> rz = c.maxZ + radius
                    }
                }
            }
        }
        return Pair(rx, rz)
    }

    fun activeVehicle(): WorldVehicleState? {
        val id = activeVehicleId ?: return null
        return worldVehicles.firstOrNull { it.id == id }
    }

    private fun findNearestVehicle(maxDist: Float): WorldVehicleState? {
        var best: WorldVehicleState? = null
        var bestDist = maxDist
        for (v in worldVehicles) {
            val d = hypot(v.x - playerX, v.z - playerZ)
            if (d < bestDist) {
                bestDist = d
                best = v
            }
        }
        return best
    }

    private fun findNearestPropertyLot(maxDist: Float): DynamicPropertyVisual? {
        var best: DynamicPropertyVisual? = null
        var bestDist = maxDist
        for (p in dynamicProperties) {
            val d = hypot(p.x - playerX, p.z - playerZ)
            if (d < bestDist) {
                bestDist = d
                best = p
            }
        }
        return best
    }

    fun getCurrentCheckpointCoords(): Pair<Float, Float>? {
        synchronized(lock) {
            val cp = activeMission?.checkpoints?.getOrNull(activeCheckpointIdx) ?: return null
            return Pair(cp.x, cp.z)
        }
    }

    fun snapshotTelemetry(): HudTelemetry {
        synchronized(lock) {
            val veh = activeVehicle()
            val nearVeh = if (veh == null) findNearestVehicle(6.5f) else null
            val nearProp = if (veh == null && nearVeh == null) findNearestPropertyLot(12.5f) else null
            val actionLabel = when {
                veh != null -> "Exit"
                nearVeh != null -> "Drive"
                nearProp != null -> if (nearProp.owned) "Customize" else "Inspect"
                else -> null
            }

            val mission = activeMission
            val cp = mission?.checkpoints?.getOrNull(activeCheckpointIdx)
            val cpDist = if (cp != null) hypot(playerX - cp.x, playerZ - cp.z).toInt() else 0

            return HudTelemetry(
                playerX = playerX,
                playerZ = playerZ,
                playerYawRad = playerYawRad,
                currentZone = WorldSceneBuilder.detectZone(playerX, playerZ),
                inVehicle = veh != null,
                activeVehicleName = veh?.nickname ?: "",
                speedKmh = if (veh != null) (abs(veh.speed) * 3.6f).toInt() else (currentMoveSpeed * 3.6f).toInt(),
                timeOfDayHours = timeOfDayHours,
                nearbyActionLabel = actionLabel,
                nearbyVehicleId = nearVeh?.id,
                nearbyPropertyLotId = nearProp?.catalogId,
                activeMissionTitle = mission?.title,
                activeCheckpointLabel = cp?.label,
                checkpointDistanceMeters = cpDist,
                missionTimeRemainingSec = if (mission?.timeLimitSeconds != null) missionTimerSec.toInt().coerceAtLeast(0) else null,
                checkpointIndex = activeCheckpointIdx + 1,
                checkpointTotal = mission?.checkpoints?.size ?: 0,
                activeMissionTargetX = cp?.x,
                activeMissionTargetZ = cp?.z
            )
        }
    }

    fun <T> withLock(block: GameWorldState.() -> T): T = synchronized(lock) { block() }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI) r -= (2.0 * PI).toFloat()
        while (r < -PI) r += (2.0 * PI).toFloat()
        return r
    }
}
