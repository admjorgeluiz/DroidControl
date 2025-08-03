package com.jorgenascimento.droidcontrol

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.jorgenascimento.droidcontrol.databinding.ActivitySettingsBinding
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var settingsManager: SettingsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsManager = SettingsManager(this)

        loadCurrentSettings()

        binding.saveSettingsButton.setOnClickListener {
            saveSettings()
        }
    }

    private fun loadCurrentSettings() {
        lifecycleScope.launch {
            val currentSettings = settingsManager.userSettingsFlow.first()

            // --- MUDANÇA: Preenche os novos switches ---
            binding.androidAutoSwitch.isChecked = currentSettings.isEnabledForAndroidAuto
            binding.bluetoothDeviceSwitch.isChecked = currentSettings.isEnabledForBluetooth

            binding.delayEditText.setText(currentSettings.pauseDelayMs.toString())
            binding.repetitionsEditText.setText(currentSettings.pauseRepetitions.toString())
        }
    }

    private fun saveSettings() {
        // --- MUDANÇA: Lê o estado dos novos switches ---
        val isAndroidAutoEnabled = binding.androidAutoSwitch.isChecked
        val isBluetoothEnabled = binding.bluetoothDeviceSwitch.isChecked

        val delayText = binding.delayEditText.text.toString()
        val repetitionsText = binding.repetitionsEditText.text.toString()

        if (delayText.isBlank() || repetitionsText.isBlank()) {
            Toast.makeText(this, "Por favor, preencha todos os campos.", Toast.LENGTH_SHORT).show()
            return
        }

        val delay = delayText.toLongOrNull() ?: 500L
        val repetitions = repetitionsText.toIntOrNull() ?: 30

        lifecycleScope.launch {
            // --- MUDANÇA: Salva os novos valores dos switches ---
            settingsManager.setAndroidAutoEnabled(isAndroidAutoEnabled)
            settingsManager.setBluetoothEnabled(isBluetoothEnabled)

            settingsManager.setPauseDelay(delay)
            settingsManager.setPauseRepetitions(repetitions)

            Toast.makeText(this@SettingsActivity, "Configurações salvas!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}