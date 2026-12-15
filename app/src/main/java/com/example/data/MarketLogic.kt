package com.example.data

import com.example.data.model.DropAlert
import com.example.data.model.EscrowOrder
import com.example.data.model.Listing
import java.util.Locale

fun listingMatchesAlert(listing: Listing, alert: DropAlert): Boolean {
    if (!alert.active) return false
    if (alert.category != "ALL" && alert.category != listing.category) return false
    if (listing.priceUsd > alert.maxBudgetUsd) return false
    if (listing.distanceKm > alert.radiusKm) return false
    val keyword = alert.keyword.trim()
    if (keyword.isEmpty()) return false
    return listing.title.contains(keyword, ignoreCase = true) ||
        listing.brand.contains(keyword, ignoreCase = true) ||
        listing.description.contains(keyword, ignoreCase = true)
}

fun orderListingIds(order: EscrowOrder): List<String> {
    val stored = order.listingIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (stored.isNotEmpty()) return stored
    return listOf(order.listingId.trim()).filter { it.isNotEmpty() }
}

fun averageRating(stars: List<Int>): Double? {
    val valid = stars.filter { it in 1..5 }
    if (valid.isEmpty()) return null
    return valid.sum().toDouble() / valid.size
}

fun formatRatingLabel(stars: List<Int>): String {
    val average = averageRating(stars) ?: return "No ratings yet"
    val count = stars.count { it in 1..5 }
    return String.format(Locale.US, "%.1f Rating (%d)", average, count)
}

fun ratingDocumentId(orderId: String, buyerId: String): String = "${orderId}_${buyerId}"
