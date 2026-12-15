package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await

data class ViewerLocation(val latitude: Double, val longitude: Double)

class DeviceLocation(context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)

    @SuppressLint("MissingPermission")
    suspend fun lastKnown(): ViewerLocation? = try {
        val fix = client.lastLocation.await()
        if (fix == null) null else ViewerLocation(fix.latitude, fix.longitude)
    } catch (_: SecurityException) {
        null
    } catch (_: Exception) {
        null
    }
}
