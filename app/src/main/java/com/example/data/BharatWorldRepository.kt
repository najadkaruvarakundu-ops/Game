package com.example.data

import android.content.Context
import com.example.auth.resolveFirestoreDatabaseId
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BharatWorldRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            checkNotNull(resolveFirestoreDatabaseId(context.applicationContext)) {
                "firestore_database_id resource is missing"
            }
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PlayerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProperties(userId: String): Flow<List<OwnedProperty>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/properties"
        emitAll(
            db.collection("users").document(uid).collection("properties")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OwnedProperty::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeVehicles(userId: String): Flow<List<OwnedVehicle>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/vehicles"
        emitAll(
            db.collection("users").document(uid).collection("vehicles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OwnedVehicle::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureStarterData(defaultDisplayName: String): Result<Unit> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("users").document(uid)
            currentPath = profileRef.path
            val snapshot = profileRef.get().await()
            if (!snapshot.exists()) {
                val cleanName = defaultDisplayName.trim().ifBlank { "Bharat Explorer" }.take(30)
                val finalName = if (cleanName.length < 2) "Explorer" else cleanName
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to finalName,
                    "spawnZone" to WorldZone.VILLAGE.name,
                    "virtualCoins" to 1500L,
                    "level" to 1L,
                    "xp" to 0L,
                    "shirtColor" to "#E86A33",
                    "pantsColor" to "#283655",
                    "skinTone" to "#C68642",
                    "hatStyle" to HatStyle.NONE.name,
                    "posX" to WorldZone.VILLAGE.spawnX.toDouble(),
                    "posZ" to WorldZone.VILLAGE.spawnZ.toDouble(),
                    "missionsCompleted" to 0L,
                    "discoveredZones" to listOf(WorldZone.VILLAGE.name),
                    "inventoryItems" to listOf("Village Map", "Masala Chai Flask", "Starter Car Keys"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profileRef.set(payload).await()
            }

            // Ensure starter vehicle exists in garage
            val starterVehRef = profileRef.collection("vehicles").document("veh_starter_hatch")
            currentPath = starterVehRef.path
            val vehSnap = starterVehRef.get().await()
            if (!vehSnap.exists()) {
                val starterVehicle = mapOf(
                    "userId" to uid,
                    "modelKey" to VehicleModelKey.HATCHBACK.name,
                    "nickname" to "Desi Swift",
                    "paintColor" to VehicleModelKey.HATCHBACK.defaultPaint,
                    "accentColor" to VehicleModelKey.HATCHBACK.defaultAccent,
                    "speedUpgrade" to 1L,
                    "parkedZone" to WorldZone.VILLAGE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                starterVehRef.set(starterVehicle).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileCustomization(
        displayName: String,
        spawnZone: WorldZone,
        shirtColor: String,
        pantsColor: String,
        skinTone: String,
        hatStyle: HatStyle
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(30)
            require(cleanName.length >= 2) { "Player name must be at least 2 characters." }
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "displayName" to cleanName,
                    "spawnZone" to spawnZone.name,
                    "shirtColor" to shirtColor,
                    "pantsColor" to pantsColor,
                    "skinTone" to skinTone,
                    "hatStyle" to hatStyle.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveWorldProgress(
        virtualCoins: Long,
        level: Long,
        xp: Long,
        posX: Float,
        posZ: Float,
        missionsCompleted: Long,
        discoveredZones: List<String>,
        inventoryItems: List<String>
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val clampedX = posX.coerceIn(-450f, 450f).toDouble()
            val clampedZ = posZ.coerceIn(-450f, 450f).toDouble()
            ref.update(
                mapOf(
                    "virtualCoins" to virtualCoins.coerceIn(0L, 100_000_000L),
                    "level" to level.coerceIn(1L, 999L),
                    "xp" to xp.coerceIn(0L, 100_000_000L),
                    "posX" to clampedX,
                    "posZ" to clampedZ,
                    "missionsCompleted" to missionsCompleted.coerceIn(0L, 100_000L),
                    "discoveredZones" to discoveredZones.distinct().take(10),
                    "inventoryItems" to inventoryItems.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun purchaseProperty(
        lot: PropertyCatalogItem,
        newCoinsBalance: Long,
        updatedInventory: List<String>
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val propRef = userRef.collection("properties").document(lot.catalogId)
            docPath = propRef.path

            val batch = db.batch()
            batch.set(
                propRef,
                mapOf(
                    "userId" to uid,
                    "catalogId" to lot.catalogId,
                    "propertyName" to lot.name.take(60),
                    "propertyType" to lot.type.name,
                    "builtHouseTier" to lot.initialTier.name,
                    "wallColor" to lot.defaultWallHex,
                    "roofColor" to lot.defaultRoofHex,
                    "furnitureCount" to if (lot.initialTier == BuiltHouseTier.EMPTY) 0L else 2L,
                    "gardenEnabled" to false,
                    "garageEnabled" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "virtualCoins" to newCoinsBalance.coerceAtLeast(0L),
                    "inventoryItems" to updatedInventory.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProperty(
        propertyId: String,
        propertyName: String,
        builtHouseTier: BuiltHouseTier,
        wallColor: String,
        roofColor: String,
        furnitureCount: Long,
        gardenEnabled: Boolean,
        garageEnabled: Boolean,
        newCoinsBalance: Long? = null
    ): Result<Unit> {
        var docPath = "users/properties/$propertyId"
        return try {
            val uid = requireUserId()
            require(propertyId.isNotBlank()) { "Property ID required" }
            val userRef = db.collection("users").document(uid)
            val propRef = userRef.collection("properties").document(propertyId)
            docPath = propRef.path

            val cleanName = propertyName.trim().ifBlank { "My Home" }.take(60)
            val finalName = if (cleanName.length < 2) "My Home" else cleanName

            val batch = db.batch()
            batch.update(
                propRef,
                mapOf(
                    "propertyName" to finalName,
                    "builtHouseTier" to builtHouseTier.name,
                    "wallColor" to wallColor,
                    "roofColor" to roofColor,
                    "furnitureCount" to furnitureCount.coerceIn(0L, 50L),
                    "gardenEnabled" to gardenEnabled,
                    "garageEnabled" to garageEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (newCoinsBalance != null) {
                batch.update(
                    userRef,
                    mapOf(
                        "virtualCoins" to newCoinsBalance.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun purchaseVehicle(
        model: VehicleModelKey,
        newCoinsBalance: Long
    ): Result<Unit> {
        var docPath = "users/vehicles"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val vehicleDocId = "veh_${model.name.lowercase()}"
            val vehRef = userRef.collection("vehicles").document(vehicleDocId)
            docPath = vehRef.path

            val batch = db.batch()
            batch.set(
                vehRef,
                mapOf(
                    "userId" to uid,
                    "modelKey" to model.name,
                    "nickname" to model.displayName.take(40),
                    "paintColor" to model.defaultPaint,
                    "accentColor" to model.defaultAccent,
                    "speedUpgrade" to 1L,
                    "parkedZone" to WorldZone.CITY.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "virtualCoins" to newCoinsBalance.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVehicle(
        vehicleId: String,
        nickname: String,
        paintColor: String,
        accentColor: String,
        speedUpgrade: Long,
        parkedZone: WorldZone,
        newCoinsBalance: Long? = null
    ): Result<Unit> {
        var docPath = "users/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            require(vehicleId.isNotBlank()) { "Vehicle ID required" }
            val userRef = db.collection("users").document(uid)
            val vehRef = userRef.collection("vehicles").document(vehicleId)
            docPath = vehRef.path

            val cleanNick = nickname.trim().ifBlank { "My Ride" }.take(40)
            val finalNick = if (cleanNick.length < 2) "My Ride" else cleanNick

            val batch = db.batch()
            batch.update(
                vehRef,
                mapOf(
                    "nickname" to finalNick,
                    "paintColor" to paintColor,
                    "accentColor" to accentColor,
                    "speedUpgrade" to speedUpgrade.coerceIn(1L, 5L),
                    "parkedZone" to parkedZone.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (newCoinsBalance != null) {
                batch.update(
                    userRef,
                    mapOf(
                        "virtualCoins" to newCoinsBalance.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
