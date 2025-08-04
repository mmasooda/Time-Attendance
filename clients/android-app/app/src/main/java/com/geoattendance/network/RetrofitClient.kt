package com.geoattendance.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private const val DEFAULT_BASE_URL = "http://192.168.100.82:3001/" // Physical device localhost
    
    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }
    
    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val original = chain.request()
            val requestBuilder = original.newBuilder()
                .header("Content-Type", "application/json")
                .method(original.method, original.body)
            chain.proceed(requestBuilder.build())
        }
        .build()
    
    private var currentBaseUrl = DEFAULT_BASE_URL
    private var retrofit: Retrofit? = null
    
    fun updateBaseUrl(baseUrl: String) {
        currentBaseUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        retrofit = null // Force recreation with new URL
    }
    
    fun create(): ApiService {
        if (retrofit == null) {
            retrofit = Retrofit.Builder()
                .baseUrl(currentBaseUrl)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofit!!.create(ApiService::class.java)
    }
    
    fun getCurrentBaseUrl(): String = currentBaseUrl
    
    // For backward compatibility
    val apiService: ApiService = create()
} 