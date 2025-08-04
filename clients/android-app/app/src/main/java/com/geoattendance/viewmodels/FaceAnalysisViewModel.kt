package com.geoattendance.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geoattendance.data.model.FaceAnalysisResponse
import com.geoattendance.network.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

data class FaceAnalysisState(
    val isLoading: Boolean = false,
    val analysisResult: FaceAnalysisResponse? = null,
    val error: String? = null,
    val selectedImagePath: String? = null
)

class FaceAnalysisViewModel : ViewModel() {
    
    private val _state = MutableStateFlow(FaceAnalysisState())
    val state: StateFlow<FaceAnalysisState> = _state.asStateFlow()
    
    fun analyzeFace(imagePath: String, authToken: String) {
        viewModelScope.launch {
            try {
                _state.value = _state.value.copy(isLoading = true, error = null)
                
                val file = File(imagePath)
                val requestBody = file.asRequestBody("image/*".toMediaTypeOrNull())
                val multipartBody = MultipartBody.Part.createFormData("file", file.name, requestBody)
                
                val response = RetrofitClient.create().analyzeFace("Bearer $authToken", multipartBody)
                
                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.success == true) {
                        _state.value = _state.value.copy(
                            isLoading = false,
                            analysisResult = apiResponse.data,
                            selectedImagePath = imagePath
                        )
                    } else {
                        _state.value = _state.value.copy(
                            isLoading = false,
                            error = apiResponse?.message ?: "Analysis failed"
                        )
                    }
                } else {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = "Network error: ${response.code()}"
                    )
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = "Error: ${e.message}"
                )
            }
        }
    }
    
    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }
    
    fun resetState() {
        _state.value = FaceAnalysisState()
    }
} 