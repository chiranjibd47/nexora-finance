package com.nexora.finance.data.remote.supabase

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class SupabaseRestClient(private val authService: SupabaseAuthService) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun upsert(table: String, jsonPayload: String): Result<Unit> = withContext(Dispatchers.IO) {
        val token = authService.getBearerToken()
            ?: return@withContext Result.failure(IllegalStateException("User not authenticated"))

        val supabaseUrl = authService.getSupabaseUrl()
        val anonKey = authService.getAnonKey()

        try {
            val endpoint = "$supabaseUrl/rest/v1/$table"
            val request = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(jsonPayload.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful || response.code in 200..204) {
                Result.success(Unit)
            } else {
                val errorMsg = response.body?.string() ?: "Upsert failed with code ${response.code}"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchUpdatedSince(table: String, timestampIso: String): Result<String> = withContext(Dispatchers.IO) {
        val token = authService.getBearerToken()
            ?: return@withContext Result.failure(IllegalStateException("User not authenticated"))

        val supabaseUrl = authService.getSupabaseUrl()
        val anonKey = authService.getAnonKey()

        try {
            val endpoint = "$supabaseUrl/rest/v1/$table?updated_at=gt.$timestampIso&select=*"
            val request = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: ""
            if (response.isSuccessful) {
                Result.success(body)
            } else {
                Result.failure(Exception("Fetch failed: ${response.code} $body"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAll(table: String, queryParams: String = "select=*"): Result<String> = withContext(Dispatchers.IO) {
        val token = authService.getBearerToken()
            ?: return@withContext Result.failure(IllegalStateException("User not authenticated"))

        val supabaseUrl = authService.getSupabaseUrl()
        val anonKey = authService.getAnonKey()

        try {
            val endpoint = "$supabaseUrl/rest/v1/$table?$queryParams"
            val request = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: ""
            if (response.isSuccessful) {
                Result.success(body)
            } else {
                Result.failure(Exception("Fetch failed: ${response.code} $body"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
