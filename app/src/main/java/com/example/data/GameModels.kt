package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WorldZone(
    val title: String,
    val subtitle: String,
    val spawnX: Float,
    val spawnZ: Float,
    val badgeColorHex: String
) {
    VILLAGE("Indian Village", "Terracotta homes, Banyan square & chai stalls", -72f, 12f, "#E86A33"),
    HIGHWAY("National Highway", "Four-lane expressway with live traffic", 0f, 10f, "#38BDF8"),
    CITY("Small City", "Bazaar shops, pastel apartments & avenues", 66f, -10f, "#2CC5B4"),
    RESIDENTIAL("Residential Zone", "Customizable houses & buildable land plots", 74f, 88f, "#F4A261"),
    PARK("Central Green Park", "Lush lawns, fountain plaza & shaded walks", 68f, -98f, "#34D399");

    companion object {
        fun safeValueOf(raw: String): WorldZone =
            entries.firstOrNull { it.name == raw } ?: VILLAGE
    }
}

enum class HatStyle(val label: String) {
    NONE("None"),
    CAP("Street Cap"),
    TURBAN("Royal Pagdi"),
    HELMET("Rider Helmet");

    companion object {
        fun safeValueOf(raw: String): HatStyle =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class PropertyType(val label: String) {
    LAND("Empty Land Plot"),
    STARTER_HOUSE("Starter House"),
    MODERN_HOUSE("Modern House"),
    LUXURY_HOUSE("Luxury House"),
    PREMIUM_MANSION("Premium Mansion");

    companion object {
        fun safeValueOf(raw: String): PropertyType =
            entries.firstOrNull { it.name == raw } ?: LAND
    }
}

enum class BuiltHouseTier(val label: String, val buildCostCoins: Long) {
    EMPTY("Empty Land", 0L),
    STARTER_HOUSE("Starter House", 750L),
    MODERN_HOUSE("Modern House", 1800L),
    LUXURY_HOUSE("Luxury House", 3600L),
    PREMIUM_MANSION("Premium Mansion", 6500L);

    companion object {
        fun safeValueOf(raw: String): BuiltHouseTier =
            entries.firstOrNull { it.name == raw } ?: EMPTY
    }
}

enum class VehicleModelKey(
    val displayName: String,
    val category: String,
    val baseTopSpeed: Float,
    val acceleration: Float,
    val turnRate: Float,
    val coinPrice: Long,
    val defaultPaint: String,
    val defaultAccent: String
) {
    HATCHBACK("Desi Swift Hatch", "Compact Car", 25f, 15f, 2.3f, 0L, "#E63946", "#FFD166"),
    AUTO_RICKSHAW("Metro Auto", "Three-Wheeler", 22f, 14f, 2.7f, 650L, "#2A9D8F", "#F4D35E"),
    MOTORCYCLE("Bullet Cruiser", "Motorcycle", 31f, 21f, 2.9f, 950L, "#1D3557", "#E76F51"),
    SUV("Monsoon 4x4 SUV", "SUV", 29f, 17f, 2.0f, 1800L, "#FF7A2F", "#1F2937"),
    SPORT_SEDAN("Surya GT Sedan", "Sport Car", 36f, 23f, 2.4f, 3400L, "#00B4D8", "#F8FAFC");

    companion object {
        fun safeValueOf(raw: String): VehicleModelKey =
            entries.firstOrNull { it.name == raw } ?: HATCHBACK
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Explorer",
    val spawnZone: String = WorldZone.VILLAGE.name,
    val virtualCoins: Long = 1500L,
    val level: Long = 1L,
    val xp: Long = 0L,
    val shirtColor: String = "#E86A33",
    val pantsColor: String = "#283655",
    val skinTone: String = "#C68642",
    val hatStyle: String = HatStyle.NONE.name,
    val posX: Double = -72.0,
    val posZ: Double = 12.0,
    val missionsCompleted: Long = 0L,
    val discoveredZones: List<String> = listOf(WorldZone.VILLAGE.name),
    val inventoryItems: List<String> = listOf("Village Map", "Masala Chai Flask", "Starter Car Keys"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OwnedProperty(
    @DocumentId val id: String = "",
    val userId: String = "",
    val catalogId: String = "",
    val propertyName: String = "",
    val propertyType: String = PropertyType.LAND.name,
    val builtHouseTier: String = BuiltHouseTier.EMPTY.name,
    val wallColor: String = "#F5E6CC",
    val roofColor: String = "#C85A32",
    val furnitureCount: Long = 0L,
    val gardenEnabled: Boolean = false,
    val garageEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OwnedVehicle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val modelKey: String = VehicleModelKey.HATCHBACK.name,
    val nickname: String = "Desi Cruiser",
    val paintColor: String = "#E63946",
    val accentColor: String = "#FFD166",
    val speedUpgrade: Long = 1L,
    val parkedZone: String = WorldZone.VILLAGE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PropertyCatalogItem(
    val catalogId: String,
    val name: String,
    val zone: WorldZone,
    val type: PropertyType,
    val initialTier: BuiltHouseTier,
    val proposedRealMoneyTag: String?, // Clearly informational only — not active payments
    val virtualCoinCost: Long,
    val worldX: Float,
    val worldZ: Float,
    val defaultWallHex: String,
    val defaultRoofHex: String,
    val description: String
)

data class MissionCheckpoint(
    val label: String,
    val x: Float,
    val z: Float,
    val radius: Float = 8.5f
)

enum class MissionCategory(val label: String) {
    DELIVERY("Delivery"),
    RACING("Highway Race"),
    JOB("City Job"),
    EXPLORATION("Exploration")
}

data class MissionDefinition(
    val id: String,
    val title: String,
    val description: String,
    val category: MissionCategory,
    val rewardCoins: Long,
    val rewardXp: Long,
    val timeLimitSeconds: Int?,
    val checkpoints: List<MissionCheckpoint>
)

data class ShopItem(
    val name: String,
    val description: String,
    val coinCost: Long,
    val category: String
)

object GameCatalog {
    val propertyLots: List<PropertyCatalogItem> = listOf(
        PropertyCatalogItem(
            catalogId = "lot_village_plot",
            name = "Banyan Meadow Plot",
            zone = WorldZone.VILLAGE,
            type = PropertyType.LAND,
            initialTier = BuiltHouseTier.EMPTY,
            proposedRealMoneyTag = null,
            virtualCoinCost = 700L,
            worldX = -68f,
            worldZ = 94f,
            defaultWallHex = "#F5E6CC",
            defaultRoofHex = "#C85A32",
            description = "Empty village-edge land plot ready to build any custom house."
        ),
        PropertyCatalogItem(
            catalogId = "lot_res_starter",
            name = "Mango Courtyard Starter",
            zone = WorldZone.RESIDENTIAL,
            type = PropertyType.STARTER_HOUSE,
            initialTier = BuiltHouseTier.STARTER_HOUSE,
            proposedRealMoneyTag = "Proposed ₹9",
            virtualCoinCost = 1200L,
            worldX = 52f,
            worldZ = 82f,
            defaultWallHex = "#FFF3D6",
            defaultRoofHex = "#D46032",
            description = "Cozy single-story courtyard home with verandah & terracotta roof."
        ),
        PropertyCatalogItem(
            catalogId = "lot_res_land",
            name = "Greenview Corner Plot",
            zone = WorldZone.RESIDENTIAL,
            type = PropertyType.LAND,
            initialTier = BuiltHouseTier.EMPTY,
            proposedRealMoneyTag = null,
            virtualCoinCost = 850L,
            worldX = 88f,
            worldZ = 82f,
            defaultWallHex = "#E8F1F2",
            defaultRoofHex = "#3A506B",
            description = "Prime paved residential land plot with road access for building."
        ),
        PropertyCatalogItem(
            catalogId = "lot_res_modern",
            name = "Lotus Modern House",
            zone = WorldZone.RESIDENTIAL,
            type = PropertyType.MODERN_HOUSE,
            initialTier = BuiltHouseTier.MODERN_HOUSE,
            proposedRealMoneyTag = "Proposed ₹29",
            virtualCoinCost = 2800L,
            worldX = 52f,
            worldZ = 112f,
            defaultWallHex = "#EAF4F4",
            defaultRoofHex = "#2A9D8F",
            description = "Sleek two-story modern Indian bungalow with cantilevered balcony."
        ),
        PropertyCatalogItem(
            catalogId = "lot_res_luxury",
            name = "Saffron Palms Luxury Villa",
            zone = WorldZone.RESIDENTIAL,
            type = PropertyType.LUXURY_HOUSE,
            initialTier = BuiltHouseTier.LUXURY_HOUSE,
            proposedRealMoneyTag = "Proposed ₹59",
            virtualCoinCost = 5200L,
            worldX = 92f,
            worldZ = 112f,
            defaultWallHex = "#FCEBD5",
            defaultRoofHex = "#B5482A",
            description = "Spacious multi-wing luxury villa with terrace lounge & garden deck."
        ),
        PropertyCatalogItem(
            catalogId = "lot_park_mansion",
            name = "Maharaja Parkside Mansion",
            zone = WorldZone.RESIDENTIAL,
            type = PropertyType.PREMIUM_MANSION,
            initialTier = BuiltHouseTier.PREMIUM_MANSION,
            proposedRealMoneyTag = "Proposed ₹100",
            virtualCoinCost = 9000L,
            worldX = -98f,
            worldZ = 98f,
            defaultWallHex = "#FFF8E7",
            defaultRoofHex = "#D4AF37",
            description = "Grand estate mansion overlooking the village valley with twin pavilions."
        )
    )

    val missions: List<MissionDefinition> = listOf(
        MissionDefinition(
            id = "mission_chai_delivery",
            title = "Village Spice & Chai Run",
            description = "Pick up fresh village spice crates at Banyan Square and deliver them to the City Bazaar.",
            category = MissionCategory.DELIVERY,
            rewardCoins = 420L,
            rewardXp = 120L,
            timeLimitSeconds = 120,
            checkpoints = listOf(
                MissionCheckpoint("Village Chai Stall", -58f, 18f),
                MissionCheckpoint("City Bazaar Drop-Off", 62f, -12f)
            )
        ),
        MissionDefinition(
            id = "mission_highway_race",
            title = "NH-44 Midnight Sprint",
            description = "Race down the National Highway through 4 glowing speed gates before the clock runs out!",
            category = MissionCategory.RACING,
            rewardCoins = 600L,
            rewardXp = 180L,
            timeLimitSeconds = 75,
            checkpoints = listOf(
                MissionCheckpoint("North Toll Gate", 6f, -95f, 11f),
                MissionCheckpoint("Dhaba Straight", 6f, -25f, 11f),
                MissionCheckpoint("Midway Overpass", 6f, 45f, 11f),
                MissionCheckpoint("South Highway Finish", 6f, 112f, 12f)
            )
        ),
        MissionDefinition(
            id = "mission_city_job",
            title = "City Courier Express",
            description = "Collect electronics parcels from City Plaza and deliver to the Residential Estate gate.",
            category = MissionCategory.JOB,
            rewardCoins = 480L,
            rewardXp = 140L,
            timeLimitSeconds = 110,
            checkpoints = listOf(
                MissionCheckpoint("City Electronics Hub", 88f, -28f),
                MissionCheckpoint("Residential Courtyard", 72f, 88f)
            )
        ),
        MissionDefinition(
            id = "mission_grand_tour",
            title = "Bharat Explorer Tour",
            description = "Visit the Village Pond, Central Green Park Fountain, and City Square in one seamless journey.",
            category = MissionCategory.EXPLORATION,
            rewardCoins = 550L,
            rewardXp = 160L,
            timeLimitSeconds = null,
            checkpoints = listOf(
                MissionCheckpoint("Village Banyan Pond", -96f, -28f, 10f),
                MissionCheckpoint("Central Park Fountain", 68f, -104f, 10f),
                MissionCheckpoint("City Tower Plaza", 74f, 22f, 10f)
            )
        )
    )

    val shopItems: List<ShopItem> = listOf(
        ShopItem("Masala Chai Thermos", "Warm spiced tea from the village stall.", 60L, "Consumable"),
        ShopItem("Mechanic Toolkit", "Keeps your garage rides tuned and shiny.", 180L, "Gear"),
        ShopItem("Courier Delivery Satchel", "Stylish crossbody bag for city jobs.", 220L, "Gear"),
        ShopItem("Festival Diya Lanterns", "Decorative warm lights for your house.", 150L, "Decor"),
        ShopItem("Architect Blueprint Roll", "Planning kit for land plot construction.", 300L, "Property")
    )

    val clothingSwatches = listOf(
        "#E86A33", "#2A9D8F", "#E63946", "#3A86FF",
        "#F4A261", "#8338EC", "#1D3557", "#F8FAFC"
    )

    val skinSwatches = listOf(
        "#F1C27D", "#E0AC69", "#C68642", "#8D5524", "#6B3E26"
    )

    val houseColorSwatches = listOf(
        "#FFF3D6", "#FCEBD5", "#EAF4F4", "#F8EDEB",
        "#D8F3DC", "#E0FBFC", "#C85A32", "#2A9D8F",
        "#3A506B", "#B5482A", "#D4AF37", "#52796F"
    )

    val vehicleColorSwatches = listOf(
        "#E63946", "#FF7A2F", "#FFD166", "#2A9D8F",
        "#00B4D8", "#3A86FF", "#8338EC", "#F8FAFC", "#1F2937"
    )
}
