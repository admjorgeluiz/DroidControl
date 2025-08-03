package com.jorgenascimento.droidcontrol

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.jorgenascimento.droidcontrol.databinding.ActivityMainBinding
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var isServiceRunning = false
    private lateinit var settingsManager: SettingsManager

    private val requestPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val allGranted = permissions.entries.all { it.value }
            if (allGranted) {
                Toast.makeText(this, getString(R.string.toast_permissions_granted), Toast.LENGTH_SHORT).show()
                startProtectionService()
            } else {
                Toast.makeText(this, getString(R.string.toast_permissions_denied), Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsManager = SettingsManager(this)

        binding.toggleButton.setOnClickListener {
            if (isServiceRunning) {
                stopProtectionService()
            } else {
                checkAndRequestPermissions()
            }
        }

        binding.selectDeviceButton.setOnClickListener {
            startActivity(Intent(this, DeviceListActivity::class.java))
        }

        binding.settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.viewLogButton.setOnClickListener {
            startActivity(Intent(this, LogActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        isServiceRunning = ForegroundService.isRunning
        updateButtonState()
        updateSelectedDeviceDisplay()
    }

    private fun updateSelectedDeviceDisplay() {
        lifecycleScope.launch {
            val settings = settingsManager.userSettingsFlow.first()
            val deviceName = settings.targetDeviceName

            if (deviceName.isNullOrBlank()) {
                binding.selectedDeviceTextview.text = getString(R.string.nenhum_dispositivo_selecionado)
            } else {
                binding.selectedDeviceTextview.text = deviceName
            }
        }
    }

    private fun updateButtonState() {
        if (isServiceRunning) {
            binding.toggleButton.text = getString(R.string.button_deactivate_protection)
        } else {
            binding.toggleButton.text = getString(R.string.button_activate_protection)
        }
    }

    // --- CÓDIGO RESTAURADO ABAIXO ---

    private fun checkAndRequestPermissions() {
        val requiredPermissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                requiredPermissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requiredPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (requiredPermissions.isNotEmpty()) {
            Toast.makeText(this, getString(R.string.toast_permissions_needed), Toast.LENGTH_LONG).show()
            requestPermissionsLauncher.launch(requiredPermissions.toTypedArray())
        } else {
            startProtectionService()
        }
    }

    private fun startProtectionService() {
        val serviceIntent = Intent(this, ForegroundService::class.java).apply {
            action = Constants.ACTION_START_SERVICE
        }
        ContextCompat.startForegroundService(this, serviceIntent)
        isServiceRunning = true
        updateButtonState()
        Toast.makeText(this, getString(R.string.toast_protection_activated), Toast.LENGTH_SHORT).show()
    }

    private fun stopProtectionService() {
        val serviceIntent = Intent(this, ForegroundService::class.java).apply {
            action = Constants.ACTION_STOP_SERVICE
        }
        stopService(serviceIntent)
        isServiceRunning = false
        updateButtonState()
        Toast.makeText(this, getString(R.string.toast_protection_deactivated), Toast.LENGTH_SHORT).show()
    }
}