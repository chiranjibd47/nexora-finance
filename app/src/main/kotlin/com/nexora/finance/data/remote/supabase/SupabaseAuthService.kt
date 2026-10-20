package com.nexora.finance.data.remote.supabase

import android.content.Context
import com.nexora.finance.BuildConfig
import com.nexora.finance.data.local.dao.AppSettingsDao
import com.nexora.finance.data.local.entity.AppSettingsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UserSession(
    val userId: String,
    val email: String,
    val accessToken: String
)

class SupabaseAuthService(
    private val context: Context,
    private val appSettingsDao: AppSettingsDao
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val _currentSession = MutableStateFlow<UserSession?>(null)
    val currentSession: StateFlow<UserSession?> = _currentSession.asStateFlow()

    private var cachedSupabaseUrl: String = ""
    private var cachedAnonKey: String = ""

    suspend fun initialize() {
        withContext(Dispatchers.IO) {
            val storedUrl = appSettingsDao.getSetting("supabase_url")
            val storedKey = appSettingsDao.getSetting("supabase_anon_key")

            cachedSupabaseUrl = if (!storedUrl.isNullOrBlank() && !storedUrl.contains("placeholder")) storedUrl else BuildConfig.SUPABASE_URL
            cachedAnonKey = if (!storedKey.isNullOrBlank() && !storedKey.contains("placeholder")) storedKey else BuildConfig.SUPABASE_ANON_KEY

            val token = appSettingsDao.getSetting("auth_access_token")
            val userId = appSettingsDao.getSetting("auth_user_id")
            val email = appSettingsDao.getSetting("auth_user_email")

            if (!token.isNullOrBlank() && !userId.isNullOrBlank()) {
                _currentSession.value = UserSession(userId, email ?: "", token)
            }
        }
    }

    fun getSupabaseUrl(): String = cachedSupabaseUrl.ifBlank { BuildConfig.SUPABASE_URL }

    fun getAnonKey(): String = cachedAnonKey.ifBlank { BuildConfig.SUPABASE_ANON_KEY }

    suspend fun saveCloudConfig(url: String, key: String) = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim().removeSuffix("/")
        val cleanKey = key.trim()
        appSettingsDao.setSetting(AppSettingsEntity("supabase_url", cleanUrl))
        appSettingsDao.setSetting(AppSettingsEntity("supabase_anon_key", cleanKey))
        cachedSupabaseUrl = cleanUrl
        cachedAnonKey = cleanKey
    }

    fun isLoggedIn(): Boolean = _currentSession.value != null

    fun getBearerToken(): String? = _currentSession.value?.accessToken

    fun getUserId(): String? = _currentSession.value?.userId

    fun getUserEmail(): String? = _currentSession.value?.email

    fun isConfigured(): Boolean {
        val url = getSupabaseUrl()
        val key = getAnonKey()
        return url.isNotBlank() && !url.contains("placeholder") &&
                key.isNotBlank() && !key.contains("placeholder")
    }

    suspend fun signIn(email: String, password: String): Result<UserSession> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase Project URL and Anon Key are not configured."))
        }

        try {
            val url = getSupabaseUrl()
            val key = getAnonKey()
            val endpoint = "$url/auth/v1/token?grant_type=password"
            val payload = JSONObject().apply {
                put("email", email)
                put("password", password)
            }.toString()

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", key)
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                val rawMsg = extractErrorMessage(body, "Sign-in failed (${response.code})")
                val userFriendlyMsg = when {
                    rawMsg.contains("invalid", ignoreCase = true) || rawMsg.contains("credentials", ignoreCase = true) ->
                        "Invalid email or password. If you haven't created this account yet, please select 'Register' to create it first."
                    rawMsg.contains("confirm", ignoreCase = true) ->
                        "Email not confirmed yet. Please check your email inbox to confirm your account before logging in."
                    else -> rawMsg
                }
                return@withContext Result.failure(Exception(userFriendlyMsg))
            }

            val json = JSONObject(body)
            val accessToken = json.getString("access_token")
            val userObj = json.getJSONObject("user")
            val userId = userObj.getString("id")

            val session = UserSession(userId, email, accessToken)
            persistSession(session)
            _currentSession.value = session

            Result.success(session)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUp(email: String, password: String): Result<UserSession> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase Project URL and Anon Key are not configured."))
        }

        try {
            val url = getSupabaseUrl()
            val key = getAnonKey()
            val endpoint = "$url/auth/v1/signup"
            val payload = JSONObject().apply {
                put("email", email)
                put("password", password)
            }.toString()

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", key)
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                val errorMsg = extractErrorMessage(body, "Sign-up failed (${response.code}).")
                return@withContext Result.failure(Exception(errorMsg))
            }

            val json = JSONObject(body)
            val accessToken = json.optString("access_token")
            val userObj = json.optJSONObject("user") ?: json
            val userId = userObj.optString("id")

            if (accessToken.isNotBlank()) {
                val session = UserSession(userId, email, accessToken)
                persistSession(session)
                _currentSession.value = session
                Result.success(session)
            } else {
                // Supabase sent verification email (email confirmation enabled)
                Result.failure(Exception("CONFIRMATION_REQUIRED:Account created! A confirmation email has been sent to $email. Please click the link in your email, then Sign In."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        appSettingsDao.deleteSetting("auth_access_token")
        appSettingsDao.deleteSetting("auth_user_id")
        appSettingsDao.deleteSetting("auth_user_email")
        _currentSession.value = null
    }

    private suspend fun persistSession(session: UserSession) {
        appSettingsDao.setSetting(AppSettingsEntity("auth_access_token", session.accessToken))
        appSettingsDao.setSetting(AppSettingsEntity("auth_user_id", session.userId))
        appSettingsDao.setSetting(AppSettingsEntity("auth_user_email", session.email))
    }

    private fun extractErrorMessage(body: String, defaultMsg: String): String {
        return try {
            val json = JSONObject(body)
            when {
                json.has("msg") -> json.getString("msg")
                json.has("error_description") -> json.getString("error_description")
                json.has("message") -> json.getString("message")
                else -> defaultMsg
            }
        } catch (_: Exception) {
            defaultMsg
        }
    }
}
