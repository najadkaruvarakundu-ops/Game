package com.example.engine

import android.graphics.Color
import com.example.data.BuiltHouseTier
import com.example.data.GameCatalog
import com.example.data.VehicleModelKey
import com.example.data.WorldZone
import kotlin.math.abs

data class RgbaColor(val r: Float, val g: Float, val b: Float, val a: Float = 1f) {
    companion object {
        fun fromHex(hex: String, fallback: RgbaColor = RgbaColor(0.9f, 0.5f, 0.25f)): RgbaColor {
            return try {
                val parsed = Color.parseColor(hex)
                RgbaColor(
                    r = Color.red(parsed) / 255f,
                    g = Color.green(parsed) / 255f,
                    b = Color.blue(parsed) / 255f,
                    a = 1f
                )
            } catch (_: Exception) {
                fallback
            }
        }
    }
}

data class GroundPatch(
    val x: Float,
    val z: Float,
    val width: Float,
    val depth: Float,
    val y: Float,
    val color: RgbaColor
)

enum class BuildingStyle {
    VILLAGE_HUT,
    VILLAGE_TEMPLE,
    CHAI_STALL,
    CITY_APARTMENT,
    CITY_SHOP,
    DHABA,
    HIGHWAY_GANTRY,
    PARK_FOUNTAIN
}

data class StaticBuilding(
    val id: String,
    val x: Float,
    val z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val wallColor: RgbaColor,
    val roofColor: RgbaColor,
    val accentColor: RgbaColor,
    val style: BuildingStyle,
    val hasCollider: Boolean = true
)

enum class TreeType { PALM, BANYAN, PARK_OAK }

data class WorldTree(
    val x: Float,
    val z: Float,
    val scale: Float,
    val type: TreeType
)

data class StreetLamp(
    val x: Float,
    val z: Float,
    val armDirX: Float
)

data class ColliderBox(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float
)

data class TrafficVehicle(
    var x: Float,
    var z: Float,
    val laneDirZ: Float, // +1f southbound, -1f northbound
    val speed: Float,
    val bodyColor: RgbaColor,
    val isTruck: Boolean
)

data class WorldVehicleState(
    val id: String,
    val modelKey: VehicleModelKey,
    var nickname: String,
    var x: Float,
    var z: Float,
    var yawRad: Float,
    var speed: Float = 0f,
    var steerAngle: Float = 0f,
    var wheelSpin: Float = 0f,
    var paintColor: RgbaColor,
    var accentColor: RgbaColor,
    var speedUpgrade: Int = 1,
    val isOwned: Boolean = false
)

data class DynamicPropertyVisual(
    val catalogId: String,
    val name: String,
    val x: Float,
    val z: Float,
    val owned: Boolean,
    val builtTier: BuiltHouseTier,
    val wallColor: RgbaColor,
    val roofColor: RgbaColor,
    val gardenEnabled: Boolean,
    val garageEnabled: Boolean
)

object WorldSceneBuilder {
    const val WORLD_HALF_SIZE = 140f

    fun detectZone(x: Float, z: Float): WorldZone {
        return when {
            abs(x) <= 20f -> WorldZone.HIGHWAY
            x > 20f && z < -75f -> WorldZone.PARK
            (x > 20f && z > 66f) || (x < -20f && z > 72f) -> WorldZone.RESIDENTIAL
            x > 20f -> WorldZone.CITY
            else -> WorldZone.VILLAGE
        }
    }

    fun buildGroundPatches(): List<GroundPatch> {
        val patches = mutableListOf<GroundPatch>()
        val grassBase = RgbaColor(0.36f, 0.62f, 0.29f)
        val villageEarth = RgbaColor(0.74f, 0.59f, 0.39f)
        val villageRoad = RgbaColor(0.65f, 0.50f, 0.34f)
        val asphalt = RgbaColor(0.20f, 0.22f, 0.26f)
        val citySidewalk = RgbaColor(0.62f, 0.64f, 0.66f)
        val dividerGreen = RgbaColor(0.28f, 0.56f, 0.27f)
        val laneWhite = RgbaColor(0.95f, 0.96f, 0.98f)
        val parkGrass = RgbaColor(0.24f, 0.68f, 0.34f)
        val waterTeal = RgbaColor(0.14f, 0.62f, 0.72f)
        val resPad = RgbaColor(0.50f, 0.66f, 0.40f)

        // Base world ground
        patches += GroundPatch(0f, 0f, 300f, 300f, 0f, grassBase)

        // Indian Village warm terracotta/ochre earth zone (West)
        patches += GroundPatch(-78f, 0f, 108f, 148f, 0.02f, villageEarth)
        // Village central dirt road connecting to highway
        patches += GroundPatch(-62f, 12f, 88f, 11f, 0.04f, villageRoad)
        patches += GroundPatch(-72f, -15f, 10f, 86f, 0.04f, villageRoad)
        // Village Pond
        patches += GroundPatch(-96f, -28f, 22f, 18f, 0.05f, waterTeal)

        // Central Green Park (North-East)
        patches += GroundPatch(72f, -104f, 92f, 52f, 0.03f, parkGrass)
        patches += GroundPatch(68f, -104f, 64f, 5f, 0.05f, citySidewalk)
        patches += GroundPatch(68f, -104f, 5f, 44f, 0.05f, citySidewalk)

        // Residential Zones (South-East and South-West meadows)
        patches += GroundPatch(74f, 98f, 94f, 58f, 0.02f, resPad)
        patches += GroundPatch(-82f, 98f, 84f, 52f, 0.02f, resPad)

        // Small City Paved Plaza & Sidewalks (East)
        patches += GroundPatch(74f, -8f, 94f, 128f, 0.02f, citySidewalk)
        // City Main East-West Avenue (connects highway to city)
        patches += GroundPatch(72f, -10f, 104f, 14f, 0.05f, asphalt)
        // City North-South Avenue
        patches += GroundPatch(72f, -10f, 14f, 130f, 0.05f, asphalt)
        // Residential connector road
        patches += GroundPatch(72f, 96f, 92f, 10f, 0.05f, asphalt)
        patches += GroundPatch(-72f, 96f, 106f, 9f, 0.05f, villageRoad)

        // National Highway (Center North-South Spine)
        patches += GroundPatch(0f, 0f, 24f, 280f, 0.06f, asphalt)
        // Highway central median strip
        patches += GroundPatch(0f, 0f, 2.2f, 276f, 0.08f, dividerGreen)
        // Highway dashed lane markings (Northbound and Southbound)
        for (z in -126..126 step 12) {
            patches += GroundPatch(-6.5f, z.toFloat(), 0.45f, 5.2f, 0.09f, laneWhite)
            patches += GroundPatch(6.5f, z.toFloat(), 0.45f, 5.2f, 0.09f, laneWhite)
        }
        // City Avenue dashed lines
        for (x in 28..116 step 12) {
            patches += GroundPatch(x.toFloat(), -10f, 4.5f, 0.4f, 0.09f, laneWhite)
        }

        return patches
    }

    fun buildStaticBuildings(): List<StaticBuilding> {
        val list = mutableListOf<StaticBuilding>()

        // --- INDIAN VILLAGE HOUSES & LANDMARKS (West) ---
        val terracotta = RgbaColor(0.80f, 0.36f, 0.20f)
        val warmOchre = RgbaColor(0.95f, 0.78f, 0.48f)
        val creamWall = RgbaColor(0.97f, 0.91f, 0.79f)
        val pastelPeach = RgbaColor(0.95f, 0.71f, 0.58f)
        val doorBrown = RgbaColor(0.42f, 0.24f, 0.14f)

        list += StaticBuilding("v_hut_1", -52f, -14f, 11f, 5.5f, 9f, warmOchre, terracotta, doorBrown, BuildingStyle.VILLAGE_HUT)
        list += StaticBuilding("v_hut_2", -88f, 28f, 12f, 5.8f, 10f, creamWall, terracotta, doorBrown, BuildingStyle.VILLAGE_HUT)
        list += StaticBuilding("v_hut_3", -54f, 34f, 10f, 5.2f, 9f, pastelPeach, RgbaColor(0.72f, 0.31f, 0.18f), doorBrown, BuildingStyle.VILLAGE_HUT)
        list += StaticBuilding("v_hut_4", -104f, 6f, 11f, 5.6f, 9f, warmOchre, terracotta, doorBrown, BuildingStyle.VILLAGE_HUT)
        list += StaticBuilding("v_hut_5", -48f, -46f, 12f, 5.5f, 9f, creamWall, terracotta, doorBrown, BuildingStyle.VILLAGE_HUT)

        // Village Temple / Pavilion
        list += StaticBuilding(
            "v_temple", -92f, -58f, 12f, 10.5f, 12f,
            RgbaColor(0.98f, 0.93f, 0.84f), RgbaColor(0.96f, 0.56f, 0.16f), RgbaColor(0.95f, 0.78f, 0.24f),
            BuildingStyle.VILLAGE_TEMPLE
        )

        // Village Chai & Kirana Stall
        list += StaticBuilding(
            "v_chai", -58f, 22f, 7.5f, 4.2f, 5.5f,
            RgbaColor(0.96f, 0.85f, 0.58f), RgbaColor(0.18f, 0.66f, 0.56f), RgbaColor(0.92f, 0.32f, 0.24f),
            BuildingStyle.CHAI_STALL
        )

        // --- HIGHWAY DHABA & OVERHEAD GANTRY ---
        list += StaticBuilding(
            "hw_dhaba", -26f, -32f, 10f, 4.6f, 14f,
            RgbaColor(0.96f, 0.88f, 0.72f), RgbaColor(0.90f, 0.42f, 0.18f), RgbaColor(0.20f, 0.65f, 0.58f),
            BuildingStyle.DHABA
        )
        list += StaticBuilding(
            "hw_gantry_n", 0f, -60f, 25f, 9.5f, 2.2f,
            RgbaColor(0.75f, 0.79f, 0.83f), RgbaColor(0.10f, 0.48f, 0.34f), RgbaColor(0.98f, 0.98f, 0.98f),
            BuildingStyle.HIGHWAY_GANTRY,
            hasCollider = false
        )
        list += StaticBuilding(
            "hw_gantry_s", 0f, 65f, 25f, 9.5f, 2.2f,
            RgbaColor(0.75f, 0.79f, 0.83f), RgbaColor(0.10f, 0.48f, 0.34f), RgbaColor(0.98f, 0.98f, 0.98f),
            BuildingStyle.HIGHWAY_GANTRY,
            hasCollider = false
        )

        // --- SMALL CITY APARTMENTS & SHOPS (East) ---
        list += StaticBuilding(
            "city_apt_1", 46f, -34f, 16f, 18f, 14f,
            RgbaColor(0.94f, 0.88f, 0.96f), RgbaColor(0.32f, 0.42f, 0.56f), RgbaColor(0.22f, 0.76f, 0.88f),
            BuildingStyle.CITY_APARTMENT
        )
        list += StaticBuilding(
            "city_apt_2", 96f, -36f, 16f, 22f, 15f,
            RgbaColor(0.84f, 0.94f, 0.93f), RgbaColor(0.20f, 0.48f, 0.50f), RgbaColor(0.98f, 0.72f, 0.28f),
            BuildingStyle.CITY_APARTMENT
        )
        list += StaticBuilding(
            "city_apt_3", 48f, 26f, 15f, 16f, 15f,
            RgbaColor(0.98f, 0.90f, 0.80f), RgbaColor(0.76f, 0.36f, 0.28f), RgbaColor(0.25f, 0.65f, 0.80f),
            BuildingStyle.CITY_APARTMENT
        )
        list += StaticBuilding(
            "city_apt_4", 98f, 28f, 18f, 25f, 15f,
            RgbaColor(0.96f, 0.84f, 0.82f), RgbaColor(0.45f, 0.28f, 0.36f), RgbaColor(0.96f, 0.84f, 0.42f),
            BuildingStyle.CITY_APARTMENT
        )

        // City Shops along Main Bazaar Avenue
        list += StaticBuilding(
            "city_shop_1", 46f, -54f, 14f, 7.5f, 10f,
            RgbaColor(0.98f, 0.94f, 0.82f), RgbaColor(0.90f, 0.35f, 0.24f), RgbaColor(0.98f, 0.76f, 0.22f),
            BuildingStyle.CITY_SHOP
        )
        list += StaticBuilding(
            "city_shop_2", 94f, -56f, 14f, 8.0f, 10f,
            RgbaColor(0.86f, 0.94f, 0.98f), RgbaColor(0.14f, 0.54f, 0.78f), RgbaColor(0.96f, 0.48f, 0.22f),
            BuildingStyle.CITY_SHOP
        )
        list += StaticBuilding(
            "city_shop_3", 48f, 52f, 14f, 7.0f, 10f,
            RgbaColor(0.90f, 0.96f, 0.88f), RgbaColor(0.18f, 0.62f, 0.46f), RgbaColor(0.96f, 0.78f, 0.26f),
            BuildingStyle.CITY_SHOP
        )
        list += StaticBuilding(
            "city_shop_4", 96f, 54f, 14f, 7.5f, 10f,
            RgbaColor(0.98f, 0.92f, 0.88f), RgbaColor(0.82f, 0.28f, 0.38f), RgbaColor(0.24f, 0.75f, 0.70f),
            BuildingStyle.CITY_SHOP
        )

        // Central Park Fountain
        list += StaticBuilding(
            "park_fountain", 68f, -104f, 9f, 3.6f, 9f,
            RgbaColor(0.88f, 0.87f, 0.84f), RgbaColor(0.20f, 0.72f, 0.88f), RgbaColor(0.96f, 0.82f, 0.40f),
            BuildingStyle.PARK_FOUNTAIN
        )

        return list
    }

    fun buildTrees(): List<WorldTree> = listOf(
        // Giant Village Banyan tree
        WorldTree(-74f, -16f, 2.2f, TreeType.BANYAN),
        // Village palms
        WorldTree(-40f, 2f, 1.15f, TreeType.PALM),
        WorldTree(-44f, 25f, 1.0f, TreeType.PALM),
        WorldTree(-82f, -4f, 1.25f, TreeType.PALM),
        WorldTree(-110f, -16f, 1.2f, TreeType.PALM),
        WorldTree(-108f, -44f, 1.1f, TreeType.PALM),
        WorldTree(-64f, -52f, 1.05f, TreeType.PALM),
        WorldTree(-112f, 24f, 1.15f, TreeType.PALM),
        WorldTree(-36f, 44f, 1.0f, TreeType.PALM),
        WorldTree(-84f, 48f, 1.2f, TreeType.PALM),
        // Highway palms & shade trees
        WorldTree(-16f, -88f, 1.1f, TreeType.PALM),
        WorldTree(-16f, 32f, 1.05f, TreeType.PALM),
        WorldTree(16f, -42f, 1.1f, TreeType.PALM),
        WorldTree(16f, 42f, 1.1f, TreeType.PALM),
        // Central Green Park trees
        WorldTree(42f, -92f, 1.3f, TreeType.PARK_OAK),
        WorldTree(50f, -118f, 1.4f, TreeType.PARK_OAK),
        WorldTree(86f, -90f, 1.35f, TreeType.PARK_OAK),
        WorldTree(96f, -116f, 1.5f, TreeType.BANYAN),
        WorldTree(38f, -116f, 1.15f, TreeType.PALM),
        WorldTree(106f, -92f, 1.2f, TreeType.PALM),
        // City boulevard palms
        WorldTree(32f, -20f, 1.0f, TreeType.PALM),
        WorldTree(32f, 2f, 1.0f, TreeType.PALM),
        WorldTree(112f, -20f, 1.05f, TreeType.PALM),
        WorldTree(112f, 2f, 1.05f, TreeType.PALM),
        // Residential edge trees
        WorldTree(34f, 88f, 1.2f, TreeType.PARK_OAK),
        WorldTree(112f, 96f, 1.25f, TreeType.PALM),
        WorldTree(-42f, 108f, 1.2f, TreeType.PARK_OAK)
    )

    fun buildStreetLamps(): List<StreetLamp> {
        val lamps = mutableListOf<StreetLamp>()
        // Highway central median lamps
        for (z in -112..112 step 28) {
            lamps += StreetLamp(0f, z.toFloat(), 1f)
        }
        // City avenue lamps
        for (x in 34..110 step 26) {
            lamps += StreetLamp(x.toFloat(), -18f, 0f)
            lamps += StreetLamp(x.toFloat(), -2f, 0f)
        }
        // Village square lamps
        lamps += StreetLamp(-62f, 6f, 0f)
        lamps += StreetLamp(-82f, 18f, 0f)
        // Park plaza lamps
        lamps += StreetLamp(56f, -104f, 0f)
        lamps += StreetLamp(80f, -104f, 0f)
        return lamps
    }

    fun buildInitialTraffic(): MutableList<TrafficVehicle> = mutableListOf(
        TrafficVehicle(-6.5f, -110f, 1f, 15.5f, RgbaColor(0.92f, 0.30f, 0.28f), false),
        TrafficVehicle(-6.5f, -30f, 1f, 13.0f, RgbaColor(0.96f, 0.72f, 0.18f), true),
        TrafficVehicle(-6.5f, 55f, 1f, 17.0f, RgbaColor(0.20f, 0.68f, 0.86f), false),
        TrafficVehicle(6.5f, 105f, -1f, 16.0f, RgbaColor(0.94f, 0.95f, 0.97f), false),
        TrafficVehicle(6.5f, 15f, -1f, 14.0f, RgbaColor(0.22f, 0.72f, 0.50f), true),
        TrafficVehicle(6.5f, -68f, -1f, 18.0f, RgbaColor(0.95f, 0.45f, 0.18f), false)
    )

    fun buildDefaultWorldVehicles(): MutableList<WorldVehicleState> = mutableListOf(
        WorldVehicleState(
            id = "veh_starter_hatch",
            modelKey = VehicleModelKey.HATCHBACK,
            nickname = "Desi Swift",
            x = -62f,
            z = 6f,
            yawRad = 1.57f,
            paintColor = RgbaColor.fromHex(VehicleModelKey.HATCHBACK.defaultPaint),
            accentColor = RgbaColor.fromHex(VehicleModelKey.HATCHBACK.defaultAccent),
            speedUpgrade = 1,
            isOwned = true
        ),
        WorldVehicleState(
            id = "world_bike_village",
            modelKey = VehicleModelKey.MOTORCYCLE,
            nickname = "Village Bullet",
            x = -80f,
            z = 16f,
            yawRad = 0.4f,
            paintColor = RgbaColor.fromHex(VehicleModelKey.MOTORCYCLE.defaultPaint),
            accentColor = RgbaColor.fromHex(VehicleModelKey.MOTORCYCLE.defaultAccent),
            speedUpgrade = 2,
            isOwned = false
        ),
        WorldVehicleState(
            id = "world_auto_city",
            modelKey = VehicleModelKey.AUTO_RICKSHAW,
            nickname = "Bazaar Auto",
            x = 40f,
            z = -15f,
            yawRad = 1.57f,
            paintColor = RgbaColor.fromHex(VehicleModelKey.AUTO_RICKSHAW.defaultPaint),
            accentColor = RgbaColor.fromHex(VehicleModelKey.AUTO_RICKSHAW.defaultAccent),
            speedUpgrade = 1,
            isOwned = false
        ),
        WorldVehicleState(
            id = "world_suv_city",
            modelKey = VehicleModelKey.SUV,
            nickname = "Monsoon 4x4",
            x = 84f,
            z = -4f,
            yawRad = -1.57f,
            paintColor = RgbaColor.fromHex(VehicleModelKey.SUV.defaultPaint),
            accentColor = RgbaColor.fromHex(VehicleModelKey.SUV.defaultAccent),
            speedUpgrade = 2,
            isOwned = false
        ),
        WorldVehicleState(
            id = "world_sport_res",
            modelKey = VehicleModelKey.SPORT_SEDAN,
            nickname = "Surya GT",
            x = 68f,
            z = 92f,
            yawRad = 3.14f,
            paintColor = RgbaColor.fromHex(VehicleModelKey.SPORT_SEDAN.defaultPaint),
            accentColor = RgbaColor.fromHex(VehicleModelKey.SPORT_SEDAN.defaultAccent),
            speedUpgrade = 3,
            isOwned = false
        )
    )

    fun buildStaticColliders(buildings: List<StaticBuilding>): List<ColliderBox> =
        buildings.filter { it.hasCollider }.map { b ->
            ColliderBox(
                minX = b.x - b.width * 0.52f,
                maxX = b.x + b.width * 0.52f,
                minZ = b.z - b.depth * 0.52f,
                maxZ = b.z + b.depth * 0.52f
            )
        }

    fun buildDefaultDynamicProperties(): List<DynamicPropertyVisual> =
        GameCatalog.propertyLots.map { lot ->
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
