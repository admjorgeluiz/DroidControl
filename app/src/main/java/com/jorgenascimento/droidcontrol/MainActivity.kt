package com.jorgenascimento.droidcontrol

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var toggleButton: Button
    private var isServiceRunning = false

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
        setContentView(R.layout.activity_main)

        toggleButton = findViewById(R.id.toggle_button)
        val viewLogButton: Button = findViewById(R.id.view_log_button)

        toggleButton.setOnClickListener {
            if (isServiceRunning) {
                stopProtectionService()
            } else {
                checkAndRequestPermissions()
            }
        }

        viewLogButton.setOnClickListener {
            startActivity(Intent(this, LogActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        isServiceRunning = ForegroundService.isRunning
        updateButtonState()
    }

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

    private fun updateButtonState() {
        if (isServiceRunning) {
            toggleButton.text = getString(R.string.button_deactivate_protection)
        } else {
            toggleButton.text = getString(R.string.button_activate_protection)
        }
    }
}