package com.geoattendance.data.local

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
import com.geoattendance.data.model.AttendanceRecord
import com.geoattendance.data.model.Employee
import com.geoattendance.data.model.FaceData

@Database(
    entities = [Employee::class, AttendanceRecord::class, FaceData::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun employeeDao(): EmployeeDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun faceDataDao(): FaceDataDao
    
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "geo_attendance_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}