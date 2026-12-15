package com.example.data.model

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MarketplaceCategory(
    val label: String,
    val shortLabel: String,
    val defaultCo2Kg: Double,
    val defaultWaterLiters: Double
) {
    FASHION("Circular Fashion", "Fashion", 9.5, 2700.0),
    TECH("Refurbished Tech", "Tech", 42.0, 1200.0),
    FOOD_RESCUE("Food Rescue", "Food", 2.8, 340.0),
    FREECYCLE("Freecycle", "Free", 6.0, 650.0);

    companion object {
        fun fromRaw(raw: String?): MarketplaceCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FASHION
    }
}

enum class ItemCondition(val label: String, val badgeText: String) {
    LIKE_NEW("Like New", "Like New"),
    GENTLY_USED("Gently Used", "Gently Used"),
    REFURBISHED_A("Refurbished Grade A", "Grade A Certified"),
    FREE_SHARE("Free Neighborhood Share", "Freecycle"),
    SURPLUS_BAG("Same-Day Surplus Bag", "50-70% Off Rescue");

    companion object {
        fun fromRaw(raw: String?): ItemCondition =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GENTLY_USED
    }
}

enum class ListingStatus(val label: String) {
    ACTIVE("Active"),
    RESERVED("In Escrow"),
    SOLD("Sold");

    companion object {
        fun fromRaw(raw: String?): ListingStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class DeliveryMethod(val label: String, val baseFeeUsd: Double) {
    COURIER_LABEL("Integrated Courier Label", 4.50),
    SAFE_MEETUP("Safe-Exchange Meetup Spot", 0.00);

    companion object {
        fun fromRaw(raw: String?): DeliveryMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COURIER_LABEL
    }
}

enum class EscrowStatus(val label: String) {
    HELD("Escrow Held"),
    SHIPPED("In Transit / Ready"),
    RELEASED("Funds Released"),
    DISPUTED("Under Review"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String?): EscrowStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HELD
    }
}

enum class SwapStatus(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): SwapStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val verifiedIdentity: Boolean = true,
    val sellerPro: Boolean = false,
    val responseBadge: String = "Fast (<1h)",
    val neighborhood: String = "Mission District",
    val co2SavedKg: Double = 0.0,
    val waterSavedLiters: Double = 0.0,
    val moneySavedUsd: Double = 0.0,
    val dealsCompleted: Long = 0L,
    val ratingAvg: Double = 5.0,
    val subscriptionStatus: String = "NONE",
    val subscriptionPriceUsd: Double = 0.0,
    val fcmToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WardrobeItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = MarketplaceCategory.FASHION.name,
    val brand: String = "",
    val color: String = "",
    val condition: String = ItemCondition.GENTLY_USED.name,
    val purchasePriceUsd: Double = 0.0,
    val wearCount: Long = 0L,
    val listedOnMarket: Boolean = false,
    val imageKey: String = "",
    val imageUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val costPerWearUsd: Double
        get() = if (wearCount <= 0L) purchasePriceUsd else purchasePriceUsd / wearCount.toDouble()
}

@Keep
@IgnoreExtraProperties
data class DropAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val keyword: String = "",
    val category: String = "ALL",
    val maxBudgetUsd: Double = 100.0,
    val radiusKm: Long = 10L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Listing(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val sellerVerified: Boolean = true,
    val sellerPro: Boolean = false,
    val title: String = "",
    val description: String = "",
    val category: String = MarketplaceCategory.FASHION.name,
    val brand: String = "",
    val color: String = "",
    val condition: String = ItemCondition.GENTLY_USED.name,
    val priceUsd: Double = 0.0,
    val originalRetailUsd: Double = 0.0,
    val co2SavedKg: Double = 0.0,
    val waterSavedLiters: Double = 0.0,
    val neighborhood: String = "Mission District",
    val distanceKm: Long = 2L,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val swapRecipientId: String = "",
    val meetupSpot: String = "Public Library Safe-Exchange Locker",
    val imageKey: String = "",
    val imageUrl: String = "",
    val aiVerified: Boolean = false,
    val bumped: Boolean = false,
    val status: String = ListingStatus.ACTIVE.name,
    val buyerId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EscrowOrder(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingIds: List<String> = emptyList(),
    val listingTitle: String = "",
    val bundleCount: Long = 1L,
    val buyerId: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val itemSubtotalUsd: Double = 0.0,
    val buyerProtectionFeeUsd: Double = 0.0,
    val shippingFeeUsd: Double = 0.0,
    val totalPaidUsd: Double = 0.0,
    val deliveryMethod: String = DeliveryMethod.COURIER_LABEL.name,
    val fulfillmentInfo: String = "",
    val escrowStatus: String = EscrowStatus.HELD.name,
    val co2SavedKg: Double = 0.0,
    val waterSavedLiters: Double = 0.0,
    val retailSavingsUsd: Double = 0.0,
    val paymentStatus: String = "",
    val paymentBrand: String = "",
    val paymentLast4: String = "",
    val trackingNumber: String = "",
    val shipFrom: String = "",
    val shipTo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SwapProposal(
    @DocumentId val id: String = "",
    val proposerId: String = "",
    val proposerName: String = "",
    val recipientId: String = "",
    val targetListingId: String = "",
    val targetTitle: String = "",
    val offeredTitle: String = "",
    val offeredListingId: String = "",
    val offeredCondition: String = ItemCondition.GENTLY_USED.name,
    val status: String = SwapStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DealRating(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val raterId: String = "",
    val rateeId: String = "",
    val stars: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AiListingDraft(
    val title: String,
    val category: MarketplaceCategory,
    val brand: String,
    val color: String,
    val condition: ItemCondition,
    val suggestedPriceUsd: Double,
    val originalRetailUsd: Double,
    val priceReasoning: String,
    val description: String,
    val co2SavedKg: Double,
    val waterSavedLiters: Double
)

data class VisualSearchResult(
    val itemSummary: String,
    val category: MarketplaceCategory,
    val keywords: List<String>,
    val color: String,
    val estimatedResaleUsd: Double
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class CleanedImageResult(
    val bitmap: Bitmap
)
