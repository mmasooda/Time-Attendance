package com.geoattendance.utils

import android.content.Context
import android.location.Location
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

class LocationHelper(private val context: Context) {
    
    companion object {
        private const val TAG = "LocationHelper"
        
        // Demo geofence coordinates (you can adjust these for testing)
        private val DEMO_GEOFENCES = listOf(
            GeofenceArea(
                name = "Main Office",
                latitude = 37.7749,
                longitude = -122.4194,
                radius = 200.0 // 200 meters
            ),
            GeofenceArea(
                name = "Construction Site A",
                latitude = 37.7849,
                longitude = -122.4094,
                radius = 300.0 // 300 meters
            ),
            GeofenceArea(
                name = "Construction Site B",
                latitude = 37.7649,
                longitude = -122.4294,
                radius = 250.0 // 250 meters
            )
        )
    }
    
    data class GeofenceArea(
        val name: String,
        val latitude: Double,
        val longitude: Double,
        val radius: Double
    )
    
    /**
     * Validates if the given coordinates are within any defined geofence
     * @param isAdministrator if true, bypasses geofence validation
     */
    suspend fun validateGeofence(latitude: Double, longitude: Double, isAdministrator: Boolean = false): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "Validating location: $latitude, $longitude (Administrator: $isAdministrator)")
                
                // Administrator bypass - always return true for administrators
                if (isAdministrator) {
                    Log.d(TAG, "Administrator access - bypassing geofence validation")
                    return@withContext true
                }
                
                // Check against all demo geofences
                for (geofence in DEMO_GEOFENCES) {
                    val distance = calculateDistance(
                        latitude, longitude,
                        geofence.latitude, geofence.longitude
                    )
                    
                    Log.d(TAG, "Distance to ${geofence.name}: ${distance}m (radius: ${geofence.radius}m)")
                    
                    if (distance <= geofence.radius) {
                        Log.d(TAG, "Location is within ${geofence.name} geofence")
                        return@withContext true
                    }
                }
                
                // For demo purposes, also allow locations within a reasonable range
                // This makes testing easier - you can adjust or remove this
                val demoLocation = Location("demo").apply {
                    this.latitude = 37.7749
                    this.longitude = -122.4194
                }
                
                val userLocation = Location("user").apply {
                    this.latitude = latitude
                    this.longitude = longitude
                }
                
                val distanceToDemo = demoLocation.distanceTo(userLocation)
                Log.d(TAG, "Distance to demo location: ${distanceToDemo}m")
                
                // Allow locations within 1km of demo location for testing
                if (distanceToDemo <= 1000) {
                    Log.d(TAG, "Location is within demo range")
                    return@withContext true
                }
                
                Log.d(TAG, "Location is not within any valid geofence")
                false
                
            } catch (e: Exception) {
                Log.e(TAG, "Error validating geofence", e)
                false
            }
        }
    }
    
    /**
     * Calculate distance between two points using Haversine formula
     */
    private fun calculateDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val earthRadius = 6371000.0 // Earth radius in meters
        
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        
        return earthRadius * c
    }
    
    /**
     * Get the nearest geofence area for the given coordinates
     */
    suspend fun getNearestGeofence(latitude: Double, longitude: Double): GeofenceArea? {
        return withContext(Dispatchers.IO) {
            try {
                var nearestGeofence: GeofenceArea? = null
                var minDistance = Double.MAX_VALUE
                
                for (geofence in DEMO_GEOFENCES) {
                    val distance = calculateDistance(
                        latitude, longitude,
                        geofence.latitude, geofence.longitude
                    )
                    
                    if (distance < minDistance) {
                        minDistance = distance
                        nearestGeofence = geofence
                    }
                }
                
                nearestGeofence
            } catch (e: Exception) {
                Log.e(TAG, "Error finding nearest geofence", e)
                null
            }
        }
    }
    
    /**
     * Get all available geofence areas
     */
    fun getAllGeofences(): List<GeofenceArea> {
        return DEMO_GEOFENCES
    }
    
    /**
     * Check if location services are enabled
     */
    fun isLocationEnabled(): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        return locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
    }
}