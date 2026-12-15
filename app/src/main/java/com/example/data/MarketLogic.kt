package com.example.data

import com.example.data.model.DropAlert
import com.example.data.model.EscrowOrder
import com.example.data.model.Listing
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

const val SELLER_PRO_MONTHLY_USD = 9.99

data class CardHold(val brand: String, val last4: String)

data class CourierLabel(
    val trackingNumber: String,
    val shipFrom: String,
    val shipTo: String
)

fun listingMatchesAlert(
    listing: Listing,
    alert: DropAlert,
    viewerLat: Double? = null,
    viewerLng: Double? = null
): Boolean {
    if (!alert.active) return false
    if (alert.category != "ALL" && alert.category != listing.category) return false
    if (listing.priceUsd > alert.maxBudgetUsd) return false
    val km = liveDistanceKm(listing, viewerLat, viewerLng) ?: listing.distanceKm.toDouble()
    if (km > alert.radiusKm) return false
    val keyword = alert.keyword.trim()
    if (keyword.isEmpty()) return false
    return listing.title.contains(keyword, ignoreCase = true) ||
        listing.brand.contains(keyword, ignoreCase = true) ||
        listing.description.contains(keyword, ignoreCase = true)
}

fun liveDistanceKm(listing: Listing, viewerLat: Double?, viewerLng: Double?): Double? {
    val lat = listing.latitude ?: return null
    val lng = listing.longitude ?: return null
    if (viewerLat == null || viewerLng == null) return null
    return haversineKm(viewerLat, viewerLng, lat, lng)
}

fun formatDistanceLabel(listing: Listing, viewerLat: Double?, viewerLng: Double?): String {
    val live = liveDistanceKm(listing, viewerLat, viewerLng)
    if (live != null) {
        return "${listing.neighborhood} • ${String.format(Locale.US, "%.1f km", live)}"
    }
    if (listing.latitude != null && listing.longitude != null) return listing.neighborhood
    return "${listing.neighborhood} • ${listing.distanceKm} km"
}

fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val earthKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    return 2 * earthKm * asin(sqrt(a))
}

fun cardHoldFromInput(
    number: String,
    expiry: String,
    cvc: String,
    nowYear: Int,
    nowMonth: Int
): CardHold? {
    val digits = number.filter { it.isDigit() }
    if (digits.length !in 13..19 || !passesLuhn(digits)) return null
    val cvcDigits = cvc.filter { it.isDigit() }
    if (cvcDigits.length !in 3..4) return null
    val parts = expiry.trim().split("/")
    if (parts.size != 2) return null
    val month = parts[0].toIntOrNull() ?: return null
    val rawYear = parts[1].toIntOrNull() ?: return null
    val year = if (rawYear < 100) 2000 + rawYear else rawYear
    if (month !in 1..12) return null
    if (year < nowYear || (year == nowYear && month < nowMonth)) return null
    val brand = when {
        digits.startsWith("4") -> "Visa"
        digits.startsWith("5") -> "Mastercard"
        digits.startsWith("34") || digits.startsWith("37") -> "Amex"
        else -> "Card"
    }
    return CardHold(brand = brand, last4 = digits.takeLast(4))
}

fun buildCourierLabel(orderKey: String, shipFrom: String, shipTo: String): CourierLabel {
    val raw = orderKey.uppercase(Locale.US).filter { it.isLetterOrDigit() }.takeLast(8).padStart(8, '0')
    return CourierLabel(
        trackingNumber = "RL$raw".take(20),
        shipFrom = shipFrom.trim().ifBlank { "Seller neighborhood" }.take(80),
        shipTo = shipTo.trim().ifBlank { "Buyer neighborhood" }.take(80)
    )
}

private fun passesLuhn(digits: String): Boolean {
    var sum = 0
    var alternate = false
    for (index in digits.indices.reversed()) {
        var n = digits[index].digitToInt()
        if (alternate) {
            n *= 2
            if (n > 9) n -= 9
        }
        sum += n
        alternate = !alternate
    }
    return sum % 10 == 0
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
