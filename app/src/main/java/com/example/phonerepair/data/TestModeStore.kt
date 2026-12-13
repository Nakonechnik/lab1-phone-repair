package com.example.phonerepair.data

import android.content.Context
import com.example.phonerepair.di.NetworkTestAvailable
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TestModeStore @Inject constructor(
    @ApplicationContext context: Context,
    @param:NetworkTestAvailable val available: Boolean
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _mode = MutableStateFlow(read())
    val mode: StateFlow<NetworkTestMode> = _mode.asStateFlow()

    fun current(): NetworkTestMode = _mode.value

    fun set(mode: NetworkTestMode) {
        if (!available) return
        prefs.edit().putString(KEY, mode.name).apply()
        _mode.value = mode
    }

    private fun read(): NetworkTestMode {
        if (!available) return NetworkTestMode.NORMAL
        val saved = prefs.getString(KEY, NetworkTestMode.NORMAL.name)
        return NetworkTestMode.entries.firstOrNull { it.name == saved } ?: NetworkTestMode.NORMAL
    }

    private companion object {
        const val PREFS = "network_test_mode"
        const val KEY = "mode"
    }
}
