package com.geoattendance.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofenceStatusCodes
import com.google.android.gms.location.GeofencingEvent

class GeofenceBroadcastReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "GeofenceBroadcastReceiver"
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent)
        
        if (geofencingEvent?.hasError() == true) {
            val errorMessage = GeofenceStatusCodes.getStatusCodeString(geofencingEvent.errorCode)
            Log.e(TAG, "Geofencing error: $errorMessage")
            return
        }
        
        val geofenceTransition = geofencingEvent?.geofenceTransition
        
        when (geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> {
                Log.d(TAG, "Entered work location geofence")
                handleGeofenceEnter(context, geofencingEvent.triggeringGeofences ?: emptyList())
            }
            Geofence.GEOFENCE_TRANSITION_EXIT -> {
                Log.d(TAG, "Exited work location geofence")
                handleGeofenceExit(context, geofencingEvent.triggeringGeofences ?: emptyList())
            }
            else -> {
                Log.w(TAG, "Unknown geofence transition: $geofenceTransition")
            }
        }
    }
    
    private fun handleGeofenceEnter(context: Context, triggeringGeofences: List<Geofence>) {
        // Send notification or trigger automatic check-in
        for (geofence in triggeringGeofences) {
            Log.d(TAG, "Entered geofence: ${geofence.requestId}")
            
            // In a real implementation, this could:
            // 1. Show a notification asking if user wants to check in
            // 2. Automatically trigger check-in if configured
            // 3. Update the app's UI if it's running
            
            sendGeofenceNotification(
                context,
                "Work Location Detected",
                "You've entered a work area. Tap to check in.",
                true
            )
        }
    }
    
    private fun handleGeofenceExit(context: Context, triggeringGeofences: List<Geofence>) {
        // Send notification or trigger automatic check-out
        for (geofence in triggeringGeofences) {
            Log.d(TAG, "Exited geofence: ${geofence.requestId}")
            
            sendGeofenceNotification(
                context,
                "Left Work Location",
                "You've left the work area. Don't forget to check out.",
                false
            )
        }
    }
    
    private fun sendGeofenceNotification(
        context: Context,
        title: String,
        message: String,
        isEntering: Boolean
    ) {
        // In a real implementation, this would create and show a notification
        // using NotificationManager and NotificationCompat.Builder
        
        Log.d(TAG, "Notification: $title - $message")
        
        // Example notification code:
        /*
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val intent = Intent(context, AttendanceActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val notification = NotificationCompat.Builder(context, "geofence_channel")
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
        */
    }
}