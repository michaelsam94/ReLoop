package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.listingMatchesAlert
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
import com.example.ui.components.formatUsd
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImpactOrdersScreen(
    initialSection: Int = 0,
    currentUserId: String,
    profileState: UiState<UserProfile?>,
    listingsState: UiState<List<Listing>>,
    marketListingsState: UiState<List<Listing>>,
    ordersState: UiState<List<EscrowOrder>>,
    swapsState: UiState<List<SwapProposal>>,
    alertsState: UiState<List<DropAlert>>,
    ratingsState: UiState<List<DealRating>>,
    viewerLat: Double?,
    viewerLng: Double?,
    isBusy: Boolean,
    onMarkShipped: (String, String) -> Unit,
    onConfirmEscrow: (EscrowOrder, EscrowStatus) -> Unit,
    onRateSeller: (EscrowOrder, Int) -> Unit,
    onUpdateSwap: (String, SwapStatus) -> Unit,
    onCreateAlert: (String, String, Double, Long, () -> Unit) -> Unit,
    onToggleAlert: (DropAlert) -> Unit,
    onDeleteAlert: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(initialSection.coerceIn(0, 2)) }
    LaunchedEffect(initialSection) {
        selectedTab = initialSection.coerceIn(0, 2)
    }

    var showAlertSheet by remember { mutableStateOf(false) }

    val tabs = listOf("Eco Impact", "Escrow", "Swaps & Alerts")

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Impact & Escrow Hub",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        tabs.forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                                modifier = Modifier.testTag("impact_tab_$idx")
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    val profile = (profileState as? UiState.Success)?.data
                    val myListings = (listingsState as? UiState.Success)?.data
                        .orEmpty()
                        .filter { it.sellerId == currentUserId }
                    val orders = (ordersState as? UiState.Success)?.data.orEmpty()

                    val activeEcoPotential = myListings.sumOf { it.co2SavedKg }
                    val totalCo2 = (profile?.co2SavedKg ?: 0.0) + orders.filter {
                        it.escrowStatus == EscrowStatus.HELD.name || it.escrowStatus == EscrowStatus.SHIPPED.name
                    }.sumOf { it.co2SavedKg }
                    val totalWater = profile?.waterSavedLiters ?: 0.0
                    val totalMoneySaved = profile?.moneySavedUsd ?: 0.0
                    val dealsCompleted = profile?.dealsCompleted ?: 0L

                    val nextMilestoneKg = when {
                        totalCo2 < 25.0 -> 25.0
                        totalCo2 < 100.0 -> 100.0
                        else -> 250.0
                    }
                    val tierName = when {
                        totalCo2 >= 100.0 -> "Zero-Waste Champion"
                        totalCo2 >= 25.0 -> "Circular Guardian"
                        else -> "Eco Seedling"
                    }

                    item {
                        EcoHeroCard(
                            tierName = tierName,
                            co2SavedKg = totalCo2,
                            nextMilestoneKg = nextMilestoneKg,
                            dealsCompleted = dealsCompleted,
                            activeListingPotentialKg = activeEcoPotential
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EcoMetricCard(
                                icon = Icons.Filled.WaterDrop,
                                label = "Water Conserved",
                                value = "${totalWater.roundToInt()} L",
                                modifier = Modifier.weight(1f)
                            )
                            EcoMetricCard(
                                icon = Icons.Filled.Savings,
                                label = "Saved vs. New",
                                value = formatUsd(totalMoneySaved),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                1 -> {
                    when (ordersState) {
                        is UiState.Loading -> {
                            item {
                                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item {
                                Text(ordersState.message, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        is UiState.Success -> {
                            val orders = ordersState.data
                            if (orders.isEmpty()) {
                                item {
                                    EmptySectionCard(
                                        icon = Icons.Filled.Security,
                                        title = "No escrow orders yet",
                                        subtitle = "When you buy or sell via ReLoop Escrow, funds stay safely protected until delivery is confirmed."
                                    )
                                }
                            } else {
                                val ratedOrderIds = (ratingsState as? UiState.Success)?.data
                                    .orEmpty()
                                    .filter { it.raterId == currentUserId }
                                    .map { it.orderId }
                                    .toSet()
                                items(orders, key = { it.id }) { order ->
                                    EscrowOrderCard(
                                        order = order,
                                        isBuyer = order.buyerId == currentUserId,
                                        showRating = order.buyerId == currentUserId &&
                                            order.escrowStatus == EscrowStatus.RELEASED.name &&
                                            order.id !in ratedOrderIds,
                                        onMarkShipped = {
                                            onMarkShipped(order.id, order.fulfillmentInfo)
                                        },
                                        onRelease = {
                                            onConfirmEscrow(order, EscrowStatus.RELEASED)
                                        },
                                        onDispute = {
                                            onConfirmEscrow(order, EscrowStatus.DISPUTED)
                                        },
                                        onRefund = {
                                            onConfirmEscrow(order, EscrowStatus.REFUNDED)
                                        },
                                        onRate = { stars -> onRateSeller(order, stars) }
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Drop Alerts & Saved Searches", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(
                                onClick = { showAlertSheet = true },
                                modifier = Modifier.testTag("create_drop_alert_button")
                            ) {
                                Icon(Icons.Filled.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Alert")
                            }
                        }
                    }

                    val activeListings = (marketListingsState as? UiState.Success)?.data.orEmpty()
                    val alerts = (alertsState as? UiState.Success)?.data.orEmpty()
                    if (alerts.isEmpty()) {
                        item {
                            EmptySectionCard(
                                icon = Icons.Filled.NotificationsActive,
                                title = "No Drop Alerts configured",
                                subtitle = "Save a keyword, max budget, and radius to get alerted whenever matching items drop."
                            )
                        }
                    } else {
                        items(alerts, key = { it.id }) { alert ->
                            val matchCount = activeListings.count { listing ->
                                listingMatchesAlert(listing, alert, viewerLat, viewerLng)
                            }
                            DropAlertCard(
                                alert = alert,
                                matchCount = matchCount,
                                onToggle = { onToggleAlert(alert) },
                                onDelete = { onDeleteAlert(alert.id) }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Cashless Swap Proposals", style = MaterialTheme.typography.titleMedium)
                    }

                    val swaps = (swapsState as? UiState.Success)?.data.orEmpty()
                    if (swaps.isEmpty()) {
                        item {
                            EmptySectionCard(
                                icon = Icons.Filled.SwapHoriz,
                                title = "No swap proposals yet",
                                subtitle = "Propose a direct cashless trade from any listing detail sheet."
                            )
                        }
                    } else {
                        items(swaps, key = { it.id }) { swap ->
                            SwapCard(
                                swap = swap,
                                isRecipient = swap.recipientId == currentUserId,
                                onAccept = { onUpdateSwap(swap.id, SwapStatus.ACCEPTED) },
                                onDecline = { onUpdateSwap(swap.id, SwapStatus.DECLINED) },
                                onCancel = { onUpdateSwap(swap.id, SwapStatus.CANCELLED) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAlertSheet) {
        var keyword by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("ALL") }
        var maxBudgetText by remember { mutableStateOf("75") }
        var radiusText by remember { mutableStateOf("10") }

        ModalBottomSheet(
            onDismissRequest = { showAlertSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Create Drop Alert", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("Keyword (e.g., jacket, headphones, sourdough)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = category == "ALL", onClick = { category = "ALL" }, label = { Text("All") })
                    MarketplaceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.name,
                            onClick = { category = cat.name },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxBudgetText,
                        onValueChange = { maxBudgetText = it },
                        label = { Text("Max Budget ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = radiusText,
                        onValueChange = { radiusText = it },
                        label = { Text("Radius (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        onCreateAlert(
                            keyword,
                            category,
                            maxBudgetText.toDoubleOrNull() ?: 100.0,
                            radiusText.toLongOrNull() ?: 10L
                        ) {
                            showAlertSheet = false
                        }
                    },
                    enabled = !isBusy && keyword.trim().isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Save Drop Alert")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun EcoHeroCard(
    tierName: String,
    co2SavedKg: Double,
    nextMilestoneKg: Double,
    dealsCompleted: Long,
    activeListingPotentialKg: Double
) {
    val progress = (co2SavedKg / nextMilestoneKg).toFloat().coerceIn(0.05f, 1f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainer
    val activeColor = MaterialTheme.colorScheme.primary

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier.size(110.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = activeColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = stroke
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.Eco,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f kg", co2SavedKg),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "CO₂ saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = tierName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "$dealsCompleted circular deals closed",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Next milestone: ${nextMilestoneKg.roundToInt()} kg CO₂",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeListingPotentialKg > 0) {
                    Text(
                        text = "+${String.format(Locale.US, "%.1f", activeListingPotentialKg)} kg CO₂ pending on your active listings",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun EcoMetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EscrowOrderCard(
    order: EscrowOrder,
    isBuyer: Boolean,
    showRating: Boolean,
    onMarkShipped: () -> Unit,
    onRelease: () -> Unit,
    onDispute: () -> Unit,
    onRefund: () -> Unit,
    onRate: (Int) -> Unit
) {
    val status = EscrowStatus.fromRaw(order.escrowStatus)
    val delivery = DeliveryMethod.fromRaw(order.deliveryMethod)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = when (status) {
                        EscrowStatus.RELEASED -> MaterialTheme.colorScheme.primaryContainer
                        EscrowStatus.DISPUTED -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = formatUsd(order.totalPaidUsd),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(order.listingTitle, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${delivery.label}: ${order.trackingNumber.ifBlank { order.fulfillmentInfo }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (order.shipFrom.isNotBlank() || order.shipTo.isNotBlank()) {
                Text(
                    text = "Label from ${order.shipFrom.ifBlank { "seller" }} to ${order.shipTo.ifBlank { "buyer" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (order.paymentStatus.isNotBlank()) {
                Text(
                    text = "${order.paymentBrand} •••• ${order.paymentLast4} · ${order.paymentStatus}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!isBuyer && status == EscrowStatus.HELD) {
                Button(onClick = onMarkShipped, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mark Shipped / Ready for Pickup")
                }
            }

            if (isBuyer && (status == EscrowStatus.HELD || status == EscrowStatus.SHIPPED)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRelease,
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text("Confirm & Release Escrow")
                    }
                    OutlinedButton(
                        onClick = onDispute,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(0.7f)
                    ) {
                        Text("Dispute")
                    }
                }
            }

            if (status == EscrowStatus.DISPUTED) {
                if (isBuyer) {
                    Button(onClick = onRelease, modifier = Modifier.fillMaxWidth()) {
                        Text("Withdraw dispute and release")
                    }
                } else {
                    Button(onClick = onRefund, modifier = Modifier.fillMaxWidth()) {
                        Text("Refund buyer and return items")
                    }
                }
            }

            if (showRating) {
                Text("Rate this seller", style = MaterialTheme.typography.labelMedium)
                Row {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = { onRate(star) },
                            modifier = Modifier.testTag("rate_star_$star")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Rate $star stars",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DropAlertCard(
    alert: DropAlert,
    matchCount: Int,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("\"${alert.keyword}\" • ${alert.category}", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Max ${formatUsd(alert.maxBudgetUsd)} • Within ${alert.radiusKm} km • $matchCount live matches",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (matchCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = alert.active, onCheckedChange = { onToggle() })
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete alert")
            }
        }
    }
}

@Composable
private fun SwapCard(
    swap: SwapProposal,
    isRecipient: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onCancel: () -> Unit
) {
    val status = SwapStatus.fromRaw(swap.status)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isRecipient) "Incoming from ${swap.proposerName}" else "Your Offer",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(status.label, style = MaterialTheme.typography.labelSmall)
            }
            Text(
                text = if (swap.offeredListingId.isBlank()) {
                    "Trade \"${swap.offeredTitle}\" for \"${swap.targetTitle}\""
                } else {
                    "Trade listing \"${swap.offeredTitle}\" for \"${swap.targetTitle}\""
                },
                style = MaterialTheme.typography.titleSmall
            )
            if (status == SwapStatus.PENDING) {
                if (isRecipient) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onAccept, modifier = Modifier.weight(1f)) {
                            Text("Accept Swap")
                        }
                        OutlinedButton(onClick = onDecline, modifier = Modifier.weight(1f)) {
                            Text("Decline")
                        }
                    }
                } else {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel Proposal")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
