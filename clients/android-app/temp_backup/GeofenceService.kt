package com.geoattendance.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.geoattendance.R
import com.geoattendance.ui.AttendanceActivity
import com.google.android.gms.location.*

class GeofenceService : Service() {
    
    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "geofence_service_channel"
        private const val GEOFENCE_REQUEST_ID = "work_location_geofence"
    }
    
    private lateinit var geofencingClient: GeofencingClient
    private lateinit var notificationManager: NotificationManager
    
    override fun onCreate() {
        super.onCreate()
        geofencingClient = LocationServices.getGeofencingClient(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        setupGeofences()
        return START_STICKY
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Geofence Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors work location for attendance tracking"
            }
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("Geo-Attendance Active")
        .setContentText("Monitoring work location for attendance")
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, AttendanceActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .setOngoing(true)
        .build()
    
    private fun setupGeofences() {
        // In a real implementation, this would:
        // 1. Fetch geofence definitions from the server
        // 2. Create Geofence objects for each work location
        // 3. Add them to the GeofencingClient
        
        val geofence = Geofence.Builder()
            .setRequestId(GEOFENCE_REQUEST_ID)
            .setCircularRegion(
                37.7749, // Latitude (example: San Francisco)
                -122.4194, // Longitude
                100f // Radius in meters
            )
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
            .build()
        
        val geofencingRequest = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(geofence)
            .build()
        
        val geofencePendingIntent = PendingIntent.getBroadcast(
            this,
            0,
            Intent(this, com.geoattendance.receiver.GeofenceBroadcastReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        
        try {
            geofencingClient.addGeofences(geofencingRequest, geofencePendingIntent)
        } catch (securityException: SecurityException) {
            // Handle permission not granted
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        geofencingClient.removeGeofences(listOf(GEOFENCE_REQUEST_ID))
    }
}