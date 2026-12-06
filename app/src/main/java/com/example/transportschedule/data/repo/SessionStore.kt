package com.example.transportschedule.data.repo

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Сессия и настройки в SharedPreferences. */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    private val _userId = MutableStateFlow(prefs.getLong("user_id", -1L))
    val userId: StateFlow<Long> = _userId

    private val _userName = MutableStateFlow(prefs.getString("user_name", "") ?: "")
    val userName: StateFlow<String> = _userName

    private val _darkTheme = MutableStateFlow(prefs.getBoolean("dark_theme", false))
    val darkTheme: StateFlow<Boolean> = _darkTheme

    fun setUser(id: Long, name: String) {
        prefs.edit().putLong("user_id", id).putString("user_name", name).apply()
        _userId.value = id
        _userName.value = name
    }

    fun logout() {
        prefs.edit().remove("user_id").remove("user_name").apply()
        _userId.value = -1L
        _userName.value = ""
    }

    fun setDarkTheme(value: Boolean) {
        prefs.edit().putBoolean("dark_theme", value).apply()
        _darkTheme.value = value
    }
}
