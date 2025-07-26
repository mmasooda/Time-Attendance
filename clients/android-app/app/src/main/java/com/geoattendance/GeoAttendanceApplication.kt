package com.geoattendance

import android.app.Application
import androidx.room.Room
import com.geoattendance.data.local.AppDatabase
import com.geoattendance.data.repository.AttendanceRepository
import com.geoattendance.data.repository.AuthRepository
import com.geoattendance.data.repository.FaceRepository
import com.geoattendance.network.ApiService
import com.geoattendance.network.RetrofitClient

class GeoAttendanceApplication : Application() {
    
    val database by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "geo_attendance_database"
        ).build()
    }
    
    private var _apiService: ApiService? = null
    val apiService: ApiService
        get() {
            if (_apiService == null) {
                _apiService = RetrofitClient.create()
            }
            return _apiService!!
        }
    
    private var _authRepository: AuthRepository? = null
    val authRepository: AuthRepository
        get() {
            if (_authRepository == null) {
                _authRepository = AuthRepository(apiService, applicationContext)
            }
            return _authRepository!!
        }
    
    private var _attendanceRepository: AttendanceRepository? = null
    val attendanceRepository: AttendanceRepository
        get() {
            if (_attendanceRepository == null) {
                _attendanceRepository = AttendanceRepository(apiService, database.attendanceDao(), applicationContext)
            }
            return _attendanceRepository!!
        }
    
    private var _faceRepository: FaceRepository? = null
    val faceRepository: FaceRepository
        get() {
            if (_faceRepository == null) {
                _faceRepository = FaceRepository(database.faceDataDao(), applicationContext)
            }
            return _faceRepository!!
        }
    
    fun recreateApiService() {
        _apiService = null
        _authRepository = null
        _attendanceRepository = null
        _faceRepository = null
    }
}