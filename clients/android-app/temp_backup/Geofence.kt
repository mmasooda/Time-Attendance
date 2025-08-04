package com.geoattendance.data.model

data class Geofence(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radius: Double,
    val isActive: Boolean,
    val createdAt: String,
    val updatedAt: String
) 