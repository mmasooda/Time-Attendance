package com.geoattendance.data.local

import androidx.room.*
import com.geoattendance.data.model.AttendanceRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance_records ORDER BY timestamp_in DESC")
    fun getAllAttendanceRecords(): Flow<List<AttendanceRecord>>
    
    @Query("SELECT * FROM attendance_records WHERE employee_id = :employeeId ORDER BY timestamp_in DESC")
    fun getAttendanceByEmployee(employeeId: String): Flow<List<AttendanceRecord>>
    
    @Query("SELECT * FROM attendance_records WHERE synced = 0")
    suspend fun getUnsyncedRecords(): List<AttendanceRecord>
    
    @Query("SELECT * FROM attendance_records WHERE employee_id = :employeeId AND timestamp_out IS NULL ORDER BY timestamp_in DESC LIMIT 1")
    suspend fun getActiveAttendance(employeeId: String): AttendanceRecord?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendanceRecord(record: AttendanceRecord)
    
    @Update
    suspend fun updateAttendanceRecord(record: AttendanceRecord)
    
    @Query("UPDATE attendance_records SET synced = 1 WHERE id = :id")
    suspend fun markAsSynced(id: String)
    
    @Delete
    suspend fun deleteAttendanceRecord(record: AttendanceRecord)
    
    @Query("DELETE FROM attendance_records")
    suspend fun deleteAllAttendanceRecords()
}