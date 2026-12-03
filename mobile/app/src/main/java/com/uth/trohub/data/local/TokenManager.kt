package com.uth.trohub.data.local

import android.content.Context
import android.content.SharedPreferences

object TokenManager {
    private const val PREFS_NAME = "trohub_prefs"
    private const val KEY_TOKEN = "jwt_token"
    const val BASE_URL = "https://trohub-mobile-app.onrender.com/api/v1/"
    private const val KEY_ACTIVE_PROPERTY_ID = "active_property_id"
    private const val KEY_ACTIVE_PROPERTY_NAME = "active_property_name"
    private const val KEY_BANK_NAME = "bank_name"
    private const val KEY_BANK_ACCOUNT = "bank_account"
    private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    private const val KEY_USER_MODE = "user_mode"
    private const val KEY_LAST_USERNAME = "last_username"
    private const val KEY_GOOGLE_CLIENT_ID = "google_client_id"
    const val DEFAULT_GOOGLE_CLIENT_ID = "168084367226-bsoofvu2lu3mt8q1iuruksgao5tfc63h.apps.googleusercontent.com"

    const val MODE_TENANT = "TENANT"
    const val MODE_LANDLORD = "LANDLORD"

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun saveToken(token: String) {
        prefs?.edit()?.putString(KEY_TOKEN, token)?.apply()
    }

    fun getToken(): String? {
        return prefs?.getString(KEY_TOKEN, null)
    }

    fun clearToken() {
        prefs?.edit()?.remove(KEY_TOKEN)?.apply()
    }

    fun isLoggedIn(): Boolean {
        return !getToken().isNullOrBlank()
    }

    fun saveActiveProperty(id: String, name: String) {
        prefs?.edit()
            ?.putString(KEY_ACTIVE_PROPERTY_ID, id)
            ?.putString(KEY_ACTIVE_PROPERTY_NAME, name)
            ?.apply()
    }

    fun getActivePropertyId(): String? {
        return prefs?.getString(KEY_ACTIVE_PROPERTY_ID, null)
    }

    fun getActivePropertyName(): String? {
        return prefs?.getString(KEY_ACTIVE_PROPERTY_NAME, null)
    }

    fun saveBankInfo(bankName: String, accountNumber: String) {
        prefs?.edit()
            ?.putString(KEY_BANK_NAME, bankName)
            ?.putString(KEY_BANK_ACCOUNT, accountNumber)
            ?.apply()
    }

    fun getBankName(): String? {
        return prefs?.getString(KEY_BANK_NAME, null)
    }

    fun getBankAccount(): String? {
        return prefs?.getString(KEY_BANK_ACCOUNT, null)
    }

    fun isOnboardingCompleted(): Boolean {
        return prefs?.getBoolean(KEY_ONBOARDING_COMPLETED, false) ?: false
    }

    fun setOnboardingCompleted(completed: Boolean) {
        prefs?.edit()?.putBoolean(KEY_ONBOARDING_COMPLETED, completed)?.apply()
    }

    fun getUserMode(): String {
        return prefs?.getString(KEY_USER_MODE, MODE_TENANT) ?: MODE_TENANT
    }

    fun setUserMode(mode: String) {
        prefs?.edit()?.putString(KEY_USER_MODE, mode)?.apply()
    }

    fun saveLastUsername(username: String) {
        prefs?.edit()?.putString(KEY_LAST_USERNAME, username)?.apply()
    }

    fun getLastUsername(): String? {
        return prefs?.getString(KEY_LAST_USERNAME, null)
    }

    fun getGoogleClientId(): String {
        return prefs?.getString(KEY_GOOGLE_CLIENT_ID, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_GOOGLE_CLIENT_ID
    }

    fun saveGoogleClientId(clientId: String) {
        prefs?.edit()?.putString(KEY_GOOGLE_CLIENT_ID, clientId.trim())?.apply()
    }

    fun clearSession() {
        prefs?.edit()
            ?.remove(KEY_TOKEN)
            ?.remove(KEY_ACTIVE_PROPERTY_ID)
            ?.remove(KEY_ACTIVE_PROPERTY_NAME)
            ?.remove(KEY_BANK_NAME)
            ?.remove(KEY_BANK_ACCOUNT)
            ?.apply()
    }
}