package com.geoattendance.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.geoattendance.data.local.AttendanceDao
import com.geoattendance.data.model.AttendanceRecord
import com.geoattendance.data.model.Location
import com.geoattendance.data.model.CheckInRequest
import com.geoattendance.data.model.CheckOutRequest
import com.geoattendance.data.model.GeofenceValidationRequest
import com.geoattendance.data.model.GeofenceValidationResponse
import com.geoattendance.network.ApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.*

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_prefs")

class AttendanceRepository(
    private val apiService: ApiService,
    private val attendanceDao: AttendanceDao,
    private val context: Context
) {
    private val dataStore = context.dataStore
    
    fun getAllAttendanceRecords(): Flow<List<AttendanceRecord>> {
        return attendanceDao.getAllAttendanceRecords()
    }
    
    fun getAttendanceByEmployee(employeeId: String): Flow<List<AttendanceRecord>> {
        return attendanceDao.getAttendanceByEmployee(employeeId)
    }
    
    suspend fun checkIn(
        employeeId: String,
        projectId: String?,
        officeId: String?,
        location: Location,
        faceEmbedding: FloatArray?,
        verificationMethod: String
    ): Result<AttendanceRecord> {
        return try {
            val token = getAuthToken()
            if (token == null) {
                return Result.failure(Exception("Not authenticated"))
            }
            
            val request = CheckInRequest(
                employeeId = employeeId,
                projectId = projectId,
                officeId = officeId,
                location = location,
                faceEmbedding = faceEmbedding,
                verificationMethod = verificationMethod
            )
            
            val response = apiService.checkIn("Bearer $token", request)
            if (response.isSuccessful && response.body()?.success == true) {
                val attendanceRecord = response.body()!!.data!!
                attendanceDao.insertAttendanceRecord(attendanceRecord.copy(synced = true))
                Result.success(attendanceRecord)
            } else {
                // Store offline for later sync
                val offlineRecord = createOfflineAttendanceRecord(
                    employeeId, projectId, officeId, location, verificationMethod
                )
                attendanceDao.insertAttendanceRecord(offlineRecord)
                Result.success(offlineRecord)
            }
        } catch (e: Exception) {
            // Store offline for later sync
            val offlineRecord = createOfflineAttendanceRecord(
                employeeId, projectId, officeId, location, verificationMethod
            )
            attendanceDao.insertAttendanceRecord(offlineRecord)
            Result.success(offlineRecord)
        }
    }
    
    suspend fun checkOut(attendanceId: String, location: Location): Result<AttendanceRecord> {
        return try {
            val token = getAuthToken()
            if (token == null) {
                return Result.failure(Exception("Not authenticated"))
            }
            
            val request = CheckOutRequest(attendanceId, location)
            val response = apiService.checkOut("Bearer $token", request)
            
            if (response.isSuccessful && response.body()?.success == true) {
                val attendanceRecord = response.body()!!.data!!
                attendanceDao.updateAttendanceRecord(attendanceRecord.copy(synced = true))
                Result.success(attendanceRecord)
            } else {
                // Update local record
                val localRecord = attendanceDao.getUnsyncedRecords().find { it.id == attendanceId }
                if (localRecord != null) {
                    val updatedRecord = localRecord.copy(
                        timestampOut = System.currentTimeMillis().toString(),
                        locationOut = "${location.latitude},${location.longitude},${location.accuracy}"
                    )
                    attendanceDao.updateAttendanceRecord(updatedRecord)
                    Result.success(updatedRecord)
                } else {
                    Result.failure(Exception("Attendance record not found"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun validateGeofence(
        latitude: Double,
        longitude: Double,
        projectId: String?,
        officeId: String?
    ): Result<GeofenceValidationResponse> {
        return try {
            val token = getAuthToken()
            if (token == null) {
                return Result.failure(Exception("Not authenticated"))
            }
            
            val request = GeofenceValidationRequest(latitude, longitude, projectId, officeId)
            val response = apiService.validateGeofence("Bearer $token", request)
            
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()!!.data!!)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Geofence validation failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun syncUnsyncedRecords(): Result<Int> {
        return try {
            val token = getAuthToken()
            if (token == null) {
                return Result.failure(Exception("Not authenticated"))
            }
            
            val unsyncedRecords = attendanceDao.getUnsyncedRecords()
            var syncedCount = 0
            
            for (record in unsyncedRecords) {
                try {
                    // Attempt to sync each record
                    // This would require additional API endpoints for bulk sync
                    attendanceDao.markAsSynced(record.id)
                    syncedCount++
                } catch (e: Exception) {
                    // Continue with next record
                }
            }
            
            Result.success(syncedCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getActiveAttendance(employeeId: String): AttendanceRecord? {
        return attendanceDao.getActiveAttendance(employeeId)
    }
    
    private fun createOfflineAttendanceRecord(
        employeeId: String,
        projectId: String?,
        officeId: String?,
        location: Location,
        verificationMethod: String
    ): AttendanceRecord {
        return AttendanceRecord(
            id = UUID.randomUUID().toString(),
            employeeId = employeeId,
            projectId = projectId,
            officeId = officeId,
            timestampIn = System.currentTimeMillis().toString(),
            timestampOut = null,
            locationIn = "${location.latitude},${location.longitude},${location.accuracy}",
            locationOut = null,
            verificationMethod = verificationMethod,
            verifiedBy = null,
            status = "pending",
            faceConfidence = null,
            notes = "Offline check-in",
            createdAt = System.currentTimeMillis().toString(),
            synced = false
        )
    }
    
    private suspend fun getAuthToken(): String? {
        return try {
            val preferences = dataStore.data.first()
            preferences[stringPreferencesKey("auth_token")]
        } catch (e: Exception) {
            null
        }
    }
}