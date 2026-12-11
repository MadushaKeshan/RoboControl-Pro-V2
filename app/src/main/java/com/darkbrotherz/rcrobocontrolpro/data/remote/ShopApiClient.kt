package com.darkbrotherz.rcrobocontrolpro.data.remote

import com.darkbrotherz.rcrobocontrolpro.BuildConfig
import com.darkbrotherz.rcrobocontrolpro.data.model.Product
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Centralized Shop API & in-memory Cart holder.
 * Base URL is injected via BuildConfig.SHOP_BASE_URL (never hardcoded dev/ngrok tunnels).
 */
object ShopApiClient {

    val baseUrl: String
        get() = BuildConfig.SHOP_BASE_URL.trim()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://")

    val apiService: ApiService? by lazy {
        if (!isConfigured) {
            null
        } else {
            val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
            Retrofit.Builder()
                .baseUrl(normalized)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService::class.java)
        }
    }

    fun resolveImageUrl(imageUrl: String?): String? {
        if (imageUrl.isNullOrBlank()) return null
        if (imageUrl.startsWith("https://") || imageUrl.startsWith("http://")) return imageUrl
        if (!isConfigured) return null
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return normalized + imageUrl.trimStart('/')
    }

    fun adminPanelUrl(): String? {
        if (!isConfigured) return null
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return "${normalized}index.php"
    }

    // Shared in-memory cart so ProductDetailsActivity and ShopFragment stay in sync
    val cartItems = mutableListOf<Product>()
}
