package com.geoattendance.data.local

import androidx.room.*
import com.geoattendance.data.model.FaceData
import kotlinx.coroutines.flow.Flow

@Dao
interface FaceDataDao {
    @Query("SELECT * FROM face_data WHERE user_id = :userId")
    suspend fun getFaceDataByUserId(userId: String): List<FaceData>
    
    @Query("SELECT * FROM face_data WHERE user_id = :userId")
    fun getFaceDataByUserIdFlow(userId: String): Flow<List<FaceData>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFaceData(faceData: FaceData)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMultipleFaceData(faceDataList: List<FaceData>)
    
    @Update
    suspend fun updateFaceData(faceData: FaceData)
    
    @Delete
    suspend fun deleteFaceData(faceData: FaceData)
    
    @Query("DELETE FROM face_data WHERE user_id = :userId")
    suspend fun deleteAllFaceDataForUser(userId: String)
    
    @Query("SELECT COUNT(*) FROM face_data WHERE user_id = :userId")
    suspend fun getFaceDataCountForUser(userId: String): Int
    
    @Query("SELECT * FROM face_data")
    suspend fun getAllFaceData(): List<FaceData>
}