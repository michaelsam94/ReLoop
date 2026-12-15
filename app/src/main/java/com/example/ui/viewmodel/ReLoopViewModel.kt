package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ReLoopAiRepository
import com.example.data.CardHold
import com.example.data.compressListingJpeg
import com.example.data.model.AiListingDraft
import com.example.data.model.AiTaskState
import com.example.data.model.CleanedImageResult
import com.example.data.model.DealRating
import com.example.data.model.DeliveryMethod
import com.example.data.model.DropAlert
import com.example.data.model.EscrowOrder
import com.example.data.model.EscrowStatus
import com.example.data.model.ItemCondition
import com.example.data.model.Listing
import com.example.data.model.MarketplaceCategory
import com.example.data.model.SwapProposal
import com.example.data.model.SwapStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VisualSearchResult
import com.example.data.model.WardrobeItem
import com.example.data.repository.MarketplaceRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ReLoopVM"
private const val STOP_TIMEOUT_MS = 5000L

data class SellPrefill(
    val wardrobeItemId: String = "",
    val title: String = "",
    val category: MarketplaceCategory = MarketplaceCategory.FASHION,
    val brand: String = "",
    val color: String = "",
    val condition: ItemCondition = ItemCondition.GENTLY_USED,
    val suggestedPriceUsd: Double = 0.0,
    val originalRetailUsd: Double = 0.0,
    val imageKey: String = "",
    val imageUrl: String = ""
)

class ReLoopViewModel(
    private val repository: MarketplaceRepository,
    private val aiRepository: ReLoopAiRepository,
    val currentUserId: String,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(errorLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $errorLabel", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $errorLabel"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val activeListingsState: StateFlow<UiState<List<Listing>>> =
        repository.observeActiveListings().toUiStateFlow("marketplace listings")

    val myListingsState: StateFlow<UiState<List<Listing>>> =
        repository.observeMyListings(currentUserId).toUiStateFlow("my listings")

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("profile")

    val wardrobeState: StateFlow<UiState<List<WardrobeItem>>> =
        repository.observeWardrobe(currentUserId).toUiStateFlow("wardrobe")

    val alertsState: StateFlow<UiState<List<DropAlert>>> =
        repository.observeAlerts(currentUserId).toUiStateFlow("drop alerts")

    val ordersState: StateFlow<UiState<List<EscrowOrder>>> =
        repository.observeOrders(currentUserId).toUiStateFlow("escrow orders")

    val swapsState: StateFlow<UiState<List<SwapProposal>>> =
        repository.observeSwaps(currentUserId).toUiStateFlow("swap proposals")

    val ratingsState: StateFlow<UiState<List<DealRating>>> =
        repository.observeMyRatings(currentUserId).toUiStateFlow("ratings")

    private val _aiListingState = MutableStateFlow<AiTaskState<AiListingDraft>>(AiTaskState.Idle)
    val aiListingState: StateFlow<AiTaskState<AiListingDraft>> = _aiListingState.asStateFlow()

    private val _aiBackgroundState = MutableStateFlow<AiTaskState<CleanedImageResult>>(AiTaskState.Idle)
    val aiBackgroundState: StateFlow<AiTaskState<CleanedImageResult>> = _aiBackgroundState.asStateFlow()

    private val _visualSearchState = MutableStateFlow<AiTaskState<VisualSearchResult>>(AiTaskState.Idle)
    val visualSearchState: StateFlow<AiTaskState<VisualSearchResult>> = _visualSearchState.asStateFlow()

    private val _sellPrefill = MutableStateFlow<SellPrefill?>(null)
    val sellPrefill: StateFlow<SellPrefill?> = _sellPrefill.asStateFlow()

    private val _feedbackBanner = MutableStateFlow<String?>(null)
    val feedbackBanner: StateFlow<String?> = _feedbackBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var viewerLat: Double? = null
    private var viewerLng: Double? = null

    fun updateViewerLocation(latitude: Double, longitude: Double) {
        viewerLat = latitude
        viewerLng = longitude
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(firebaseUser).onFailure { err ->
                _feedbackBanner.value = err.localizedMessage ?: "Failed to initialize profile."
            }
        }
    }

    fun clearFeedback() {
        _feedbackBanner.value = null
    }

    fun setSellPrefill(prefill: SellPrefill?) {
        _sellPrefill.value = prefill
    }

    fun resetAiListing() {
        _aiListingState.value = AiTaskState.Idle
        _aiBackgroundState.value = AiTaskState.Idle
    }

    fun clearVisualSearch() {
        _visualSearchState.value = AiTaskState.Idle
    }

    fun analyzePhotoForListing(bitmap: Bitmap) {
        viewModelScope.launch {
            _aiListingState.value = AiTaskState.Loading
            try {
                val draft = aiRepository.generateListingFromPhoto(bitmap)
                _aiListingState.value = AiTaskState.Success(draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI listing timed out", e)
                _aiListingState.value = AiTaskState.Error("AI listing analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI listing analysis failed", e)
                _aiListingState.value = AiTaskState.Error(e.localizedMessage ?: "AI analysis failed.")
            }
        }
    }

    fun cleanPhotoBackground(bitmap: Bitmap) {
        viewModelScope.launch {
            _aiBackgroundState.value = AiTaskState.Loading
            try {
                val cleaned = aiRepository.cleanItemBackground(bitmap)
                _aiBackgroundState.value = AiTaskState.Success(CleanedImageResult(cleaned))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI background cleanup timed out", e)
                _aiBackgroundState.value = AiTaskState.Error("Background cleanup timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI background cleanup failed", e)
                _aiBackgroundState.value = AiTaskState.Error(e.localizedMessage ?: "AI background cleanup failed.")
            }
        }
    }

    fun runVisualThriftSearch(bitmap: Bitmap) {
        viewModelScope.launch {
            _visualSearchState.value = AiTaskState.Loading
            try {
                val result = aiRepository.analyzeVisualSearchQuery(bitmap)
                _visualSearchState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Visual search timed out", e)
                _visualSearchState.value = AiTaskState.Error("Visual search timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Visual search failed", e)
                _visualSearchState.value = AiTaskState.Error(e.localizedMessage ?: "Visual search failed.")
            }
        }
    }

    fun publishListing(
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
        meetupSpot: String,
        imageKey: String,
        aiVerified: Boolean,
        bumped: Boolean,
        wardrobeItemId: String = "",
        photo: Bitmap? = null,
        existingImageUrl: String = "",
        onPublished: () -> Unit
    ) {
        val profile = (profileState.value as? UiState.Success)?.data
        val sellerName = profile?.displayName ?: firebaseUser.displayName ?: "Circular Member"
        val neighborhood = profile?.neighborhood ?: "Mission District"
        val sellerPro = profile?.sellerPro ?: false

        viewModelScope.launch {
            _isBusy.value = true
            val imageJpeg = try {
                photo?.let { compressListingJpeg(it) }
            } catch (e: Exception) {
                _feedbackBanner.value = e.localizedMessage ?: "Could not prepare the photo."
                _isBusy.value = false
                return@launch
            }
            repository.publishListing(
                sellerName = sellerName,
                sellerPro = sellerPro,
                title = title,
                description = description,
                category = category,
                brand = brand,
                color = color,
                condition = condition,
                priceUsd = priceUsd,
                originalRetailUsd = originalRetailUsd,
                co2SavedKg = co2SavedKg,
                waterSavedLiters = waterSavedLiters,
                neighborhood = neighborhood,
                meetupSpot = meetupSpot,
                imageKey = imageKey,
                aiVerified = aiVerified,
                bumped = bumped,
                imageJpeg = imageJpeg,
                existingImageUrl = existingImageUrl,
                latitude = viewerLat,
                longitude = viewerLng
            ).onSuccess {
                if (wardrobeItemId.isNotBlank()) {
                    repository.markWardrobeItemListed(wardrobeItemId, true)
                }
                _sellPrefill.value = null
                _feedbackBanner.value = "Listing published! 0% seller fee applied."
                onPublished()
            }.onFailure { err ->
                _feedbackBanner.value = err.localizedMessage ?: "Could not publish listing."
            }
            _isBusy.value = false
        }
    }

    fun toggleBump(listing: Listing) {
        viewModelScope.launch {
            repository.toggleListingBump(listing.id, !listing.bumped)
                .onSuccess {
                    _feedbackBanner.value = if (!listing.bumped) {
                        "Listing boosted to top of search feeds!"
                    } else {
                        "Boost removed from listing."
                    }
                }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not update bump." }
        }
    }

    fun markListingSold(listingId: String) {
        viewModelScope.launch {
            repository.markListingSoldBySeller(listingId)
                .onSuccess { _feedbackBanner.value = "Listing marked as sold." }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Update failed." }
        }
    }

    fun deleteListing(listingId: String) {
        viewModelScope.launch {
            repository.deleteListing(listingId)
                .onSuccess { _feedbackBanner.value = "Listing removed." }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Delete failed." }
        }
    }

    fun placeEscrowOrder(
        listing: Listing,
        bundledItems: List<Listing>,
        deliveryMethod: DeliveryMethod,
        fulfillmentInfo: String,
        payment: CardHold?,
        shipFrom: String,
        shipTo: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createEscrowOrder(
                listing,
                bundledItems,
                deliveryMethod,
                fulfillmentInfo,
                payment,
                shipFrom,
                shipTo
            )
                .onSuccess {
                    _feedbackBanner.value = "Funds safely held in Escrow until delivery confirmation."
                    onComplete()
                }
                .onFailure { err ->
                    _feedbackBanner.value = err.localizedMessage ?: "Checkout failed."
                }
            _isBusy.value = false
        }
    }

    fun markOrderShipped(orderId: String, fulfillmentInfo: String) {
        viewModelScope.launch {
            repository.markOrderShipped(orderId, fulfillmentInfo)
                .onSuccess { _feedbackBanner.value = "Marked as shipped / ready for safe meetup." }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Failed to update order." }
        }
    }

    fun confirmEscrowOutcome(order: EscrowOrder, status: EscrowStatus) {
        viewModelScope.launch {
            repository.updateEscrowOutcome(order, status)
                .onSuccess {
                    _feedbackBanner.value = when (status) {
                        EscrowStatus.RELEASED -> "Escrow released and the card hold was captured."
                        EscrowStatus.REFUNDED -> "Refund recorded. The items are back on the market."
                        else -> "Dispute opened. Items stay reserved until the seller refunds or you release the hold."
                    }
                }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Failed to update escrow." }
        }
    }

    fun proposeSwap(
        targetListing: Listing,
        offeredListing: Listing,
        onComplete: () -> Unit
    ) {
        val profile = (profileState.value as? UiState.Success)?.data
        val proposerName = profile?.displayName ?: firebaseUser.displayName ?: "Circular Member"
        viewModelScope.launch {
            _isBusy.value = true
            repository.createSwapProposal(proposerName, targetListing, offeredListing)
                .onSuccess {
                    _feedbackBanner.value = "Swap proposal sent!"
                    onComplete()
                }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Failed to propose swap." }
            _isBusy.value = false
        }
    }

    fun updateSwap(swapId: String, newStatus: SwapStatus) {
        viewModelScope.launch {
            repository.updateSwapStatus(swapId, newStatus)
                .onSuccess { _feedbackBanner.value = "Swap updated to ${newStatus.label}." }
                .onFailure { err ->
                    _feedbackBanner.value = err.localizedMessage
                        ?: "This listing is no longer available to swap."
                }
        }
    }

    fun rateSeller(order: EscrowOrder, stars: Int) {
        viewModelScope.launch {
            repository.submitBuyerRating(order, stars)
                .onSuccess { _feedbackBanner.value = "Thanks for rating this seller." }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not save rating." }
        }
    }

    fun addWardrobeItem(
        title: String,
        category: MarketplaceCategory,
        brand: String,
        color: String,
        condition: ItemCondition,
        purchasePriceUsd: Double,
        wearCount: Long,
        imageKey: String,
        photo: Bitmap?,
        onAdded: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val imageJpeg = try {
                photo?.let { compressListingJpeg(it) }
            } catch (e: Exception) {
                _feedbackBanner.value = e.localizedMessage ?: "Could not prepare the photo."
                _isBusy.value = false
                return@launch
            }
            repository.addWardrobeItem(
                title,
                category,
                brand,
                color,
                condition,
                purchasePriceUsd,
                wearCount,
                imageKey,
                imageJpeg
            )
                .onSuccess {
                    _feedbackBanner.value = "Added to your digitized wardrobe."
                    onAdded()
                }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Failed to add wardrobe item." }
            _isBusy.value = false
        }
    }

    fun logWear(item: WardrobeItem) {
        viewModelScope.launch {
            repository.incrementWardrobeWear(item.id, item.wearCount)
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not update wear count." }
        }
    }

    fun deleteWardrobeItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteWardrobeItem(itemId)
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not delete item." }
        }
    }

    fun createDropAlert(keyword: String, category: String, maxBudgetUsd: Double, radiusKm: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createDropAlert(keyword, category, maxBudgetUsd, radiusKm)
                .onSuccess {
                    _feedbackBanner.value = "Drop alert saved! You'll see matches right away."
                    onDone()
                }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not save alert." }
            _isBusy.value = false
        }
    }

    fun toggleAlert(alert: DropAlert) {
        viewModelScope.launch {
            repository.toggleDropAlert(alert.id, !alert.active)
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not toggle alert." }
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            repository.deleteDropAlert(alertId)
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not remove alert." }
        }
    }

    fun updateSellerPro(active: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateSellerPro(active)
                .onSuccess {
                    _feedbackBanner.value = if (active) {
                        "Seller Pro is active at \$9.99 per month."
                    } else {
                        "Seller Pro billing canceled."
                    }
                }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not update Seller Pro." }
            _isBusy.value = false
        }
    }

    fun savePushToken(token: String) {
        viewModelScope.launch {
            repository.saveFcmToken(token)
        }
    }

    fun updateProfile(displayName: String, neighborhood: String, sellerPro: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfileSettings(displayName, neighborhood, sellerPro)
                .onSuccess { _feedbackBanner.value = "Profile & Seller Pro settings saved." }
                .onFailure { err -> _feedbackBanner.value = err.localizedMessage ?: "Could not save profile." }
            _isBusy.value = false
        }
    }
}
