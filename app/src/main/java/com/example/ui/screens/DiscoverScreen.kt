package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CardHold
import com.example.data.buildCourierLabel
import com.example.data.cardHoldFromInput
import com.example.data.formatDistanceLabel
import com.example.data.listingMatchesAlert
import com.example.data.model.AiTaskState
import com.example.data.model.DeliveryMethod
import com.example.data.model.DropAlert
import com.example.data.model.ItemCondition
import com.example.data.model.Listing
import com.example.data.model.MarketplaceCategory
import com.example.data.model.UiState
import com.example.data.model.VisualSearchResult
import com.example.data.model.WardrobeItem
import com.example.ui.components.ConditionBadge
import com.example.ui.components.EcoSavingsPill
import com.example.ui.components.ListingArtwork
import com.example.ui.components.decodeBitmapFromUri
import com.example.ui.components.decodeSampleBitmap
import com.example.ui.components.formatUsd
import java.util.Locale
import kotlin.math.roundToInt

private val SAFE_MEETUP_SPOTS = listOf(
    "Mission Public Library Safe-Exchange Locker",
    "Civic Center Police Safe Meetup Zone",
    "Valencia Roastery Community Table"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    currentUserId: String,
    listingsState: UiState<List<Listing>>,
    wardrobeState: UiState<List<WardrobeItem>>,
    myListingsState: UiState<List<Listing>>,
    alertsState: UiState<List<DropAlert>>,
    visualSearchState: AiTaskState<VisualSearchResult>,
    buyerNeighborhood: String,
    viewerLat: Double?,
    viewerLng: Double?,
    isBusy: Boolean,
    onRunVisualSearch: (Bitmap) -> Unit,
    onClearVisualSearch: () -> Unit,
    onNavigateToSell: () -> Unit,
    onNavigateToAlerts: () -> Unit,
    onPlaceEscrowOrder: (Listing, List<Listing>, DeliveryMethod, String, CardHold?, String, String, () -> Unit) -> Unit,
    onProposeSwap: (Listing, Listing, () -> Unit) -> Unit,
    onToggleBump: (Listing) -> Unit,
    onMarkSold: (String) -> Unit,
    onDeleteListing: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MarketplaceCategory?>(null) }
    var selectedListing by remember { mutableStateOf<Listing?>(null) }
    var showVisualSearchPicker by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            decodeBitmapFromUri(context, uri)?.let { bmp ->
                onRunVisualSearch(bmp)
            }
        }
    }

    val allListings = (listingsState as? UiState.Success)?.data.orEmpty()
    val alerts = (alertsState as? UiState.Success)?.data.orEmpty()
    val matchedAlertIds = remember(allListings, alerts) {
        allListings.filter { listing ->
            alerts.any { alert -> listingMatchesAlert(listing, alert, viewerLat, viewerLng) }
        }.map { it.id }.toSet()
    }

    val visualMatch = (visualSearchState as? AiTaskState.Success)?.data

    val filteredListings = remember(allListings, searchQuery, selectedCategory, visualMatch) {
        allListings.filter { listing ->
            val catOk = selectedCategory == null || listing.category == selectedCategory?.name
            val textOk = searchQuery.isBlank() ||
                listing.title.contains(searchQuery, ignoreCase = true) ||
                listing.brand.contains(searchQuery, ignoreCase = true) ||
                listing.description.contains(searchQuery, ignoreCase = true)
            val visualOk = if (visualMatch == null) {
                true
            } else {
                val hay = "${listing.title} ${listing.brand} ${listing.color} ${listing.description}".lowercase()
                listing.category == visualMatch.category.name ||
                    visualMatch.keywords.any { kw -> hay.contains(kw.lowercase()) }
            }
            catOk && textOk && visualOk
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 680.dp) 2 else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(columns) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "ReLoop Market",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Verified circular goods • 0% seller fee",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = if (matchedAlertIds.isNotEmpty()) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .clickable { onNavigateToAlerts() }
                                    .testTag("drop_alerts_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = "Drop Alerts",
                                        tint = if (matchedAlertIds.isNotEmpty()) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (matchedAlertIds.isNotEmpty()) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${matchedAlertIds.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search jackets, tech, bakery bags...") },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("discover_search_input")
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .size(54.dp)
                                .clickable { showVisualSearchPicker = true }
                                .testTag("visual_thrift_search_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Visual Thrift Search",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    when (visualSearchState) {
                        is AiTaskState.Loading -> {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "Running Visual Thrift Search with Gemini Vision...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        is AiTaskState.Success -> {
                            val match = visualSearchState.data
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                                ),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Visual Match: ${match.itemSummary}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        IconButton(onClick = onClearVisualSearch, modifier = Modifier.size(28.dp)) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Clear visual search",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${match.category.label} • Est. ${formatUsd(match.estimatedResaleUsd)} • Tags: ${match.keywords.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                        is AiTaskState.Error -> {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                ),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = visualSearchState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onClearVisualSearch) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                        AiTaskState.Idle -> Unit
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All Circular") },
                            modifier = Modifier.testTag("category_chip_all")
                        )
                        MarketplaceCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    selectedCategory = if (selectedCategory == cat) null else cat
                                },
                                label = { Text(cat.shortLabel) },
                                modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            when (listingsState) {
                is UiState.Loading -> {
                    item(span = { GridItemSpan(columns) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(span = { GridItemSpan(columns) }) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Text(
                                text = listingsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (filteredListings.isEmpty()) {
                        item(span = { GridItemSpan(columns) }) {
                            EmptyMarketplaceCard(
                                hasActiveFilters = searchQuery.isNotBlank() || selectedCategory != null || visualMatch != null,
                                onResetFilters = {
                                    searchQuery = ""
                                    selectedCategory = null
                                    onClearVisualSearch()
                                },
                                onNavigateToSell = onNavigateToSell
                            )
                        }
                    } else {
                        items(filteredListings, key = { it.id }) { listing ->
                            ListingCard(
                                listing = listing,
                                isMatchedByAlert = listing.id in matchedAlertIds,
                                isOwnListing = listing.sellerId == currentUserId,
                                distanceLabel = formatDistanceLabel(listing, viewerLat, viewerLng),
                                onClick = { selectedListing = listing }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showVisualSearchPicker) {
        ModalBottomSheet(
            onDismissRequest = { showVisualSearchPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Visual \"Thrift\" Search",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Upload any jacket, tech gadget, or item photo and Gemini Vision will extract style, category, and matching second-hand keywords.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        showVisualSearchPicker = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("visual_search_pick_gallery")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pick Photo from Device")
                }

                Text(
                    text = "Or test immediately with a studio reference:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SampleThumbButton(
                        drawableRes = R.drawable.img_sample_jacket_1797331997873,
                        label = "Jacket",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showVisualSearchPicker = false
                            decodeSampleBitmap(context, "sample_jacket")?.let(onRunVisualSearch)
                        }
                    )
                    SampleThumbButton(
                        drawableRes = R.drawable.img_sample_tech_1797331998470,
                        label = "Audio",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showVisualSearchPicker = false
                            decodeSampleBitmap(context, "sample_tech")?.let(onRunVisualSearch)
                        }
                    )
                    SampleThumbButton(
                        drawableRes = R.drawable.img_sample_bakery_1797331997531,
                        label = "Bakery",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showVisualSearchPicker = false
                            decodeSampleBitmap(context, "sample_bakery")?.let(onRunVisualSearch)
                        }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    val activeDetail = selectedListing
    if (activeDetail != null) {
        val sellerOtherItems = remember(allListings, activeDetail) {
            allListings.filter { it.sellerId == activeDetail.sellerId && it.id != activeDetail.id }
        }
        val myListings = (myListingsState as? UiState.Success)?.data.orEmpty()
            .filter { it.sellerId == currentUserId && it.status == "ACTIVE" && it.id != activeDetail.id }
        ListingDetailSheet(
            listing = activeDetail,
            sellerBundleCandidates = sellerOtherItems,
            myListings = myListings,
            buyerNeighborhood = buyerNeighborhood,
            isOwnListing = activeDetail.sellerId == currentUserId,
            isBusy = isBusy,
            onDismiss = { selectedListing = null },
            onPlaceEscrowOrder = { bundled, method, info, payment, shipFrom, shipTo ->
                onPlaceEscrowOrder(activeDetail, bundled, method, info, payment, shipFrom, shipTo) {
                    selectedListing = null
                }
            },
            onProposeSwap = { offered ->
                onProposeSwap(activeDetail, offered) {
                    selectedListing = null
                }
            },
            onToggleBump = {
                onToggleBump(activeDetail)
                selectedListing = null
            },
            onMarkSold = {
                onMarkSold(activeDetail.id)
                selectedListing = null
            },
            onDelete = {
                onDeleteListing(activeDetail.id)
                selectedListing = null
            }
        )
    }
}

@Composable
private fun SampleThumbButton(
    drawableRes: Int,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun EmptyMarketplaceCard(
    hasActiveFilters: Boolean,
    onResetFilters: () -> Unit,
    onNavigateToSell: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_circular_1797331994948),
                contentDescription = "Circular marketplace showcase",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(MaterialTheme.shapes.medium)
            )
            Text(
                text = if (hasActiveFilters) "No circular matches yet" else "Start the neighborhood loop",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = if (hasActiveFilters) {
                    "Try clearing your filters or saving a Drop Alert to catch the next match."
                } else {
                    "Snap 1 photo with Gemini AI to auto-detect brand, condition, smart price, and eco-impact in seconds."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasActiveFilters) {
                OutlinedButton(onClick = onResetFilters) {
                    Text("Reset Filters")
                }
            } else {
                Button(
                    onClick = onNavigateToSell,
                    modifier = Modifier.testTag("empty_state_sell_cta")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("List First Item with 1-Photo AI")
                }
            }
        }
    }
}

@Composable
private fun ListingCard(
    listing: Listing,
    isMatchedByAlert: Boolean,
    isOwnListing: Boolean,
    distanceLabel: String,
    onClick: () -> Unit
) {
    val category = MarketplaceCategory.fromRaw(listing.category)
    val condition = ItemCondition.fromRaw(listing.condition)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("listing_card_${listing.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (listing.bumped) 1.5.dp else 1.dp,
            color = if (listing.bumped) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                ListingArtwork(
                    imageKey = listing.imageKey,
                    category = category,
                    contentDescription = listing.title,
                    modifier = Modifier.fillMaxSize(),
                    imageUrl = listing.imageUrl
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (listing.bumped) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondary,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = "Boosted",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "BUMPED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondary
                                )
                            }
                        }
                    }
                    if (isMatchedByAlert) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = "ALERT MATCH",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                EcoSavingsPill(
                    co2Kg = listing.co2SavedKg,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                )
                if (listing.aiVerified) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "AI Verified",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "AI Graded",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ConditionBadge(condition = condition)
                    Text(
                        text = distanceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = listing.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatUsd(listing.priceUsd),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (listing.originalRetailUsd > listing.priceUsd && listing.priceUsd > 0.0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = formatUsd(listing.originalRetailUsd),
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = TextDecoration.LineThrough,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (listing.sellerVerified) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified Seller",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (isOwnListing) "Your Listing" else listing.sellerName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListingDetailSheet(
    listing: Listing,
    sellerBundleCandidates: List<Listing>,
    myListings: List<Listing>,
    buyerNeighborhood: String,
    isOwnListing: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPlaceEscrowOrder: (List<Listing>, DeliveryMethod, String, CardHold?, String, String) -> Unit,
    onProposeSwap: (Listing) -> Unit,
    onToggleBump: () -> Unit,
    onMarkSold: () -> Unit,
    onDelete: () -> Unit
) {
    val category = MarketplaceCategory.fromRaw(listing.category)
    val condition = ItemCondition.fromRaw(listing.condition)
    var selectedBundleIds by remember { mutableStateOf(setOf<String>()) }
    var deliveryMethod by remember { mutableStateOf(DeliveryMethod.COURIER_LABEL) }
    var selectedMeetupSpot by remember { mutableStateOf(listing.meetupSpot.ifBlank { SAFE_MEETUP_SPOTS.first() }) }
    var showSwapForm by remember { mutableStateOf(false) }
    var selectedOfferId by remember(myListings) { mutableStateOf(myListings.firstOrNull()?.id.orEmpty()) }
    var previewEscrow by remember { mutableStateOf(false) }
    var cardNumber by remember { mutableStateOf("") }
    var cardExpiry by remember { mutableStateOf("") }
    var cardCvc by remember { mutableStateOf("") }
    val cardClock = remember {
        java.util.Calendar.getInstance()
    }
    val cardHold = cardHoldFromInput(
        cardNumber,
        cardExpiry,
        cardCvc,
        cardClock.get(java.util.Calendar.YEAR),
        cardClock.get(java.util.Calendar.MONTH) + 1
    )

    val bundledItems = remember(sellerBundleCandidates, selectedBundleIds) {
        sellerBundleCandidates.filter { it.id in selectedBundleIds }
    }
    val itemSubtotal = listing.priceUsd + bundledItems.sumOf { it.priceUsd }
    val protectionFee = if (itemSubtotal <= 0.0) 0.0 else ((itemSubtotal * 0.05 + 0.75) * 100.0).roundToInt() / 100.0
    val shippingFee = if (deliveryMethod == DeliveryMethod.SAFE_MEETUP) {
        0.0
    } else if (bundledItems.isNotEmpty()) {
        3.50
    } else {
        deliveryMethod.baseFeeUsd
    }
    val totalUsd = ((itemSubtotal + protectionFee + shippingFee) * 100.0).roundToInt() / 100.0
    val courierLabel = remember(listing.id, listing.neighborhood, buyerNeighborhood) {
        buildCourierLabel(listing.id, listing.neighborhood, buyerNeighborhood)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                ListingArtwork(
                    imageKey = listing.imageKey,
                    category = category,
                    contentDescription = listing.title,
                    modifier = Modifier.fillMaxSize(),
                    imageUrl = listing.imageUrl
                )
                EcoSavingsPill(
                    co2Kg = listing.co2SavedKg,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConditionBadge(condition = condition)
                AssistChip(
                    onClick = {},
                    label = { Text(category.label) }
                )
            }

            Text(text = listing.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = listing.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Brand: ${listing.brand.ifBlank { "Unbranded" }} • ${listing.color}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Water saved: ${listing.waterSavedLiters.roundToInt()} L",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()

            if (isOwnListing) {
                Text(
                    text = "Seller Controls",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleBump,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (listing.bumped) "Unbump" else "Bump ($1.99 Boost)")
                    }
                    OutlinedButton(
                        onClick = onMarkSold,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Mark Sold")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { previewEscrow = !previewEscrow }) {
                        Text(if (previewEscrow) "Hide Buyer Escrow Preview" else "Preview Buyer Escrow Checkout")
                    }
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
            }

            if (!isOwnListing || previewEscrow) {
                if (sellerBundleCandidates.isNotEmpty()) {
                    Text(
                        text = "Bundle from ${listing.sellerName}'s Closet (Save on Shipping)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    sellerBundleCandidates.take(3).forEach { candidate ->
                        val checked = candidate.id in selectedBundleIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedBundleIds = if (checked) {
                                        selectedBundleIds - candidate.id
                                    } else {
                                        selectedBundleIds + candidate.id
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedBundleIds = if (isChecked) {
                                        selectedBundleIds + candidate.id
                                    } else {
                                        selectedBundleIds - candidate.id
                                    }
                                }
                            )
                            Text(
                                text = "${candidate.title} (${formatUsd(candidate.priceUsd)})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Text(
                    text = "Safe Fulfillment",
                    style = MaterialTheme.typography.titleSmall
                )
                DeliveryMethod.entries.forEach { method ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deliveryMethod = method },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = deliveryMethod == method,
                            onClick = { deliveryMethod = method }
                        )
                        Icon(
                            imageVector = if (method == DeliveryMethod.COURIER_LABEL) {
                                Icons.Filled.LocalShipping
                            } else {
                                Icons.Filled.LocationOn
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${method.label} (${if (method == DeliveryMethod.SAFE_MEETUP) "Free" else formatUsd(if (bundledItems.isNotEmpty()) 3.50 else method.baseFeeUsd)})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                if (deliveryMethod == DeliveryMethod.SAFE_MEETUP) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SAFE_MEETUP_SPOTS.forEach { spot ->
                            FilterChip(
                                selected = selectedMeetupSpot == spot,
                                onClick = { selectedMeetupSpot = spot },
                                label = { Text(spot.substringBefore(" Safe")) }
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Courier label ${courierLabel.trackingNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "From ${courierLabel.shipFrom} to ${courierLabel.shipTo}. Neighborhoods only.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Escrow Payment Protection Breakdown",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        FeeRow("Item Subtotal", formatUsd(itemSubtotal))
                        FeeRow("Buyer Protection (5% + $0.75)", formatUsd(protectionFee))
                        FeeRow("Fulfillment", formatUsd(shippingFee))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        FeeRow("Total Held in Escrow", formatUsd(totalUsd), bold = true)
                    }
                }

                if (totalUsd > 0.0 && !isOwnListing) {
                    OutlinedTextField(
                        value = cardNumber,
                        onValueChange = { cardNumber = it.filter { ch -> ch.isDigit() || ch == ' ' }.take(23) },
                        label = { Text("Card number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cardExpiry,
                            onValueChange = { cardExpiry = it.filter { ch -> ch.isDigit() || ch == '/' }.take(5) },
                            label = { Text("MM/YY") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cardCvc,
                            onValueChange = { cardCvc = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("CVC") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = cardHold?.let { "${it.brand} •••• ${it.last4} authorized into escrow." }
                            ?: "Enter a valid card. Only the brand and last four digits are saved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isOwnListing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val info = if (deliveryMethod == DeliveryMethod.COURIER_LABEL) {
                                    courierLabel.trackingNumber
                                } else {
                                    selectedMeetupSpot
                                }
                                onPlaceEscrowOrder(
                                    bundledItems,
                                    deliveryMethod,
                                    info,
                                    if (totalUsd > 0.0) cardHold else null,
                                    if (deliveryMethod == DeliveryMethod.COURIER_LABEL) courierLabel.shipFrom else "",
                                    if (deliveryMethod == DeliveryMethod.COURIER_LABEL) courierLabel.shipTo else ""
                                )
                            },
                            enabled = !isBusy && (totalUsd <= 0.0 || cardHold != null),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                                .testTag("escrow_checkout_button")
                        ) {
                            Icon(Icons.Filled.ShoppingBag, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pay via Escrow")
                        }
                        OutlinedButton(
                            onClick = { showSwapForm = !showSwapForm },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("propose_swap_toggle")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Swap")
                        }
                    }
                }

                if (showSwapForm && !isOwnListing) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Propose Cashless Swap",
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (myListings.isEmpty()) {
                                Text(
                                    text = "List one of your items before proposing a swap.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    myListings.take(8).forEach { offer ->
                                        FilterChip(
                                            selected = selectedOfferId == offer.id,
                                            onClick = { selectedOfferId = offer.id },
                                            label = { Text(offer.title) }
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    myListings.firstOrNull { it.id == selectedOfferId }?.let(onProposeSwap)
                                },
                                enabled = !isBusy && myListings.any { it.id == selectedOfferId },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Send Cashless Swap Offer")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FeeRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
