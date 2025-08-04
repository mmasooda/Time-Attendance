package com.geoattendance.repository

import android.content.Context
import com.geoattendance.data.model.ApiEmployee
import com.geoattendance.data.model.EmployeesResponse
import com.geoattendance.data.model.ApiResponse
import com.geoattendance.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EmployeeRepository(private val context: Context) {
    
    private val authRepository = AuthRepository(context)
    private val apiService = RetrofitClient.create()
    
    suspend fun getEmployees(): Result<List<ApiEmployee>> {
        return withContext(Dispatchers.IO) {
            try {
                val token = authRepository.getAccessToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("Not authenticated"))
                }
                
                val response = apiService.getEmployees("Bearer $token")
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            Result.success(apiResponse.data.employees)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Failed to fetch employees"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Failed to fetch employees: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    
    suspend fun getEnrolledEmployees(): Result<List<ApiEmployee>> {
        return withContext(Dispatchers.IO) {
            try {
                val token = authRepository.getAccessToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("Not authenticated"))
                }
                
                val response = apiService.getEnrolledEmployees("Bearer $token")
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            Result.success(apiResponse.data.employees)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Failed to fetch enrolled employees"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Failed to fetch enrolled employees: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    
    suspend fun createEmployee(employee: ApiEmployee): Result<List<ApiEmployee>> {
        return withContext(Dispatchers.IO) {
            try {
                val token = authRepository.getAccessToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("Not authenticated"))
                }
                
                val response = apiService.createEmployee("Bearer $token", employee)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            Result.success(apiResponse.data.employees)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Failed to create employee"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Failed to create employee: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    
    suspend fun updateEmployee(id: String, employee: ApiEmployee): Result<List<ApiEmployee>> {
        return withContext(Dispatchers.IO) {
            try {
                val token = authRepository.getAccessToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("Not authenticated"))
                }
                
                val response = apiService.updateEmployee("Bearer $token", id, employee)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            Result.success(apiResponse.data.employees)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Failed to update employee"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Failed to update employee: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    
    suspend fun deleteEmployee(id: String): Result<List<ApiEmployee>> {
        return withContext(Dispatchers.IO) {
            try {
                val token = authRepository.getAccessToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("Not authenticated"))
                }
                
                val response = apiService.deleteEmployee("Bearer $token", id)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            Result.success(apiResponse.data.employees)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Failed to delete employee"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Failed to delete employee: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
} 