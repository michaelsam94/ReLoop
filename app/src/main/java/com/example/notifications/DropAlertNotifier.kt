package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.data.model.DropAlert
import com.example.data.model.Listing
import com.example.data.listingMatchesAlert

class DropAlertNotifier(private val context: Context) {
    private val notifiedIds = mutableSetOf<String>()
    private var primed = false

    fun onMarketChanged(
        listings: List<Listing>,
        alerts: List<DropAlert>,
        viewerLat: Double?,
        viewerLng: Double?,
        currentUserId: String
    ) {
        val matches = listings.filter { listing ->
            listing.sellerId != currentUserId &&
                alerts.any { alert -> listingMatchesAlert(listing, alert, viewerLat, viewerLng) }
        }
        if (!primed) {
            notifiedIds += matches.map { it.id }
            primed = true
            return
        }
        ensureChannel()
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        matches.filter { notifiedIds.add(it.id) }.forEach { listing ->
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Drop alert: ${listing.title}")
                .setContentText("${listing.neighborhood} • ${listing.brand}".trim())
                .setAutoCancel(true)
                .build()
            manager.notify(listing.id.hashCode(), notification)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Drop alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL_ID = "reloop_drop_alerts"
    }
}
