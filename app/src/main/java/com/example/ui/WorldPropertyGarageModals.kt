package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BuiltHouseTier
import com.example.data.GameCatalog
import com.example.data.OwnedProperty
import com.example.data.OwnedVehicle
import com.example.data.PropertyCatalogItem
import com.example.data.VehicleModelKey
import com.example.data.WorldZone
import com.example.engine.GameWorldState
import com.example.engine.HudTelemetry
import com.example.engine.WorldSceneBuilder
import com.example.ui.theme.DeepSlateBg
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldTertiary
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealSecondary
import com.example.viewmodel.CloudWorldBundle
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ModalFrame(
    title: String,
    icon: ImageVector,
    coins: Long,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3070D10))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceDark,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .border(1.dp, TealSecondary.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceElevated)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = SaffronPrimary, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyPill(coins = coins)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("modal_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
fun WorldMapModal(
    bundle: CloudWorldBundle,
    telemetry: HudTelemetry,
    worldState: GameWorldState,
    onTeleportZone: (WorldZone) -> Unit,
    onDismiss: () -> Unit
) {
    ModalFrame(
        title = "Open World Map",
        icon = Icons.Filled.Map,
        coins = bundle.profile.virtualCoins,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                // Large Interactive Vector Map
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF0E1B20),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .border(1.dp, TealSecondary.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                            val half = WorldSceneBuilder.WORLD_HALF_SIZE
                            fun toPx(wx: Float, wz: Float): Offset {
                                val nx = ((wx + half) / (2f * half)).coerceIn(0f, 1f)
                                val nz = ((wz + half) / (2f * half)).coerceIn(0f, 1f)
                                return Offset(nx * size.width, nz * size.height)
                            }
                            // Zones
                            drawRect(Color(0x44E86A33), Offset(0f, size.height * 0.14f), Size(size.width * 0.43f, size.height * 0.60f))
                            drawRect(Color(0x442CC5B4), Offset(size.width * 0.56f, size.height * 0.24f), Size(size.width * 0.44f, size.height * 0.50f))
                            drawRect(Color(0x4434D399), Offset(size.width * 0.56f, 0f), Size(size.width * 0.44f, size.height * 0.23f))
                            drawRect(Color(0x44F4A261), Offset(0f, size.height * 0.75f), Size(size.width, size.height * 0.25f))
                            // Highway
                            drawRect(Color(0xFF39434F), Offset(size.width * 0.45f, 0f), Size(size.width * 0.10f, size.height))
                            // Village & City roads
                            drawRect(Color(0x88B08956), Offset(size.width * 0.08f, size.height * 0.52f), Size(size.width * 0.37f, 10f))
                            drawRect(Color(0xFF39434F), Offset(size.width * 0.55f, size.height * 0.44f), Size(size.width * 0.42f, 12f))

                            // Property Lots
                            for (p in worldState.dynamicProperties) {
                                val pt = toPx(p.x, p.z)
                                drawCircle(if (p.owned) GoldTertiary else Color(0xAAFFFFFF), 7f, pt)
                            }
                            // Vehicles
                            val vehs = worldState.withLock { worldVehicles.map { Offset(it.x, it.z) } }
                            for (v in vehs) {
                                drawCircle(TealSecondary, 5f, toPx(v.x, v.y))
                            }
                            // Active Mission target
                            if (telemetry.activeMissionTargetX != null && telemetry.activeMissionTargetZ != null) {
                                val m = toPx(telemetry.activeMissionTargetX, telemetry.activeMissionTargetZ)
                                drawCircle(GoldTertiary.copy(alpha = 0.35f), 16f, m)
                                drawCircle(GoldTertiary, 8f, m)
                            }
                            // Player
                            val pl = toPx(telemetry.playerX, telemetry.playerZ)
                            drawCircle(SaffronPrimary, 9f, pl)
                            drawLine(
                                Color.White,
                                pl,
                                Offset(pl.x + sin(telemetry.playerYawRad) * 16f, pl.y + cos(telemetry.playerYawRad) * 16f),
                                strokeWidth = 4f
                            )
                        }
                        // Map legend badges
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MapLegendDot(SaffronPrimary, "You")
                            MapLegendDot(TealSecondary, "Vehicles")
                            MapLegendDot(GoldTertiary, "Owned / Mission")
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Seamless Zones • Fast Travel (${bundle.profile.discoveredZones.size}/5 Discovered)",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldTertiary
                )
            }

            items(WorldZone.entries) { zone ->
                val discovered = bundle.profile.discoveredZones.contains(zone.name)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(zone.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                if (discovered) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = EmeraldSuccess.copy(alpha = 0.2f)) {
                                        Text(
                                            "Visited",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSuccess,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(zone.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { onTeleportZone(zone) },
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                            modifier = Modifier.testTag("fast_travel_${zone.name.lowercase()}")
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Go")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Surface(shape = RoundedCornerShape(50), color = Color(0xCC0D181E)) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}

@Composable
fun PropertyMarketplaceModal(
    bundle: CloudWorldBundle,
    focusedCatalogId: String?,
    onPurchaseLot: (PropertyCatalogItem) -> Unit,
    onCustomizeProperty: (OwnedProperty, String, BuiltHouseTier, String, String, Long, Boolean, Boolean) -> Unit,
    onTeleportToLot: (PropertyCatalogItem) -> Unit,
    onDismiss: () -> Unit
) {
    val ownedByCatalog = remember(bundle.properties) { bundle.properties.associateBy { it.catalogId } }
    var editingPropertyId by remember(focusedCatalogId) {
        mutableStateOf(
            if (focusedCatalogId != null && ownedByCatalog.containsKey(focusedCatalogId)) {
                ownedByCatalog[focusedCatalogId]?.id
            } else null
        )
    }
    var showInviteNote by remember { mutableStateOf(false) }

    ModalFrame(
        title = "Property Marketplace & Builder",
        icon = Icons.Filled.HomeWork,
        coins = bundle.profile.virtualCoins,
        onDismiss = onDismiss
    ) {
        val editingProp = bundle.properties.firstOrNull { it.id == editingPropertyId }

        if (editingProp != null) {
            PropertyCustomizerView(
                property = editingProp,
                onSave = { name, tier, wall, roof, furnDelta, garden, garage ->
                    onCustomizeProperty(editingProp, name, tier, wall, roof, furnDelta, garden, garage)
                    editingPropertyId = null
                },
                onBack = { editingPropertyId = null }
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GoldTertiary.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldTertiary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            text = stringResource(R.string.proposed_pricing_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GoldTertiary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (showInviteNote) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = TealSecondary.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Friend House Visits require Firebase Realtime Database presence configured for live multiplayer sessions. Currently running in honest Single-Player Prototype mode with Cloud Save.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TealSecondary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                items(GameCatalog.propertyLots) { lot ->
                    val owned = ownedByCatalog[lot.catalogId]
                    val highlighted = lot.catalogId == focusedCatalogId
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (highlighted) 2.dp else 1.dp,
                                color = if (highlighted) SaffronPrimary else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(18.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = owned?.propertyName ?: lot.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${lot.zone.title} • ${lot.type.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TealSecondary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (owned != null) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = EmeraldSuccess.copy(alpha = 0.22f)) {
                                            Text(
                                                "OWNED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldSuccess,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    } else {
                                        Text("₹c ${lot.virtualCoinCost}", style = MaterialTheme.typography.titleMedium, color = GoldTertiary)
                                        lot.proposedRealMoneyTag?.let { tag ->
                                            Text("$tag (Concept)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Text(lot.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            if (owned != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Built: ${BuiltHouseTier.safeValueOf(owned.builtHouseTier).label} • Furniture: ${owned.furnitureCount} • Garden: ${if (owned.gardenEnabled) "Yes" else "No"} • Garage: ${if (owned.garageEnabled) "Yes" else "No"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onTeleportToLot(lot) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Visit 3D")
                                }
                                if (owned != null) {
                                    Button(
                                        onClick = { editingPropertyId = owned.id },
                                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                                        modifier = Modifier.weight(1f).testTag("customize_prop_${lot.catalogId}")
                                    ) {
                                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Build / Style")
                                    }
                                    IconButton(onClick = { showInviteNote = !showInviteNote }) {
                                        Icon(Icons.Filled.GroupAdd, contentDescription = "Invite Friends Info", tint = TealSecondary)
                                    }
                                } else {
                                    Button(
                                        onClick = { onPurchaseLot(lot) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                                        modifier = Modifier.weight(1f).testTag("buy_prop_${lot.catalogId}")
                                    ) {
                                        Icon(Icons.Filled.AddHome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Buy Plot")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PropertyCustomizerView(
    property: OwnedProperty,
    onSave: (String, BuiltHouseTier, String, String, Long, Boolean, Boolean) -> Unit,
    onBack: () -> Unit
) {
    var propName by remember(property.id) { mutableStateOf(property.propertyName) }
    var selectedTier by remember(property.id) { mutableStateOf(BuiltHouseTier.safeValueOf(property.builtHouseTier)) }
    var wallColor by remember(property.id) { mutableStateOf(property.wallColor) }
    var roofColor by remember(property.id) { mutableStateOf(property.roofColor) }
    var furnDelta by remember(property.id) { mutableLongStateOf(0L) }
    var gardenEnabled by remember(property.id) { mutableStateOf(property.gardenEnabled) }
    var garageEnabled by remember(property.id) { mutableStateOf(property.garageEnabled) }

    val currentTier = BuiltHouseTier.safeValueOf(property.builtHouseTier)
    val buildUpgradeCost = if (selectedTier.buildCostCoins > currentTier.buildCostCoins) {
        selectedTier.buildCostCoins - currentTier.buildCostCoins
    } else 0L
    val totalCost = buildUpgradeCost +
        furnDelta * 120L +
        (if (gardenEnabled && !property.gardenEnabled) 350L else 0L) +
        (if (garageEnabled && !property.garageEnabled) 500L else 0L)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            OutlinedTextField(
                value = propName,
                onValueChange = { if (it.length <= 45) propName = it },
                label = { Text("Property Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Text("Build / Upgrade House on Land", style = MaterialTheme.typography.titleMedium, color = GoldTertiary)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BuiltHouseTier.entries.filter { it != BuiltHouseTier.EMPTY }) { tier ->
                    FilterChip(
                        selected = selectedTier == tier,
                        onClick = { selectedTier = tier },
                        label = { Text("${tier.label} (₹c ${tier.buildCostCoins})") }
                    )
                }
            }
        }

        item {
            Text("Exterior Wall Color", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            ColorSwatchRow(GameCatalog.houseColorSwatches, wallColor) { wallColor = it }
        }

        item {
            Text("Roof Tile Color", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            ColorSwatchRow(GameCatalog.houseColorSwatches, roofColor) { roofColor = it }
        }

        item {
            Surface(shape = RoundedCornerShape(14.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Chair, contentDescription = null, tint = TealSecondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Interior Furniture (${property.furnitureCount + furnDelta})", color = Color.White)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { if (furnDelta > 0) furnDelta-- }) { Text("-1") }
                            Button(onClick = { if (property.furnitureCount + furnDelta < 50) furnDelta++ }) { Text("+1 (₹c 120)") }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Park, contentDescription = null, tint = EmeraldSuccess)
                            Spacer(Modifier.width(8.dp))
                            Text("3D Garden & Flower Beds (₹c 350)", color = Color.White)
                        }
                        Switch(checked = gardenEnabled, onCheckedChange = { gardenEnabled = it })
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Garage, contentDescription = null, tint = SaffronPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Private 3D Garage Annex (₹c 500)", color = Color.White)
                        }
                        Switch(checked = garageEnabled, onCheckedChange = { garageEnabled = it })
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back") }
                Button(
                    onClick = { onSave(propName, selectedTier, wallColor, roofColor, furnDelta, gardenEnabled, garageEnabled) },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                    modifier = Modifier.weight(1.4f).testTag("save_property_button")
                ) {
                    Text(if (totalCost > 0) "Build & Apply (₹c $totalCost)" else "Apply Style Free")
                }
            }
        }
    }
}

@Composable
fun GarageModal(
    bundle: CloudWorldBundle,
    onPurchaseVehicle: (VehicleModelKey) -> Unit,
    onCustomizeVehicle: (OwnedVehicle, String, String, String, Boolean) -> Unit,
    onSpawnNearby: (OwnedVehicle) -> Unit,
    onDismiss: () -> Unit
) {
    val ownedByModel = remember(bundle.vehicles) { bundle.vehicles.associateBy { it.modelKey } }
    var editingVehicleId by remember { mutableStateOf<String?>(null) }

    ModalFrame(
        title = "Garage & Vehicle Workshop",
        icon = Icons.Filled.DirectionsCar,
        coins = bundle.profile.virtualCoins,
        onDismiss = onDismiss
    ) {
        val editingVeh = bundle.vehicles.firstOrNull { it.id == editingVehicleId }
        if (editingVeh != null) {
            VehicleCustomizerView(
                vehicle = editingVeh,
                onSave = { nick, paint, accent, upgrade ->
                    onCustomizeVehicle(editingVeh, nick, paint, accent, upgrade)
                    editingVehicleId = null
                },
                onBack = { editingVehicleId = null }
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(VehicleModelKey.entries) { model ->
                    val owned = ownedByModel[model.name]
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(owned?.nickname ?: model.displayName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                    Text(
                                        "${model.category} • Top Speed ${(model.baseTopSpeed * 3.6f).toInt()} km/h",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TealSecondary
                                    )
                                }
                                if (owned != null) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = EmeraldSuccess.copy(alpha = 0.2f)) {
                                        Text(
                                            "LV.${owned.speedUpgrade} TUNED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSuccess,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Text("₹c ${model.coinPrice}", style = MaterialTheme.typography.titleMedium, color = GoldTertiary)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (owned != null) {
                                    OutlinedButton(
                                        onClick = { editingVehicleId = owned.id },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Customize")
                                    }
                                    Button(
                                        onClick = { onSpawnNearby(owned) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                                        modifier = Modifier.weight(1f).testTag("spawn_vehicle_${model.name.lowercase()}")
                                    ) {
                                        Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Spawn Nearby")
                                    }
                                } else {
                                    Button(
                                        onClick = { onPurchaseVehicle(model) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                                        modifier = Modifier.fillMaxWidth().testTag("buy_vehicle_${model.name.lowercase()}")
                                    ) {
                                        Text("Unlock ${model.displayName} (₹c ${model.coinPrice})")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleCustomizerView(
    vehicle: OwnedVehicle,
    onSave: (String, String, String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    var nickname by remember(vehicle.id) { mutableStateOf(vehicle.nickname) }
    var paint by remember(vehicle.id) { mutableStateOf(vehicle.paintColor) }
    var accent by remember(vehicle.id) { mutableStateOf(vehicle.accentColor) }
    var upgradeEngine by remember(vehicle.id) { mutableStateOf(false) }

    val canUpgrade = vehicle.speedUpgrade < 5L
    val upgradeCost = (vehicle.speedUpgrade + 1L) * 300L

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(
                value = nickname,
                onValueChange = { if (it.length <= 32) nickname = it },
                label = { Text("Vehicle Nickname") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Text("Primary Body Paint", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            ColorSwatchRow(GameCatalog.vehicleColorSwatches, paint) { paint = it }
        }
        item {
            Text("Trim & Accent Color", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            ColorSwatchRow(GameCatalog.vehicleColorSwatches, accent) { accent = it }
        }
        if (canUpgrade) {
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = GoldTertiary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Upgrade Engine to Lv.${vehicle.speedUpgrade + 1}", color = Color.White)
                                Text("+12% Top Speed & Acceleration • ₹c $upgradeCost", style = MaterialTheme.typography.labelSmall, color = GoldTertiary)
                            }
                        }
                        Switch(checked = upgradeEngine, onCheckedChange = { upgradeEngine = it })
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back") }
                Button(
                    onClick = { onSave(nickname, paint, accent, upgradeEngine) },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                    modifier = Modifier.weight(1.3f)
                ) {
                    Text(if (upgradeEngine && canUpgrade) "Save & Tune (₹c $upgradeCost)" else "Save Paint")
                }
            }
        }
    }
}

@Composable
fun ColorSwatchRow(
    swatches: List<String>,
    selectedHex: String,
    onSelect: (String) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(swatches) { hex ->
            val color = remember(hex) {
                try {
                    Color(android.graphics.Color.parseColor(hex))
                } catch (_: Exception) {
                    SaffronPrimary
                }
            }
            val isSelected = selectedHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(hex) }
            )
        }
    }
}
