package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GameCatalog
import com.example.data.HatStyle
import com.example.data.MissionDefinition
import com.example.data.PlayerProfile
import com.example.data.ShopItem
import com.example.data.WorldZone
import com.example.ui.theme.CoralError
import com.example.ui.theme.DeepSlateBg
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldTertiary
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealSecondary
import com.example.viewmodel.CloudWorldBundle
import com.example.viewmodel.GameViewModel

@Composable
fun MissionsModal(
    bundle: CloudWorldBundle,
    activeMissionTitle: String?,
    onStartMission: (MissionDefinition) -> Unit,
    onCancelMission: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalFrame(
        title = "Missions & Jobs",
        icon = Icons.Filled.Flag,
        coins = bundle.profile.virtualCoins,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                Text(
                    text = "Earn virtual ₹c coins & XP through Delivery runs, Highway Races, City Jobs, and Exploration. Completed: ${bundle.profile.missionsCompleted}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (activeMissionTitle != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GoldTertiary.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Active Mission", style = MaterialTheme.typography.labelSmall, color = GoldTertiary)
                                Text(activeMissionTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            }
                            OutlinedButton(onClick = onCancelMission) { Text("Cancel") }
                        }
                    }
                }
            }

            items(GameCatalog.missions) { mission ->
                val isCurrent = activeMissionTitle == mission.title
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
                                Text(mission.category.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = TealSecondary)
                                Text(mission.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("+₹c ${mission.rewardCoins}", style = MaterialTheme.typography.titleMedium, color = GoldTertiary)
                                Text("+${mission.rewardXp} XP", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(mission.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${mission.checkpoints.size} Checkpoints • ${mission.timeLimitSeconds?.let { "${it}s Timer" } ?: "No Time Limit"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Button(
                                onClick = { onStartMission(mission) },
                                enabled = !isCurrent,
                                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                                modifier = Modifier.testTag("start_${mission.id}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isCurrent) "Active" else "Start")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileCustomizerModal(
    profile: PlayerProfile,
    onSaveProfile: (String, WorldZone, String, String, String, HatStyle) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember(profile.id) { mutableStateOf(profile.displayName) }
    var spawnZone by remember(profile.id) { mutableStateOf(WorldZone.safeValueOf(profile.spawnZone)) }
    var shirtColor by remember(profile.id) { mutableStateOf(profile.shirtColor) }
    var pantsColor by remember(profile.id) { mutableStateOf(profile.pantsColor) }
    var skinTone by remember(profile.id) { mutableStateOf(profile.skinTone) }
    var hatStyle by remember(profile.id) { mutableStateOf(HatStyle.safeValueOf(profile.hatStyle)) }

    ModalFrame(
        title = "Player Profile & Character",
        icon = Icons.Filled.Person,
        coins = profile.virtualCoins,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                // Character Visual Preview + Stats Card
                Surface(shape = RoundedCornerShape(18.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Simple stylized character silhouette preview matching live 3D outfit
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(64.dp)
                                .background(DeepSlateBg, RoundedCornerShape(14.dp))
                                .padding(vertical = 10.dp)
                        ) {
                            if (hatStyle != HatStyle.NONE) {
                                Box(
                                    Modifier
                                        .size(width = 28.dp, height = 9.dp)
                                        .background(
                                            when (hatStyle) {
                                                HatStyle.TURBAN -> SaffronPrimary
                                                HatStyle.HELMET -> CoralError
                                                else -> Color(0xFF2478E0)
                                            },
                                            RoundedCornerShape(4.dp)
                                        )
                                )
                            }
                            Box(Modifier.size(22.dp).background(parseComposeColor(skinTone), RoundedCornerShape(6.dp)))
                            Spacer(Modifier.height(2.dp))
                            Box(Modifier.size(width = 30.dp, height = 28.dp).background(parseComposeColor(shirtColor), RoundedCornerShape(6.dp)))
                            Spacer(Modifier.height(2.dp))
                            Box(Modifier.size(width = 24.dp, height = 24.dp).background(parseComposeColor(pantsColor), RoundedCornerShape(4.dp)))
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName.ifBlank { "Explorer" }, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text("Level ${profile.level} • ${profile.xp} XP", style = MaterialTheme.typography.titleMedium, color = GoldTertiary)
                            Text(
                                "Zones Discovered: ${profile.discoveredZones.size}/5 • Missions: ${profile.missionsCompleted}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TealSecondary
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 28) displayName = it },
                    label = { Text("Player Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("player_name_input")
                )
            }

            item {
                Text("Default Spawn Location", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WorldZone.entries) { zone ->
                        FilterChip(
                            selected = spawnZone == zone,
                            onClick = { spawnZone = zone },
                            label = { Text(zone.title) }
                        )
                    }
                }
            }

            item {
                Text("Headwear Style", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(HatStyle.entries) { style ->
                        FilterChip(
                            selected = hatStyle == style,
                            onClick = { hatStyle = style },
                            label = { Text(style.label) }
                        )
                    }
                }
            }

            item {
                Text("Shirt Color", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(6.dp))
                ColorSwatchRow(GameCatalog.clothingSwatches, shirtColor) { shirtColor = it }
            }

            item {
                Text("Pants Color", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(6.dp))
                ColorSwatchRow(GameCatalog.clothingSwatches, pantsColor) { pantsColor = it }
            }

            item {
                Text("Skin Tone", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(6.dp))
                ColorSwatchRow(GameCatalog.skinSwatches, skinTone) { skinTone = it }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sign_out))
                    }
                    Button(
                        onClick = {
                            onSaveProfile(displayName, spawnZone, shirtColor, pantsColor, skinTone, hatStyle)
                            onDismiss()
                        },
                        enabled = displayName.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                        modifier = Modifier.weight(1.4f).testTag("save_profile_button")
                    ) {
                        Text("Save & Apply 3D")
                    }
                }
            }
        }
    }
}

@Composable
fun InventoryShopModal(
    profile: PlayerProfile,
    onBuyItem: (ShopItem) -> Unit,
    onUseItem: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalFrame(
        title = "Inventory & Local Bazaar",
        icon = Icons.Filled.Backpack,
        coins = profile.virtualCoins,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                Text("Your Backpack (${profile.inventoryItems.size}/40)", style = MaterialTheme.typography.titleMedium, color = GoldTertiary)
            }
            if (profile.inventoryItems.isEmpty()) {
                item {
                    Text("No items yet. Buy gear from the bazaar below or acquire property deeds!", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(profile.inventoryItems) { itemName ->
                    Surface(shape = RoundedCornerShape(14.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(itemName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            OutlinedButton(onClick = { onUseItem(itemName) }) { Text("Use") }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ShoppingBag, contentDescription = null, tint = TealSecondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Village & City Bazaar Shop", style = MaterialTheme.typography.titleMedium, color = TealSecondary)
                }
            }

            items(GameCatalog.shopItems) { shopItem ->
                val alreadyOwned = profile.inventoryItems.contains(shopItem.name)
                Surface(shape = RoundedCornerShape(14.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(shopItem.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(shopItem.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { onBuyItem(shopItem) },
                            enabled = !alreadyOwned,
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg)
                        ) {
                            Text(if (alreadyOwned) "Owned" else "₹c ${shopItem.coinCost}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsModal(
    viewModel: GameViewModel,
    currentHour: Float,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val autoDayNight by viewModel.autoDayNight.collectAsStateWithLifecycle()
    val shadowsEnabled by viewModel.shadowsEnabled.collectAsStateWithLifecycle()
    val fogEnabled by viewModel.fogEnabled.collectAsStateWithLifecycle()
    val trafficEnabled by viewModel.trafficEnabled.collectAsStateWithLifecycle()
    val sensitivity by viewModel.cameraSensitivity.collectAsStateWithLifecycle()
    val cloudBundle = (viewModel.cloudState.collectAsStateWithLifecycle().value as? com.example.viewmodel.UiState.Success)?.data

    ModalFrame(
        title = "World Settings & Controls",
        icon = Icons.Filled.Settings,
        coins = cloudBundle?.profile?.virtualCoins ?: 0L,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Day & Night Cycle", style = MaterialTheme.typography.titleMedium, color = GoldTertiary)
                        SettingToggleRow("Automatic Day/Night Progression", autoDayNight) { viewModel.setAutoDayNight(it) }
                        Text(
                            text = "Time of Day: %02d:00".format(currentHour.toInt() % 24),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Slider(
                            value = currentHour,
                            onValueChange = { viewModel.setManualTimeOfDay(it) },
                            valueRange = 0f..23.5f
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.setManualTimeOfDay(6.5f) }, modifier = Modifier.weight(1f)) { Text("Dawn") }
                            OutlinedButton(onClick = { viewModel.setManualTimeOfDay(12.5f) }, modifier = Modifier.weight(1f)) { Text("Noon") }
                            OutlinedButton(onClick = { viewModel.setManualTimeOfDay(17.8f) }, modifier = Modifier.weight(1f)) { Text("Sunset") }
                            OutlinedButton(onClick = { viewModel.setManualTimeOfDay(22.0f) }, modifier = Modifier.weight(1f)) { Text("Night") }
                        }
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(16.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("3D Graphics & Performance", style = MaterialTheme.typography.titleMedium, color = TealSecondary)
                        SettingToggleRow("Ground Shadows", shadowsEnabled) { viewModel.setShadowsEnabled(it) }
                        SettingToggleRow("Atmospheric Distance Fog", fogEnabled) { viewModel.setFogEnabled(it) }
                        SettingToggleRow("Highway AI Traffic", trafficEnabled) { viewModel.setTrafficEnabled(it) }
                        Text("Camera Drag Sensitivity (${"%.1f".format(sensitivity)}x)", color = Color.White)
                        Slider(
                            value = sensitivity,
                            onValueChange = { viewModel.setCameraSensitivity(it) },
                            valueRange = 0.4f..2.2f
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().border(1.dp, TealSecondary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Controls & Architecture Status", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text("• Touch: Virtual Joystick to walk/drive, drag screen to orbit camera, right cluster for Jump/Run/Interact.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Keyboard: WASD / Arrows to move, Space to Jump, Shift to Run, E to Interact/Drive.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Backend: Firebase Auth + Cloud Firestore save active. ${stringResource(R.string.multiplayer_notice)}", style = MaterialTheme.typography.labelSmall, color = TealSecondary)
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.saveProgressNow() },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = DeepSlateBg),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cloud Save", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.weight(1f).testTag("settings_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sign_out))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Color.White)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun parseComposeColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        SaffronPrimary
    }
}
