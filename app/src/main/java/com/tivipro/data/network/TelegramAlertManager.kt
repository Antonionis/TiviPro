package com.tivipro.data.network

import android.content.Context
import android.content.SharedPreferences

object TelegramAlertManager {

    private const val PREFS_NAME = "tivipro_telegram_prefs"
    const val DEFAULT_BOT_USERNAME = "@tivipro_bot"

    fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getTelegramUser(context: Context): String {
        return getPrefs(context).getString("telegram_user", "") ?: ""
    }

    fun saveTelegramConfig(context: Context, user: String) {
        val formattedUser = user.trim().let { u ->
            if (u.isBlank()) ""
            else if (u.startsWith("@") || u.all { it.isDigit() || it == '-' }) u
            else "@$u"
        }
        getPrefs(context).edit()
            .putString("telegram_user", formattedUser)
            .apply()
    }

    fun clearTelegramConfig(context: Context) {
        getPrefs(context).edit()
            .remove("telegram_user")
            .apply()
    }

    fun getLeadTimeMinutes(context: Context): Int {
        val stored = getPrefs(context).getInt("alert_lead_time_mins", ServerAlertManager.DEFAULT_LEAD_MINUTES)
        return ServerAlertManager.normalizeLeadMinutes(stored)
    }

    fun setLeadTimeMinutes(context: Context, mins: Int) {
        getPrefs(context).edit()
            .putInt("alert_lead_time_mins", ServerAlertManager.normalizeLeadMinutes(mins))
            .apply()
    }

    private fun getStore(context: Context): SharedPreferencesAlertStore {
        return SharedPreferencesAlertStore(getPrefs(context.applicationContext))
    }

    fun getSavedAlerts(context: Context): Map<String, SavedAlert> {
        return getStore(context).getAll()
    }

    fun saveAlert(context: Context, alert: SavedAlert) {
        getStore(context).put(alert)
    }

    fun removeAlert(context: Context, eventId: String) {
        getStore(context).remove(eventId)
    }

    fun getAlertedEventIds(context: Context): Set<String> {
        return getSavedAlerts(context).keys
    }

    fun getPendingEventIds(context: Context): Set<String> {
        return getSavedAlerts(context)
            .filterValues { it.pendingSync }
            .keys
    }

    fun isEventAlerted(context: Context, eventId: String): Boolean {
        return getAlertedEventIds(context).contains(eventId)
    }

    fun isConfigured(context: Context): Boolean {
        return getTelegramUser(context).isNotBlank()
    }
}
