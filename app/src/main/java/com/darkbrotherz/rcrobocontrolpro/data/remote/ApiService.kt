package com.darkbrotherz.rcrobocontrolpro.data.remote

import com.darkbrotherz.rcrobocontrolpro.data.model.ApiResponse
import retrofit2.Call
import retrofit2.http.GET

interface ApiService {
    @GET("api_get_products.php")
    fun getProducts(): Call<ApiResponse>
}
