package com.geoattendance.network

import com.geoattendance.data.model.*
import retrofit2.Response
import retrofit2.http.*
import okhttp3.MultipartBody
import okhttp3.RequestBody

interface FaceApiService {
    
    @Multipart
    @POST("face/analyze")
    suspend fun analyzeFace(
        @Part file: MultipartBody.Part
    ): Response<ApiResponse<FaceAnalysisResponse>>
    
    @Multipart
    @POST("face/verify")
    suspend fun verifyFace(
        @Part file: MultipartBody.Part,
        @Part("known_embeddings") knownEmbeddings: RequestBody
    ): Response<ApiResponse<FaceVerificationResponse>>
    
    @Multipart
    @POST("face/detect")
    suspend fun detectFaces(
        @Part file: MultipartBody.Part
    ): Response<ApiResponse<Any>>
    
    @Multipart
    @POST("face/extract")
    suspend fun extractEmbeddings(
        @Part file: MultipartBody.Part
    ): Response<ApiResponse<Any>>
    
    @Multipart
    @POST("face/enroll")
    suspend fun enrollFace(
        @Part files: List<MultipartBody.Part>
    ): Response<ApiResponse<Any>>
    
    @Multipart
    @POST("verify-simple")
    suspend fun verifySimple(
        @Part file: MultipartBody.Part
    ): Response<ApiResponse<Any>>
    
    @GET("health")
    suspend fun healthCheck(): Response<Map<String, String>>
} 