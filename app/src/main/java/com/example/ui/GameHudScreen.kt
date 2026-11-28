package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.PlayerProfile
import com.example.engine.GameWorldState
import com.example.engine.HudTelemetry
import com.example.engine.WorldGlSurfaceView
import com.example.engine.WorldSceneBuilder
import com.example.ui.theme.CoralError
import com.example.ui.theme.DeepSlateBg
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldTertiary
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.HudGlassDark
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.TealSecondary
import com.example.viewmodel.ActiveModal
import com.example.viewmodel.CloudWorldBundle
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.UiState
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun GameHudScreen(
    viewModel: GameViewModel,
    onSignOut: () -> Unit
) {
    val cloudState by viewModel.cloudState.collectAsStateWithLifecycle()
    val showMainMenu by viewModel.showMainMenu.collectAsStateWithLifecycle()
    val activeModal by viewModel.activeModal.collectAsStateWithLifecycle()
    val telemetry by viewModel.hudTelemetry.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val sprintActive by viewModel.sprintActive.collectAsStateWithLifecycle()

    // Handle system back navigation cleanly
    BackHandler(enabled = activeModal != ActiveModal.NONE || !showMainMenu) {
        if (activeModal != ActiveModal.NONE) {
            viewModel.closeModal()
        } else {
            viewModel.openMainMenu()
        }
    }

    // Track hardware keyboard WASD / Arrow / Space / E for ChromeOS / emulator testing
    val pressedKeys = remember { mutableSetOf<Key>() }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(showMainMenu, activeModal) {
        if (!showMainMenu && activeModal == ActiveModal.NONE) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    fun updateKeyboardJoystick() {
        var kx = 0f
        var ky = 0f
        if (Key.W in pressedKeys || Key.DirectionUp in pressedKeys) ky += 1f
        if (Key.S in pressedKeys || Key.DirectionDown in pressedKeys) ky -= 1f
        if (Key.A in pressedKeys || Key.DirectionLeft in pressedKeys) kx -= 1f
        if (Key.D in pressedKeys || Key.DirectionRight in pressedKeys) kx += 1f
        viewModel.worldState.setJoystick(kx, ky)
    }

    val bundle = (cloudState as? UiState.Success<CloudWorldBundle>)?.data

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSlateBg)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (showMainMenu || activeModal != ActiveModal.NONE) return@onPreviewKeyEvent false
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        when (event.key) {
                            Key.W, Key.A, Key.S, Key.D,
                            Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> {
                                pressedKeys += event.key
                                updateKeyboardJoystick()
                                true
                            }
                            Key.Spacebar -> {
                                viewModel.worldState.requestJump()
                                true
                            }
                            Key.E -> {
                                viewModel.triggerInteract()
                                true
                            }
                            Key.ShiftLeft, Key.ShiftRight -> {
                                viewModel.toggleSprint()
                                true
                            }
                            else -> false
                        }
                    }
                    KeyEventType.KeyUp -> {
                        if (event.key in pressedKeys) {
                            pressedKeys -= event.key
                            updateKeyboardJoystick()
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        // 1. LIVE 3D OPEN-WORLD VIEWPORT (OpenGL ES 2.0)
        OpenWorldGlViewport(
            worldState = viewModel.worldState,
            modifier = Modifier.fillMaxSize()
        )

        // 2. LIVE GAMEPLAY HUD (when playing)
        if (!showMainMenu) {
            LiveGameplayHud(
                profile = bundle?.profile,
                telemetry = telemetry,
                worldState = viewModel.worldState,
                sprintActive = sprintActive,
                isSaving = isSaving,
                onOpenMenu = viewModel::openMainMenu,
                onOpenModal = viewModel::openModal,
                onSaveNow = viewModel::saveProgressNow,
                onJoystickChange = { x, y -> viewModel.worldState.setJoystick(x, y) },
                onJump = { viewModel.worldState.requestJump() },
                onToggleSprint = viewModel::toggleSprint,
                onBrakeChange = { viewModel.worldState.brakePressed = it },
                onBoostChange = { viewModel.worldState.boostPressed = it },
                onInteract = viewModel::triggerInteract,
                onResetCamera = { viewModel.worldState.resetCameraBehindPlayer() }
            )
        }

        // 3. MAIN MENU / LOBBY OVERLAY
        AnimatedVisibility(
            visible = showMainMenu,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            MainMenuLobbyOverlay(
                cloudState = cloudState,
                telemetry = telemetry,
                onPlay = viewModel::enterPlayMode,
                onOpenModal = viewModel::openModal
            )
        }

        // 4. MODAL PANELS (Map, Missions, Properties, Garage, Inventory, Profile, Settings)
        if (activeModal != ActiveModal.NONE && bundle != null) {
            when (activeModal) {
                ActiveModal.MAP -> WorldMapModal(
                    bundle = bundle,
                    telemetry = telemetry,
                    worldState = viewModel.worldState,
                    onTeleportZone = viewModel::teleportToZone,
                    onDismiss = viewModel::closeModal
                )
                ActiveModal.PROPERTIES -> PropertyMarketplaceModal(
                    bundle = bundle,
                    focusedCatalogId = viewModel.focusedPropertyCatalogId.collectAsStateWithLifecycle().value,
                    onPurchaseLot = viewModel::purchaseProperty,
                    onCustomizeProperty = viewModel::customizeOrBuildProperty,
                    onTeleportToLot = viewModel::teleportToProperty,
                    onDismiss = viewModel::closeModal
                )
                ActiveModal.GARAGE -> GarageModal(
                    bundle = bundle,
                    onPurchaseVehicle = viewModel::purchaseVehicle,
                    onCustomizeVehicle = viewModel::customizeVehicle,
                    onSpawnNearby = viewModel::spawnGarageVehicleNearby,
                    onDismiss = viewModel::closeModal
                )
                ActiveModal.MISSIONS -> MissionsModal(
                    bundle = bundle,
                    activeMissionTitle = telemetry.activeMissionTitle,
                    onStartMission = viewModel::startMission,
                    onCancelMission = viewModel::cancelActiveMission,
                    onDismiss = viewModel::closeModal
                )
                ActiveModal.PROFILE -> ProfileCustomizerModal(
                    profile = bundle.profile,
                    onSaveProfile = viewModel::saveProfileCustomization,
                    onSignOut = onSignOut,
                    onDismiss = viewModel::closeModal
                )
                ActiveModal.INVENTORY -> InventoryShopModal(
                    profile = bundle.profile,
                    onBuyItem = viewModel::buyShopItem,
                    onUseItem = { item -> viewModel.showBanner("Used $item!") },
                    onDismiss = viewModel::closeModal
                )
                ActiveModal.SETTINGS -> SettingsModal(
                    viewModel = viewModel,
                    currentHour = telemetry.timeOfDayHours,
                    onSignOut = onSignOut,
                    onDismiss = viewModel::closeModal
                )
                ActiveModal.NONE -> Unit
            }
        }

        // 5. TOAST / NOTIFICATION BANNER
        AnimatedVisibility(
            visible = bannerMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
        ) {
            bannerMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xEE14252C),
                    modifier = Modifier.border(1.dp, GoldTertiary.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenWorldGlViewport(
    worldState: GameWorldState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val glView = remember(worldState) { WorldGlSurfaceView(context, worldState) }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier.testTag("open_world_3d_surface")
    )
}

@Composable
private fun MainMenuLobbyOverlay(
    cloudState: UiState<CloudWorldBundle>,
    telemetry: HudTelemetry,
    onPlay: () -> Unit,
    onOpenModal: (ActiveModal) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xBB0C1418), Color(0x880D171C), Color(0xDD0B1317))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
    ) {
        val bundle = (cloudState as? UiState.Success<CloudWorldBundle>)?.data

        // Top Bar: Prototype label & Currency Balance
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = HudGlassDark,
                modifier = Modifier.border(1.dp, TealSecondary.copy(alpha = 0.45f), RoundedCornerShape(50))
            ) {
                Text(
                    text = stringResource(R.string.prototype_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = TealSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            if (bundle != null) {
                CurrencyPill(coins = bundle.profile.virtualCoins)
            }
        }

        // Center Title + Play CTA + Quick Grid
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (bundle != null) {
                    "Welcome, ${bundle.profile.displayName} • Lv.${bundle.profile.level} • ${telemetry.currentZone.title}"
                } else {
                    "Syncing your 3D world profile..."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = GoldTertiary
            )

            Spacer(Modifier.height(22.dp))

            when (cloudState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(color = SaffronPrimary)
                }
                is UiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CoralError.copy(alpha = 0.2f),
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = cloudState.message,
                            color = CoralError,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Button(
                        onClick = onPlay,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = DeepSlateBg),
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(56.dp)
                            .testTag("play_world_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.play_world), style = MaterialTheme.typography.titleLarge)
                    }
                }
                is UiState.Success -> {
                    Button(
                        onClick = onPlay,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SaffronPrimary,
                            contentColor = DeepSlateBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .height(58.dp)
                            .testTag("play_world_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.play_world),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Primary Menu Grid (all functional)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LobbyMenuTile(Icons.Filled.Map, stringResource(R.string.menu_map), "menu_map_btn", Modifier.weight(1f)) {
                            onOpenModal(ActiveModal.MAP)
                        }
                        LobbyMenuTile(Icons.Filled.HomeWork, stringResource(R.string.menu_properties), "menu_properties_btn", Modifier.weight(1f)) {
                            onOpenModal(ActiveModal.PROPERTIES)
                        }
                        LobbyMenuTile(Icons.Filled.DirectionsCar, stringResource(R.string.menu_garage), "menu_garage_btn", Modifier.weight(1f)) {
                            onOpenModal(ActiveModal.GARAGE)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LobbyMenuTile(Icons.Filled.Flag, stringResource(R.string.menu_missions), "menu_missions_btn", Modifier.weight(1f)) {
                            onOpenModal(ActiveModal.MISSIONS)
                        }
                        LobbyMenuTile(Icons.Filled.Backpack, stringResource(R.string.menu_inventory), "menu_inventory_btn", Modifier.weight(1f)) {
                            onOpenModal(ActiveModal.INVENTORY)
                        }
                        LobbyMenuTile(Icons.Filled.Person, stringResource(R.string.menu_profile), "menu_profile_btn", Modifier.weight(1f)) {
                            onOpenModal(ActiveModal.PROFILE)
                        }
                        LobbyMenuTile(Icons.Filled.Settings, stringResource(R.string.menu_settings), "menu_settings_btn", Modifier.weight(1f)) {
                            onOpenModal(ActiveModal.SETTINGS)
                        }
                    }
                }
            }
        }

        // Bottom Controls Tip
        Text(
            text = "Drag screen to rotate camera • Use Joystick to walk/drive • Tap Drive near vehicles",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun LobbyMenuTile(
    icon: ImageVector,
    label: String,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = HudGlassDark,
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, HudGlassBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = TealSecondary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LiveGameplayHud(
    profile: PlayerProfile?,
    telemetry: HudTelemetry,
    worldState: GameWorldState,
    sprintActive: Boolean,
    isSaving: Boolean,
    onOpenMenu: () -> Unit,
    onOpenModal: (ActiveModal) -> Unit,
    onSaveNow: () -> Unit,
    onJoystickChange: (Float, Float) -> Unit,
    onJump: () -> Unit,
    onToggleSprint: () -> Unit,
    onBrakeChange: (Boolean) -> Unit,
    onBoostChange: (Boolean) -> Unit,
    onInteract: () -> Unit,
    onResetCamera: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(12.dp)
    ) {
        // --- TOP HUD ROW ---
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Top-Left: Menu + Zone & Minimap
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HudIconCircle(Icons.Filled.Menu, "Open Menu", "hud_menu_button", onClick = onOpenMenu)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = HudGlassDark,
                            modifier = Modifier.border(1.dp, HudGlassBorder, RoundedCornerShape(14.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                Text(
                                    text = telemetry.currentZone.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${profile?.displayName ?: "Explorer"} • Lv.${profile?.level ?: 1} • Solo Prototype",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TealSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Interactive Live Minimap (tap to open full World Map)
                    MiniMapWidget(
                        telemetry = telemetry,
                        worldState = worldState,
                        onClick = { onOpenModal(ActiveModal.MAP) }
                    )
                }

                // Top-Right: Coins, Clock, Quick Dock
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimeOfDayPill(telemetry.timeOfDayHours)
                        CurrencyPill(coins = profile?.virtualCoins ?: 0L)
                        HudIconCircle(
                            icon = Icons.Filled.CloudUpload,
                            desc = "Save Progress",
                            tag = "hud_save_button",
                            tint = if (isSaving) GoldTertiary else EmeraldSuccess,
                            onClick = onSaveNow
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudIconCircle(Icons.Filled.Flag, "Missions", "hud_missions_btn") { onOpenModal(ActiveModal.MISSIONS) }
                        HudIconCircle(Icons.Filled.HomeWork, "Properties", "hud_properties_btn") { onOpenModal(ActiveModal.PROPERTIES) }
                        HudIconCircle(Icons.Filled.DirectionsCar, "Garage", "hud_garage_btn") { onOpenModal(ActiveModal.GARAGE) }
                        HudIconCircle(Icons.Filled.Backpack, "Inventory", "hud_inventory_btn") { onOpenModal(ActiveModal.INVENTORY) }
                        HudIconCircle(Icons.Filled.Person, "Profile", "hud_profile_btn") { onOpenModal(ActiveModal.PROFILE) }
                        HudIconCircle(Icons.Filled.Settings, "Settings", "hud_settings_btn") { onOpenModal(ActiveModal.SETTINGS) }
                    }
                }
            }

            // Active Mission Objective Pill
            if (telemetry.activeMissionTitle != null) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xDD1A2B26),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .border(1.dp, GoldTertiary.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                        .clickable { onOpenModal(ActiveModal.MISSIONS) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Flag, contentDescription = null, tint = GoldTertiary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${telemetry.activeCheckpointLabel ?: telemetry.activeMissionTitle} (${telemetry.checkpointIndex}/${telemetry.checkpointTotal}) • ${telemetry.checkpointDistanceMeters}m",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        telemetry.missionTimeRemainingSec?.let { sec ->
                            Text(
                                text = "${sec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sec < 15) CoralError else GoldTertiary
                            )
                        }
                    }
                }
            }
        }

        // --- BOTTOM-LEFT: VIRTUAL JOYSTICK ---
        VirtualJoystick(
            label = if (telemetry.inVehicle) "STEER / DRIVE" else "MOVE",
            onChange = onJoystickChange,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 6.dp)
                .testTag("virtual_joystick")
        )

        // --- BOTTOM-CENTER: DRIVING SPEEDOMETER ---
        if (telemetry.inVehicle) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = HudGlassDark,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .border(1.dp, SaffronPrimary.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = SaffronPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${telemetry.speedKmh} km/h",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = telemetry.activeVehicleName,
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldTertiary
                    )
                }
            }
        }

        // --- BOTTOM-RIGHT: ACTION BUTTON CLUSTER ---
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Contextual Interact / Enter-Exit Vehicle / Property Signpost Button + Cam Reset
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HudIconCircle(
                    icon = Icons.Filled.CenterFocusStrong,
                    desc = "Center Camera",
                    tag = "camera_reset_button",
                    onClick = onResetCamera
                )

                val interactText = telemetry.nearbyActionLabel ?: stringResource(R.string.action_interact)
                val interactHighlight = telemetry.nearbyActionLabel != null
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (interactHighlight) SaffronPrimary else HudGlassDark,
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, if (interactHighlight) Color.White.copy(alpha = 0.6f) else HudGlassBorder, RoundedCornerShape(20.dp))
                        .clickable(onClick = onInteract)
                        .testTag("interact_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (telemetry.inVehicle || telemetry.nearbyVehicleId != null) Icons.Filled.DirectionsCar else Icons.Filled.TouchApp,
                            contentDescription = interactText,
                            tint = if (interactHighlight) DeepSlateBg else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = interactText,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (interactHighlight) DeepSlateBg else Color.White
                        )
                    }
                }
            }

            // Primary Jump/Brake & Run/Boost Buttons
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (telemetry.inVehicle) {
                    HoldActionCircle(
                        label = stringResource(R.string.action_brake),
                        icon = Icons.Filled.Upload,
                        activeColor = CoralError,
                        tag = "brake_button",
                        onHoldChanged = onBrakeChange
                    )
                    HoldActionCircle(
                        label = stringResource(R.string.action_boost),
                        icon = Icons.Filled.Speed,
                        activeColor = GoldTertiary,
                        tag = "boost_button",
                        onHoldChanged = onBoostChange
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = if (sprintActive) TealSecondary else HudGlassDark,
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, if (sprintActive) Color.White else HudGlassBorder, CircleShape)
                            .clickable(onClick = onToggleSprint)
                            .testTag("run_button")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                                contentDescription = stringResource(R.string.action_run),
                                tint = if (sprintActive) DeepSlateBg else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (sprintActive) stringResource(R.string.action_sprint) else stringResource(R.string.action_run),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sprintActive) DeepSlateBg else Color.White
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = SaffronPrimary,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            .clickable(onClick = onJump)
                            .testTag("jump_button")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Upload,
                                contentDescription = stringResource(R.string.action_jump),
                                tint = DeepSlateBg,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_jump),
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepSlateBg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldActionCircle(
    label: String,
    icon: ImageVector,
    activeColor: Color,
    tag: String,
    onHoldChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = CircleShape,
        color = if (pressed) activeColor else HudGlassDark,
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .border(1.5.dp, activeColor.copy(alpha = 0.8f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onHoldChanged(true)
                        tryAwaitRelease()
                        pressed = false
                        onHoldChanged(false)
                    }
                )
            }
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (pressed) DeepSlateBg else Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (pressed) DeepSlateBg else Color.White
            )
        }
    }
}

@Composable
private fun VirtualJoystick(
    label: String,
    onChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadiusPx = 115f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { startPos ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val delta = startPos - center
                            val dist = hypot(delta.x, delta.y)
                            val clamped = if (dist > maxRadiusPx) {
                                Offset(delta.x / dist * maxRadiusPx, delta.y / dist * maxRadiusPx)
                            } else delta
                            knobOffset = clamped
                            onChange(clamped.x / maxRadiusPx, -clamped.y / maxRadiusPx)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val next = knobOffset + dragAmount
                            val dist = hypot(next.x, next.y)
                            val clamped = if (dist > maxRadiusPx) {
                                Offset(next.x / dist * maxRadiusPx, next.y / dist * maxRadiusPx)
                            } else next
                            knobOffset = clamped
                            onChange(clamped.x / maxRadiusPx, -clamped.y / maxRadiusPx)
                        },
                        onDragEnd = {
                            knobOffset = Offset.Zero
                            onChange(0f, 0f)
                        },
                        onDragCancel = {
                            knobOffset = Offset.Zero
                            onChange(0f, 0f)
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = size.minDimension * 0.46f
                drawCircle(
                    color = Color(0x990F1B21),
                    radius = baseRadius,
                    center = center
                )
                drawCircle(
                    color = Color(0x665ED4C6),
                    radius = baseRadius,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                )
                val knobPos = center + Offset(
                    knobOffset.x * (baseRadius / maxRadiusPx),
                    knobOffset.y * (baseRadius / maxRadiusPx)
                )
                drawCircle(
                    color = SaffronPrimary.copy(alpha = 0.92f),
                    radius = baseRadius * 0.42f,
                    center = knobPos
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.7f),
                    radius = baseRadius * 0.16f,
                    center = knobPos
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun MiniMapWidget(
    telemetry: HudTelemetry,
    worldState: GameWorldState,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC0D181E),
        modifier = Modifier
            .size(106.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, HudGlassBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("minimap_button")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                val half = WorldSceneBuilder.WORLD_HALF_SIZE
                fun toMap(wx: Float, wz: Float): Offset {
                    val nx = ((wx + half) / (2f * half)).coerceIn(0f, 1f)
                    val nz = ((wz + half) / (2f * half)).coerceIn(0f, 1f)
                    return Offset(nx * size.width, nz * size.height)
                }

                // Zone tints
                drawRect(Color(0x44E86A33), topLeft = Offset(0f, size.height * 0.2f), size = Size(size.width * 0.42f, size.height * 0.55f))
                drawRect(Color(0x442CC5B4), topLeft = Offset(size.width * 0.56f, size.height * 0.25f), size = Size(size.width * 0.42f, size.height * 0.48f))
                drawRect(Color(0x4434D399), topLeft = Offset(size.width * 0.56f, 0f), size = Size(size.width * 0.42f, size.height * 0.24f))
                // Highway spine
                drawRect(Color(0xBB3B424D), topLeft = Offset(size.width * 0.45f, 0f), size = Size(size.width * 0.10f, size.height))

                // Owned properties
                for (prop in worldState.dynamicProperties) {
                    val p = toMap(prop.x, prop.z)
                    drawCircle(
                        color = if (prop.owned) GoldTertiary else Color.White.copy(alpha = 0.45f),
                        radius = 3.5f,
                        center = p
                    )
                }

                // Mission beacon target
                if (telemetry.activeMissionTargetX != null && telemetry.activeMissionTargetZ != null) {
                    val cp = toMap(telemetry.activeMissionTargetX, telemetry.activeMissionTargetZ)
                    drawCircle(color = GoldTertiary, radius = 6f, center = cp)
                }

                // Player arrow
                val pl = toMap(telemetry.playerX, telemetry.playerZ)
                drawCircle(color = SaffronPrimary, radius = 5.5f, center = pl)
                val tip = Offset(
                    pl.x + sin(telemetry.playerYawRad) * 9f,
                    pl.y + cos(telemetry.playerYawRad) * 9f
                )
                drawLine(Color.White, start = pl, end = tip, strokeWidth = 2.5f)
            }
            Text(
                text = "MAP",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun CurrencyPill(coins: Long) {
    Surface(
        shape = RoundedCornerShape(50),
        color = HudGlassDark,
        modifier = Modifier.border(1.dp, GoldTertiary.copy(alpha = 0.6f), RoundedCornerShape(50))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = "Virtual Coins",
                tint = GoldTertiary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "₹c $coins",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
        }
    }
}

@Composable
private fun TimeOfDayPill(hour: Float) {
    val h = hour.toInt() % 24
    val m = ((hour - h) * 60f).toInt().coerceIn(0, 59)
    val isNight = hour < 6f || hour > 18.5f
    Surface(
        shape = RoundedCornerShape(50),
        color = HudGlassDark,
        modifier = Modifier.border(1.dp, HudGlassBorder, RoundedCornerShape(50))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isNight) Icons.Filled.NightsStay else Icons.Filled.WbSunny,
                contentDescription = "Time of day",
                tint = if (isNight) Color(0xFF93C5FD) else GoldTertiary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "%02d:%02d".format(h, m),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
        }
    }
}

@Composable
private fun HudIconCircle(
    icon: ImageVector,
    desc: String,
    tag: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = HudGlassDark,
        modifier = Modifier
            .size(48.dp)
            .border(1.dp, HudGlassBorder, CircleShape)
            .testTag(tag)
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
