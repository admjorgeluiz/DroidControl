package com.jorgenascimento.droidcontrol

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Define um "atalho" para o nosso DataStore
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

// Uma classe de dados para organizar todas as nossas configurações
data class UserSettings(
    val isEnabledForBluetooth: Boolean,
    val isEnabledForAndroidAuto: Boolean,
    val targetDeviceName: String?,
    val targetDeviceAddress: String?,
    val pauseDelayMs: Long,
    val pauseRepetitions: Int
)

class SettingsManager(private val context: Context) {

    companion object {
        // Chaves para cada configuração que vamos salvar
        private val IS_ENABLED_BLUETOOTH = booleanPreferencesKey("is_enabled_bluetooth")
        private val IS_ENABLED_ANDROID_AUTO = booleanPreferencesKey("is_enabled_android_auto")
        private val TARGET_DEVICE_NAME = stringPreferencesKey("target_device_name")
        private val TARGET_DEVICE_ADDRESS = stringPreferencesKey("target_device_address")
        private val PAUSE_DELAY_MS = longPreferencesKey("pause_delay_ms")
        private val PAUSE_REPETITIONS = intPreferencesKey("pause_repetitions")
    }

    // Este "Flow" nos permitirá "ouvir" as mudanças nas configurações em tempo real
    val userSettingsFlow: Flow<UserSettings> = context.dataStore.data
        .map { preferences ->
            UserSettings(
                isEnabledForBluetooth = preferences[IS_ENABLED_BLUETOOTH] ?: true, // Padrão: ligado
                isEnabledForAndroidAuto = preferences[IS_ENABLED_ANDROID_AUTO] ?: true, // Padrão: ligado
                targetDeviceName = preferences[TARGET_DEVICE_NAME],
                targetDeviceAddress = preferences[TARGET_DEVICE_ADDRESS],
                pauseDelayMs = preferences[PAUSE_DELAY_MS] ?: 500L, // Padrão: 500ms
                pauseRepetitions = preferences[PAUSE_REPETITIONS] ?: 30 // Padrão: 30 vezes
            )
        }

    // Funções para ATUALIZAR cada configuração
    suspend fun setBluetoothEnabled(isEnabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IS_ENABLED_BLUETOOTH] = isEnabled
        }
    }

    suspend fun setAndroidAutoEnabled(isEnabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IS_ENABLED_ANDROID_AUTO] = isEnabled
        }
    }

    suspend fun setTargetDevice(name: String, address: String) {
        context.dataStore.edit { preferences ->
            preferences[TARGET_DEVICE_NAME] = name
            preferences[TARGET_DEVICE_ADDRESS] = address
        }
    }

    suspend fun setPauseDelay(delayMs: Long) {
        context.dataStore.edit { preferences ->
            preferences[PAUSE_DELAY_MS] = delayMs
        }
    }

    suspend fun setPauseRepetitions(repetitions: Int) {
        context.dataStore.edit { preferences ->
            preferences[PAUSE_REPETITIONS] = repetitions
        }
    }
}