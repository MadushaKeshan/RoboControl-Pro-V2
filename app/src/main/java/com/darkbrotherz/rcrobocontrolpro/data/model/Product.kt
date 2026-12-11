package com.darkbrotherz.rcrobocontrolpro.data.model

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

@Keep
data class Product(
    @SerializedName("id")
    val id: Int,
    @SerializedName("title")
    val title: String,
    @SerializedName("description")
    val description: String,
    @SerializedName("price")
    val price: String,
    @SerializedName("image_url")
    val image_url: String,
    @SerializedName("category")
    val category: String? = null
)

@Keep
data class ApiResponse(
    @SerializedName("status")
    val status: String,
    @SerializedName("data")
    val data: List<Product>
)
