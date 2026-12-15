package com.example.data

import com.example.data.model.DropAlert
import com.example.data.model.EscrowOrder
import com.example.data.model.Listing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketLogicTest {

    @Test
    fun listingMatchesAlert_matchesDescriptionOnlyKeyword() {
        val listing = listing(title = "Canvas coat", description = "Olive chore jacket", brand = "Everlane")
        val alert = alert(keyword = "jacket", category = "ALL")
        assertTrue(listingMatchesAlert(listing, alert))
    }

    @Test
    fun listingMatchesAlert_rejectsInactiveWrongCategoryOverBudgetAndOutsideRadius() {
        val listing = listing(category = "TECH", price = 80.0, distance = 12, title = "Headphones")
        assertFalse(listingMatchesAlert(listing, alert(keyword = "headphones", active = false)))
        assertFalse(listingMatchesAlert(listing, alert(keyword = "headphones", category = "FASHION")))
        assertFalse(listingMatchesAlert(listing, alert(keyword = "headphones", maxBudget = 40.0)))
        assertFalse(listingMatchesAlert(listing, alert(keyword = "headphones", radius = 5)))
        assertFalse(listingMatchesAlert(listing, alert(keyword = "   ")))
    }

    @Test
    fun listingMatchesAlert_matchesBrandWithinBudgetAndRadius() {
        val listing = listing(title = "Studio cans", brand = "Sony", category = "TECH", price = 60.0, distance = 4)
        assertTrue(
            listingMatchesAlert(
                listing,
                alert(keyword = "sony", category = "TECH", maxBudget = 75.0, radius = 10)
            )
        )
    }

    @Test
    fun orderListingIds_fallsBackToPrimaryWhenListMissing() {
        val order = EscrowOrder(listingId = "list_1", listingIds = emptyList())
        assertEquals(listOf("list_1"), orderListingIds(order))
    }

    @Test
    fun orderListingIds_keepsEveryStoredId() {
        val order = EscrowOrder(listingId = "list_1", listingIds = listOf("list_1", "list_2", " "))
        assertEquals(listOf("list_1", "list_2"), orderListingIds(order))
    }

    @Test
    fun averageRating_ignoresOutOfRangeAndReportsEmptyAsNone() {
        assertNull(averageRating(emptyList()))
        assertNull(averageRating(listOf(0, 6)))
        assertEquals(4.0, averageRating(listOf(5, 3, 4))!!, 0.001)
        assertEquals("No ratings yet", formatRatingLabel(emptyList()))
        assertEquals("4.0 Rating (2)", formatRatingLabel(listOf(5, 3, 9)))
    }

    @Test
    fun ratingDocumentId_bindsOrderAndBuyer() {
        assertEquals("order_1_bob_456", ratingDocumentId("order_1", "bob_456"))
    }

    @Test
    fun liveDistance_overridesStoredSentinelWhenBothSidesHaveCoordinates() {
        val listing = listing(distance = 200).copy(latitude = 30.05, longitude = 31.25)
        val alert = alert(keyword = "jacket", radius = 10)
        assertFalse(listingMatchesAlert(listing, alert))
        assertTrue(listingMatchesAlert(listing, alert, viewerLat = 30.0444, viewerLng = 31.2357))
        assertTrue(haversineKm(30.0444, 31.2357, 30.0444, 31.2357) < 0.001)
        assertEquals("Mission District", formatDistanceLabel(listing, null, null).substringBefore(" •").ifEmpty { formatDistanceLabel(listing, null, null) })
        assertTrue(formatDistanceLabel(listing, 30.0444, 31.2357).contains("km"))
    }

    @Test
    fun cardHold_keepsBrandAndLast4ForAValidCard() {
        val hold = cardHoldFromInput("4242424242424242", "12/30", "123", 2026, 12)
        assertEquals("Visa", hold?.brand)
        assertEquals("4242", hold?.last4)
        assertNull(cardHoldFromInput("4242424242424242", "01/20", "123", 2026, 12))
        assertNull(cardHoldFromInput("4242424242424241", "12/30", "123", 2026, 12))
    }

    @Test
    fun courierLabel_usesNeighborhoodsAndAShortTrackingCode() {
        val label = buildCourierLabel("list_abc12345", "Mission District", "")
        assertEquals("RLABC12345", label.trackingNumber)
        assertEquals("Mission District", label.shipFrom)
        assertEquals("Buyer neighborhood", label.shipTo)
    }

    private fun listing(
        title: String = "Olive chore jacket",
        description: String = "Canvas coat",
        brand: String = "Everlane",
        category: String = "FASHION",
        price: Double = 40.0,
        distance: Long = 2
    ) = Listing(
        title = title,
        description = description,
        brand = brand,
        category = category,
        priceUsd = price,
        distanceKm = distance
    )

    private fun alert(
        keyword: String,
        category: String = "ALL",
        maxBudget: Double = 100.0,
        radius: Long = 10,
        active: Boolean = true
    ) = DropAlert(
        keyword = keyword,
        category = category,
        maxBudgetUsd = maxBudget,
        radiusKm = radius,
        active = active
    )
}
