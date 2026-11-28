package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BharatWorldRepository
import com.example.data.BuiltHouseTier
import com.example.data.GameCatalog
import com.example.data.HatStyle
import com.example.data.MissionDefinition
import com.example.data.OwnedProperty
import com.example.data.OwnedVehicle
import com.example.data.PlayerProfile
import com.example.data.PropertyCatalogItem
import com.example.data.ShopItem
import com.example.data.VehicleModelKey
import com.example.data.WorldZone
import com.example.engine.GameWorldState
import com.example.engine.HudTelemetry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ActiveModal {
    NONE,
    MAP,
    MISSIONS,
    PROPERTIES,
    GARAGE,
    INVENTORY,
    PROFILE,
    SETTINGS
}

data class CloudWorldBundle(
    val profile: PlayerProfile,
    val properties: List<OwnedProperty>,
    val vehicles: List<OwnedVehicle>
)

class GameViewModel(
    private val repository: BharatWorldRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    val worldState = GameWorldState()

    private val _showMainMenu = MutableStateFlow(true)
    val showMainMenu: StateFlow<Boolean> = _showMainMenu.asStateFlow()

    private val _activeModal = MutableStateFlow(ActiveModal.NONE)
    val activeModal: StateFlow<ActiveModal> = _activeModal.asStateFlow()

    private val _focusedPropertyCatalogId = MutableStateFlow<String?>(null)
    val focusedPropertyCatalogId: StateFlow<String?> = _focusedPropertyCatalogId.asStateFlow()

    private val _hudTelemetry = MutableStateFlow(HudTelemetry())
    val hudTelemetry: StateFlow<HudTelemetry> = _hudTelemetry.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _sprintActive = MutableStateFlow(false)
    val sprintActive: StateFlow<Boolean> = _sprintActive.asStateFlow()

    private val _autoDayNight = MutableStateFlow(true)
    val autoDayNight: StateFlow<Boolean> = _autoDayNight.asStateFlow()

    private val _shadowsEnabled = MutableStateFlow(true)
    val shadowsEnabled: StateFlow<Boolean> = _shadowsEnabled.asStateFlow()

    private val _fogEnabled = MutableStateFlow(true)
    val fogEnabled: StateFlow<Boolean> = _fogEnabled.asStateFlow()

    private val _trafficEnabled = MutableStateFlow(true)
    val trafficEnabled: StateFlow<Boolean> = _trafficEnabled.asStateFlow()

    private val _cameraSensitivity = MutableStateFlow(1.0f)
    val cameraSensitivity: StateFlow<Float> = _cameraSensitivity.asStateFlow()

    private var hasTeleportedInitialProfile = false
    private var latestBundle: CloudWorldBundle? = null

    val cloudState: StateFlow<UiState<CloudWorldBundle>> = combine(
        repository.observeProfile(currentUserId),
        repository.observeProperties(currentUserId),
        repository.observeVehicles(currentUserId)
    ) { profile, properties, vehicles ->
        val effectiveProfile = profile ?: PlayerProfile(
            userId = currentUserId,
            displayName = initialDisplayName.ifBlank { "Bharat Explorer" }
        )
        CloudWorldBundle(
            profile = effectiveProfile,
            properties = properties,
            vehicles = vehicles
        )
    }
        .map<CloudWorldBundle, UiState<CloudWorldBundle>> { bundle ->
            latestBundle = bundle
            worldState.applyProfile(bundle.profile, teleportToSaved = !hasTeleportedInitialProfile)
            hasTeleportedInitialProfile = true
            worldState.syncOwnedProperties(bundle.properties)
            worldState.syncOwnedVehicles(bundle.vehicles)
            UiState.Success(bundle)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud world data", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync cloud progress"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureStarterData(initialDisplayName).onFailure { err ->
                showBanner("Cloud sync warning: ${err.localizedMessage ?: "retrying..."}")
            }
        }

        // Wire 3D simulation callbacks
        worldState.onZoneEntered = { zone ->
            handleZoneDiscovered(zone)
        }
        worldState.onMissionCheckpointReached = { label, idx, total ->
            showBanner("Checkpoint $idx/$total reached: $label")
        }
        worldState.onMissionCompleted = { mission ->
            handleMissionCompleted(mission)
        }
        worldState.onMissionFailed = { mission ->
            showBanner("Time's up on ${mission.title}! Try again from Missions.")
        }

        // Poll HUD telemetry smoothly (~12Hz) without causing excessive recompositions
        viewModelScope.launch {
            while (isActive) {
                _hudTelemetry.value = worldState.snapshotTelemetry()
                delay(80L)
            }
        }
    }

    fun enterPlayMode() {
        _showMainMenu.value = false
        _activeModal.value = ActiveModal.NONE
    }

    fun openMainMenu() {
        _activeModal.value = ActiveModal.NONE
        _showMainMenu.value = true
    }

    fun openModal(modal: ActiveModal) {
        _showMainMenu.value = false
        _activeModal.value = modal
    }

    fun closeModal() {
        _activeModal.value = ActiveModal.NONE
        _focusedPropertyCatalogId.value = null
    }

    fun toggleSprint() {
        val next = !_sprintActive.value
        _sprintActive.value = next
        worldState.sprintEnabled = next
    }

    fun triggerInteract() {
        val msg = worldState.triggerInteract(
            onOpenPropertyLot = { catalogId ->
                _focusedPropertyCatalogId.value = catalogId
                _activeModal.value = ActiveModal.PROPERTIES
            }
        )
        if (msg != null) showBanner(msg)
    }

    fun teleportToZone(zone: WorldZone) {
        worldState.teleportTo(zone.spawnX, zone.spawnZ)
        closeModal()
        _showMainMenu.value = false
        showBanner("Fast-traveled to ${zone.title}")
    }

    fun teleportToProperty(lot: PropertyCatalogItem) {
        worldState.teleportTo(lot.worldX, lot.worldZ - 13f)
        closeModal()
        _showMainMenu.value = false
        showBanner("Arrived at ${lot.name}")
    }

    fun startMission(mission: MissionDefinition) {
        worldState.startMission(mission)
        closeModal()
        _showMainMenu.value = false
        showBanner("Mission started: ${mission.title} — Follow the golden beacon!")
    }

    fun cancelActiveMission() {
        worldState.cancelMission()
        showBanner("Mission cancelled")
    }

    fun saveProgressNow() {
        val bundle = latestBundle ?: return
        val t = worldState.snapshotTelemetry()
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveWorldProgress(
                virtualCoins = bundle.profile.virtualCoins,
                level = bundle.profile.level,
                xp = bundle.profile.xp,
                posX = t.playerX,
                posZ = t.playerZ,
                missionsCompleted = bundle.profile.missionsCompleted,
                discoveredZones = bundle.profile.discoveredZones,
                inventoryItems = bundle.profile.inventoryItems
            )
            _isSaving.value = false
            res.onSuccess { showBanner("Progress synced to Firestore!") }
                .onFailure { showBanner("Save failed: ${it.localizedMessage ?: "offline"}") }
        }
    }

    fun saveProfileCustomization(
        displayName: String,
        spawnZone: WorldZone,
        shirtColor: String,
        pantsColor: String,
        skinTone: String,
        hatStyle: HatStyle
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateProfileCustomization(
                displayName = displayName,
                spawnZone = spawnZone,
                shirtColor = shirtColor,
                pantsColor = pantsColor,
                skinTone = skinTone,
                hatStyle = hatStyle
            )
            _isSaving.value = false
            res.onSuccess { showBanner("Character & profile saved!") }
                .onFailure { showBanner(it.localizedMessage ?: "Failed to update profile") }
        }
    }

    fun purchaseProperty(lot: PropertyCatalogItem) {
        val bundle = latestBundle ?: return
        if (bundle.properties.any { it.catalogId == lot.catalogId }) {
            showBanner("You already own ${lot.name}!")
            return
        }
        if (bundle.profile.virtualCoins < lot.virtualCoinCost) {
            showBanner("Need ₹c ${lot.virtualCoinCost} virtual coins! Complete missions to earn more.")
            return
        }
        val newBalance = bundle.profile.virtualCoins - lot.virtualCoinCost
        val deedName = "Deed: ${lot.name}".take(38)
        val updatedInv = (bundle.profile.inventoryItems + deedName).distinct().take(40)
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.purchaseProperty(lot, newBalance, updatedInv)
            _isSaving.value = false
            res.onSuccess {
                showBanner("Purchased ${lot.name}! Visit it in the 3D world.")
            }.onFailure {
                showBanner("Purchase failed: ${it.localizedMessage ?: "error"}")
            }
        }
    }

    fun customizeOrBuildProperty(
        property: OwnedProperty,
        newName: String,
        targetTier: BuiltHouseTier,
        wallColor: String,
        roofColor: String,
        addFurnitureDelta: Long,
        gardenEnabled: Boolean,
        garageEnabled: Boolean
    ) {
        val bundle = latestBundle ?: return
        val currentTier = BuiltHouseTier.safeValueOf(property.builtHouseTier)
        var cost = 0L
        if (targetTier != currentTier && targetTier.buildCostCoins > currentTier.buildCostCoins) {
            cost += (targetTier.buildCostCoins - currentTier.buildCostCoins)
        }
        if (addFurnitureDelta > 0) cost += addFurnitureDelta * 120L
        if (gardenEnabled && !property.gardenEnabled) cost += 350L
        if (garageEnabled && !property.garageEnabled) cost += 500L

        if (cost > bundle.profile.virtualCoins) {
            showBanner("Need ₹c $cost coins for these upgrades.")
            return
        }
        val newBalance = if (cost > 0L) bundle.profile.virtualCoins - cost else null
        val newFurn = (property.furnitureCount + addFurnitureDelta).coerceIn(0L, 50L)
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateProperty(
                propertyId = property.id,
                propertyName = newName,
                builtHouseTier = targetTier,
                wallColor = wallColor,
                roofColor = roofColor,
                furnitureCount = newFurn,
                gardenEnabled = gardenEnabled,
                garageEnabled = garageEnabled,
                newCoinsBalance = newBalance
            )
            _isSaving.value = false
            res.onSuccess {
                showBanner("${newName.ifBlank { property.propertyName }} updated live in 3D world!")
            }.onFailure {
                showBanner("Update failed: ${it.localizedMessage ?: "error"}")
            }
        }
    }

    fun purchaseVehicle(model: VehicleModelKey) {
        val bundle = latestBundle ?: return
        if (bundle.vehicles.any { it.modelKey == model.name }) {
            showBanner("Already in your garage!")
            return
        }
        if (bundle.profile.virtualCoins < model.coinPrice) {
            showBanner("Need ₹c ${model.coinPrice} virtual coins to unlock ${model.displayName}.")
            return
        }
        val newBalance = bundle.profile.virtualCoins - model.coinPrice
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.purchaseVehicle(model, newBalance)
            _isSaving.value = false
            res.onSuccess {
                showBanner("${model.displayName} added to your Garage!")
            }.onFailure {
                showBanner("Purchase failed: ${it.localizedMessage ?: "error"}")
            }
        }
    }

    fun customizeVehicle(
        vehicle: OwnedVehicle,
        nickname: String,
        paintColor: String,
        accentColor: String,
        upgradeEngine: Boolean
    ) {
        val bundle = latestBundle ?: return
        val nextLevel = if (upgradeEngine) (vehicle.speedUpgrade + 1L).coerceAtMost(5L) else vehicle.speedUpgrade
        val upgradeCost = if (upgradeEngine && nextLevel > vehicle.speedUpgrade) nextLevel * 300L else 0L
        if (upgradeCost > bundle.profile.virtualCoins) {
            showBanner("Need ₹c $upgradeCost virtual coins for Engine Lv.$nextLevel.")
            return
        }
        val newBalance = if (upgradeCost > 0L) bundle.profile.virtualCoins - upgradeCost else null
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateVehicle(
                vehicleId = vehicle.id,
                nickname = nickname,
                paintColor = paintColor,
                accentColor = accentColor,
                speedUpgrade = nextLevel,
                parkedZone = _hudTelemetry.value.currentZone,
                newCoinsBalance = newBalance
            )
            _isSaving.value = false
            res.onSuccess {
                showBanner("Saved $nickname customizations!")
            }.onFailure {
                showBanner("Update failed: ${it.localizedMessage ?: "error"}")
            }
        }
    }

    fun spawnGarageVehicleNearby(vehicle: OwnedVehicle) {
        worldState.spawnVehicleNearPlayer(vehicle)
        closeModal()
        _showMainMenu.value = false
        showBanner("${vehicle.nickname} delivered right in front of you! Tap Drive.")
    }

    fun buyShopItem(item: ShopItem) {
        val bundle = latestBundle ?: return
        if (bundle.profile.inventoryItems.contains(item.name)) {
            showBanner("You already have ${item.name} in your inventory.")
            return
        }
        if (bundle.profile.virtualCoins < item.coinCost) {
            showBanner("Need ₹c ${item.coinCost} coins for ${item.name}.")
            return
        }
        val t = worldState.snapshotTelemetry()
        val updatedItems = (bundle.profile.inventoryItems + item.name).take(40)
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveWorldProgress(
                virtualCoins = bundle.profile.virtualCoins - item.coinCost,
                level = bundle.profile.level,
                xp = bundle.profile.xp,
                posX = t.playerX,
                posZ = t.playerZ,
                missionsCompleted = bundle.profile.missionsCompleted,
                discoveredZones = bundle.profile.discoveredZones,
                inventoryItems = updatedItems
            )
            _isSaving.value = false
            res.onSuccess { showBanner("Bought ${item.name}!") }
                .onFailure { showBanner("Purchase failed") }
        }
    }

    fun setAutoDayNight(enabled: Boolean) {
        _autoDayNight.value = enabled
        worldState.autoDayNightCycle = enabled
    }

    fun setManualTimeOfDay(hour: Float) {
        _autoDayNight.value = false
        worldState.autoDayNightCycle = false
        worldState.timeOfDayHours = hour.coerceIn(0f, 23.9f)
    }

    fun setShadowsEnabled(enabled: Boolean) {
        _shadowsEnabled.value = enabled
        worldState.shadowsEnabled = enabled
    }

    fun setFogEnabled(enabled: Boolean) {
        _fogEnabled.value = enabled
        worldState.fogEnabled = enabled
    }

    fun setTrafficEnabled(enabled: Boolean) {
        _trafficEnabled.value = enabled
        worldState.trafficEnabled = enabled
    }

    fun setCameraSensitivity(sens: Float) {
        _cameraSensitivity.value = sens
        worldState.cameraSensitivity = sens
    }

    private fun handleZoneDiscovered(zone: WorldZone) {
        val bundle = latestBundle ?: return
        if (!bundle.profile.discoveredZones.contains(zone.name)) {
            val newZones = (bundle.profile.discoveredZones + zone.name).distinct()
            val bonusCoins = 150L
            val newXp = bundle.profile.xp + 60L
            val newLevel = 1L + (newXp / 300L)
            val t = worldState.snapshotTelemetry()
            showBanner("Discovered ${zone.title}! +₹c $bonusCoins & +60 XP")
            viewModelScope.launch {
                repository.saveWorldProgress(
                    virtualCoins = bundle.profile.virtualCoins + bonusCoins,
                    level = newLevel,
                    xp = newXp,
                    posX = t.playerX,
                    posZ = t.playerZ,
                    missionsCompleted = bundle.profile.missionsCompleted,
                    discoveredZones = newZones,
                    inventoryItems = bundle.profile.inventoryItems
                )
            }
        }
    }

    private fun handleMissionCompleted(mission: MissionDefinition) {
        val bundle = latestBundle ?: return
        val newCoins = bundle.profile.virtualCoins + mission.rewardCoins
        val newXp = bundle.profile.xp + mission.rewardXp
        val newLevel = 1L + (newXp / 300L)
        val t = worldState.snapshotTelemetry()
        showBanner("Mission Complete: ${mission.title}! +₹c ${mission.rewardCoins} • +${mission.rewardXp} XP")
        viewModelScope.launch {
            repository.saveWorldProgress(
                virtualCoins = newCoins,
                level = newLevel,
                xp = newXp,
                posX = t.playerX,
                posZ = t.playerZ,
                missionsCompleted = bundle.profile.missionsCompleted + 1L,
                discoveredZones = bundle.profile.discoveredZones,
                inventoryItems = bundle.profile.inventoryItems
            )
        }
    }

    fun showBanner(message: String) {
        viewModelScope.launch {
            _bannerMessage.value = message
            delay(3600L)
            if (_bannerMessage.value == message) {
                _bannerMessage.value = null
            }
        }
    }

    private companion object {
        const val TAG = "GameViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
