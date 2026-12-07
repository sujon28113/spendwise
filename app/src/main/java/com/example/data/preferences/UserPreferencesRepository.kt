package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spendwise_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class CurrencyOption(val code: String, val symbol: String, val label: String) {
    BDT("BDT", "৳", "Bangladeshi Taka (৳)"),
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    INR("INR", "₹", "Indian Rupee (₹)");

    companion object {
        fun fromCode(code: String): CurrencyOption = entries.firstOrNull { it.code == code } ?: BDT
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val currencyCode: String = "BDT",
    val languageCode: String = "en",
    val firstDayOfMonth: Int = 1,
    val notificationsEnabled: Boolean = true,
    val budgetAlertThreshold1: Int = 70,
    val budgetAlertThreshold2: Int = 90,
    val appLockEnabled: Boolean = false,
    val useDeviceCredential: Boolean = true,
    val pinHash: String = "",
    val hideBalances: Boolean = false,
    val aiAssistantConsent: Boolean = false,
    val onboardingCompleted: Boolean = false
) {
    val currency: CurrencyOption get() = CurrencyOption.fromCode(currencyCode)
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val FIRST_DAY_OF_MONTH = intPreferencesKey("first_day_of_month")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ALERT_T1 = intPreferencesKey("budget_alert_t1")
        val ALERT_T2 = intPreferencesKey("budget_alert_t2")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val USE_DEVICE_CREDENTIAL = booleanPreferencesKey("use_device_credential")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val AI_CONSENT = booleanPreferencesKey("ai_assistant_consent")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            currencyCode = prefs[Keys.CURRENCY_CODE] ?: "BDT",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            firstDayOfMonth = (prefs[Keys.FIRST_DAY_OF_MONTH] ?: 1).coerceIn(1, 28),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            budgetAlertThreshold1 = (prefs[Keys.ALERT_T1] ?: 70).coerceIn(10, 95),
            budgetAlertThreshold2 = (prefs[Keys.ALERT_T2] ?: 90).coerceIn(20, 100),
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            useDeviceCredential = prefs[Keys.USE_DEVICE_CREDENTIAL] ?: true,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
            aiAssistantConsent = prefs[Keys.AI_CONSENT] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setCurrencyCode(code: String) = context.dataStore.edit { it[Keys.CURRENCY_CODE] = code }
    suspend fun setLanguageCode(code: String) = context.dataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    suspend fun setFirstDayOfMonth(day: Int) = context.dataStore.edit { it[Keys.FIRST_DAY_OF_MONTH] = day.coerceIn(1, 28) }
    suspend fun setNotificationsEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    suspend fun setBudgetAlertThresholds(t1: Int, t2: Int) = context.dataStore.edit {
        it[Keys.ALERT_T1] = t1.coerceIn(10, 95)
        it[Keys.ALERT_T2] = t2.coerceIn(t1 + 5, 100)
    }
    suspend fun setAppLock(enabled: Boolean, useDeviceCredential: Boolean = true) = context.dataStore.edit {
        it[Keys.APP_LOCK_ENABLED] = enabled
        it[Keys.USE_DEVICE_CREDENTIAL] = useDeviceCredential
    }
    suspend fun setAppPin(pin: String) = context.dataStore.edit {
        it[Keys.PIN_HASH] = hashPin(pin)
        it[Keys.USE_DEVICE_CREDENTIAL] = false
        it[Keys.APP_LOCK_ENABLED] = true
    }
    suspend fun setHideBalances(hide: Boolean) = context.dataStore.edit { it[Keys.HIDE_BALANCES] = hide }
    suspend fun setAiConsent(consent: Boolean) = context.dataStore.edit { it[Keys.AI_CONSENT] = consent }
    suspend fun setOnboardingCompleted(done: Boolean) = context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = done }

    suspend fun resetPreferences() = context.dataStore.edit {
        it.clear()
        it[Keys.ONBOARDING_COMPLETED] = true
    }

    companion object {
        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
