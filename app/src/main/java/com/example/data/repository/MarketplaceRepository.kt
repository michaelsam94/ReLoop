package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.DeliveryMethod
import com.example.data.model.DropAlert
import com.example.data.model.EscrowOrder
import com.example.data.model.EscrowStatus
import com.example.data.model.ItemCondition
import com.example.data.model.Listing
import com.example.data.model.ListingStatus
import com.example.data.model.MarketplaceCategory
import com.example.data.model.SwapProposal
import com.example.data.model.SwapStatus
import com.example.data.model.UserProfile
import com.example.data.model.WardrobeItem
import com.example.security.OperationType
import com.example.security.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operationType: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operationType, path)
            }
            throw error
        }

    fun observeActiveListings(): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("listings")
                .whereEqualTo("status", ListingStatus.ACTIVE.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Listing> { it.bumped }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .logFirestoreErrors(uid, OperationType.LIST, "listings")
        )
    }

    fun observeMyListings(userId: String): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        emitAll(
            db.collection("listings")
                .whereEqualTo("sellerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "listings")
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = user.displayName?.trim()?.take(80)?.ifBlank { "Circular Member" }
                    ?: "Circular Member"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "verifiedIdentity" to true,
                    "sellerPro" to false,
                    "responseBadge" to "Fast (<1h)",
                    "neighborhood" to "Mission District",
                    "co2SavedKg" to 0.0,
                    "waterSavedLiters" to 0.0,
                    "moneySavedUsd" to 0.0,
                    "dealsCompleted" to 0L,
                    "ratingAvg" to 5.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileSettings(
        displayName: String,
        neighborhood: String,
        sellerPro: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val authUid = requireUserId()
            val cleanName = displayName.trim().take(80)
            val cleanNeighborhood = neighborhood.trim().take(80)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            require(cleanNeighborhood.isNotEmpty()) { "Neighborhood cannot be empty." }

            db.collection("users").document(authUid)
                .update(
                    mapOf(
                        "displayName" to cleanName,
                        "neighborhood" to cleanNeighborhood,
                        "sellerPro" to sellerPro,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeWardrobe(userId: String): Flow<List<WardrobeItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/wardrobe"
        emitAll(
            db.collection("users").document(uid).collection("wardrobe")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WardrobeItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addWardrobeItem(
        title: String,
        category: MarketplaceCategory,
        brand: String,
        color: String,
        condition: ItemCondition,
        purchasePriceUsd: Double,
        wearCount: Long,
        imageKey: String
    ): Result<Unit> {
        val uidHint = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidHint/wardrobe"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Item title is required." }
            val safePrice = purchasePriceUsd.coerceIn(0.0, 50000.0)
            val safeWears = wearCount.coerceIn(0L, 10000L)

            val docRef = db.collection("users").document(uid).collection("wardrobe").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "category" to category.name,
                "brand" to brand.trim().take(60),
                "color" to color.trim().take(40),
                "condition" to condition.name,
                "purchasePriceUsd" to safePrice,
                "wearCount" to safeWears,
                "listedOnMarket" to false,
                "imageKey" to imageKey.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementWardrobeWear(itemId: String, currentWears: Long): Result<Unit> {
        val uidHint = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidHint/wardrobe/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Wardrobe item ID required." }
            val nextWears = (currentWears + 1L).coerceAtMost(10000L)
            db.collection("users").document(uid).collection("wardrobe").document(itemId)
                .update(
                    mapOf(
                        "wearCount" to nextWears,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markWardrobeItemListed(itemId: String, listed: Boolean): Result<Unit> {
        val uidHint = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidHint/wardrobe/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Wardrobe item ID required." }
            db.collection("users").document(uid).collection("wardrobe").document(itemId)
                .update(
                    mapOf(
                        "listedOnMarket" to listed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWardrobeItem(itemId: String): Result<Unit> {
        val uidHint = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidHint/wardrobe/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Wardrobe item ID required." }
            db.collection("users").document(uid).collection("wardrobe").document(itemId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAlerts(userId: String): Flow<List<DropAlert>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/alerts"
        emitAll(
            db.collection("users").document(uid).collection("alerts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DropAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createDropAlert(
        keyword: String,
        category: String,
        maxBudgetUsd: Double,
        radiusKm: Long
    ): Result<Unit> {
        val uidHint = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidHint/alerts"
        return try {
            val uid = requireUserId()
            val cleanKeyword = keyword.trim().take(60)
            require(cleanKeyword.isNotEmpty()) { "Keyword is required for drop alerts." }
            val safeCategory = if (category in listOf("ALL", "FASHION", "TECH", "FOOD_RESCUE", "FREECYCLE")) {
                category
            } else {
                "ALL"
            }
            val docRef = db.collection("users").document(uid).collection("alerts").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "keyword" to cleanKeyword,
                "category" to safeCategory,
                "maxBudgetUsd" to maxBudgetUsd.coerceIn(0.0, 50000.0),
                "radiusKm" to radiusKm.coerceIn(1L, 200L),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleDropAlert(alertId: String, active: Boolean): Result<Unit> {
        val uidHint = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidHint/alerts/$alertId"
        return try {
            val uid = requireUserId()
            require(alertId.isNotBlank()) { "Alert ID required." }
            db.collection("users").document(uid).collection("alerts").document(alertId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDropAlert(alertId: String): Result<Unit> {
        val uidHint = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidHint/alerts/$alertId"
        return try {
            val uid = requireUserId()
            require(alertId.isNotBlank()) { "Alert ID required." }
            db.collection("users").document(uid).collection("alerts").document(alertId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun publishListing(
        sellerName: String,
        sellerPro: Boolean,
        title: String,
        description: String,
        category: MarketplaceCategory,
        brand: String,
        color: String,
        condition: ItemCondition,
        priceUsd: Double,
        originalRetailUsd: Double,
        co2SavedKg: Double,
        waterSavedLiters: Double,
        neighborhood: String,
        meetupSpot: String,
        imageKey: String,
        aiVerified: Boolean,
        bumped: Boolean
    ): Result<String> {
        var path = "listings"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanDesc = description.trim().take(800)
            require(cleanTitle.length >= 2) { "Title must be at least 2 characters." }
            require(cleanDesc.length >= 2) { "Description must be at least 2 characters." }

            val safePrice = if (category == MarketplaceCategory.FREECYCLE) 0.0 else priceUsd.coerceIn(0.0, 50000.0)
            val safeRetail = originalRetailUsd.coerceIn(safePrice, 100000.0)
            val docRef = db.collection("listings").document()
            path = docRef.path

            val payload = mapOf(
                "sellerId" to uid,
                "sellerName" to sellerName.trim().ifBlank { "Circular Member" }.take(80),
                "sellerVerified" to true,
                "sellerPro" to sellerPro,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to category.name,
                "brand" to brand.trim().take(60),
                "color" to color.trim().take(40),
                "condition" to condition.name,
                "priceUsd" to safePrice,
                "originalRetailUsd" to safeRetail,
                "co2SavedKg" to co2SavedKg.coerceIn(0.0, 10000.0),
                "waterSavedLiters" to waterSavedLiters.coerceIn(0.0, 100000.0),
                "neighborhood" to neighborhood.trim().ifBlank { "Mission District" }.take(80),
                "distanceKm" to 2L,
                "meetupSpot" to meetupSpot.trim().take(120),
                "imageKey" to imageKey.take(200),
                "aiVerified" to aiVerified,
                "bumped" to bumped,
                "status" to ListingStatus.ACTIVE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleListingBump(listingId: String, bumped: Boolean): Result<Unit> {
        val path = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "Listing ID required." }
            db.collection("listings").document(listingId)
                .update(
                    mapOf(
                        "bumped" to bumped,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markListingSoldBySeller(listingId: String): Result<Unit> {
        val path = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "Listing ID required." }
            db.collection("listings").document(listingId)
                .update(
                    mapOf(
                        "status" to ListingStatus.SOLD.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteListing(listingId: String): Result<Unit> {
        val path = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "Listing ID required." }
            db.collection("listings").document(listingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeOrders(userId: String): Flow<List<EscrowOrder>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val buyerFlow = db.collection("orders")
            .whereEqualTo("buyerId", uid)
            .snapshots()
            .map { it.toObjects(EscrowOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val sellerFlow = db.collection("orders")
            .whereEqualTo("sellerId", uid)
            .snapshots()
            .map { it.toObjects(EscrowOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        emitAll(
            combine(buyerFlow, sellerFlow) { bought, sold ->
                (bought + sold)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }.logFirestoreErrors(uid, OperationType.LIST, "orders")
        )
    }

    suspend fun createEscrowOrder(
        listing: Listing,
        bundledItems: List<Listing>,
        deliveryMethod: DeliveryMethod,
        fulfillmentInfo: String
    ): Result<Unit> {
        var path = "orders"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "Invalid listing ID." }
            require(listing.sellerId != uid) { "You cannot purchase your own listing." }

            val allItems = listOf(listing) + bundledItems.filter { it.id != listing.id && it.sellerId == listing.sellerId }
            val subtotal = allItems.sumOf { it.priceUsd }
            val protectionFee = if (subtotal <= 0.0) 0.0 else ((subtotal * 0.05 + 0.75) * 100.0).roundToInt() / 100.0
            val shippingFee = if (deliveryMethod == DeliveryMethod.SAFE_MEETUP) {
                0.0
            } else if (allItems.size > 1) {
                3.50 // Bundled shipping discount
            } else {
                deliveryMethod.baseFeeUsd
            }
            val totalPaid = ((subtotal + protectionFee + shippingFee) * 100.0).roundToInt() / 100.0
            val totalCo2 = allItems.sumOf { it.co2SavedKg }
            val totalWater = allItems.sumOf { it.waterSavedLiters }
            val totalSavings = allItems.sumOf { (it.originalRetailUsd - it.priceUsd).coerceAtLeast(0.0) }

            val orderRef = db.collection("orders").document()
            path = orderRef.path
            val titleSummary = if (allItems.size > 1) {
                "${listing.title} (+${allItems.size - 1} bundled)"
            } else {
                listing.title
            }.take(120)

            val orderPayload = mapOf(
                "listingId" to listing.id,
                "listingTitle" to titleSummary,
                "bundleCount" to allItems.size.toLong(),
                "buyerId" to uid,
                "sellerId" to listing.sellerId,
                "sellerName" to listing.sellerName.ifBlank { "Verified Seller" }.take(80),
                "itemSubtotalUsd" to subtotal,
                "buyerProtectionFeeUsd" to protectionFee,
                "shippingFeeUsd" to shippingFee,
                "totalPaidUsd" to totalPaid,
                "deliveryMethod" to deliveryMethod.name,
                "fulfillmentInfo" to fulfillmentInfo.trim().ifBlank { "RELOOP-ESCROW-LOCKER" }.take(160),
                "escrowStatus" to EscrowStatus.HELD.name,
                "co2SavedKg" to totalCo2,
                "waterSavedLiters" to totalWater,
                "retailSavingsUsd" to totalSavings,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            orderRef.set(orderPayload).await()

            allItems.forEach { item ->
                db.collection("listings").document(item.id)
                    .update(
                        mapOf(
                            "status" to ListingStatus.RESERVED.name,
                            "buyerId" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markOrderShipped(orderId: String, fulfillmentInfo: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID required." }
            db.collection("orders").document(orderId)
                .update(
                    mapOf(
                        "escrowStatus" to EscrowStatus.SHIPPED.name,
                        "fulfillmentInfo" to fulfillmentInfo.trim().take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEscrowOutcome(order: EscrowOrder, newStatus: EscrowStatus): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank()) { "Order ID required." }
            require(newStatus == EscrowStatus.RELEASED || newStatus == EscrowStatus.DISPUTED) {
                "Invalid buyer outcome."
            }
            db.collection("orders").document(order.id)
                .update(
                    mapOf(
                        "escrowStatus" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            if (newStatus == EscrowStatus.RELEASED) {
                db.collection("listings").document(order.listingId)
                    .update(
                        mapOf(
                            "status" to ListingStatus.SOLD.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()

                // Update buyer's eco-impact totals atomically
                db.collection("users").document(uid)
                    .update(
                        mapOf(
                            "co2SavedKg" to FieldValue.increment(order.co2SavedKg),
                            "waterSavedLiters" to FieldValue.increment(order.waterSavedLiters),
                            "moneySavedUsd" to FieldValue.increment(order.retailSavingsUsd),
                            "dealsCompleted" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSwaps(userId: String): Flow<List<SwapProposal>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val proposedFlow = db.collection("swaps")
            .whereEqualTo("proposerId", uid)
            .snapshots()
            .map { it.toObjects(SwapProposal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val receivedFlow = db.collection("swaps")
            .whereEqualTo("recipientId", uid)
            .snapshots()
            .map { it.toObjects(SwapProposal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        emitAll(
            combine(proposedFlow, receivedFlow) { proposed, received ->
                (proposed + received)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }.logFirestoreErrors(uid, OperationType.LIST, "swaps")
        )
    }

    suspend fun createSwapProposal(
        proposerName: String,
        targetListing: Listing,
        offeredTitle: String,
        offeredCondition: ItemCondition
    ): Result<Unit> {
        var path = "swaps"
        return try {
            val uid = requireUserId()
            require(targetListing.id.isNotBlank()) { "Listing ID required." }
            require(targetListing.sellerId != uid) { "Cannot propose a swap on your own item." }
            val cleanOffer = offeredTitle.trim().take(120)
            require(cleanOffer.isNotEmpty()) { "Offered item title is required." }

            val docRef = db.collection("swaps").document()
            path = docRef.path
            val payload = mapOf(
                "proposerId" to uid,
                "proposerName" to proposerName.trim().ifBlank { "Circular Member" }.take(80),
                "recipientId" to targetListing.sellerId,
                "targetListingId" to targetListing.id,
                "targetTitle" to targetListing.title.take(120),
                "offeredTitle" to cleanOffer,
                "offeredCondition" to offeredCondition.name,
                "status" to SwapStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSwapStatus(swapId: String, newStatus: SwapStatus): Result<Unit> {
        val path = "swaps/$swapId"
        return try {
            requireUserId()
            require(swapId.isNotBlank()) { "Swap ID required." }
            db.collection("swaps").document(swapId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
