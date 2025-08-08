package com.jorgenascimento.droidcontrol

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class BluetoothConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED) {
            val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
            val newState = intent.getIntExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, -1)
            val mediaPlaybackServiceIntent = Intent(context, MediaPlaybackService::class.java)

            // Usamos runBlocking para ler a configuração de forma síncrona, pois o receiver tem vida curta
            runBlocking {
                val settings = SettingsManager(context).userSettingsFlow.first()
                if (settings.isEnabledForBluetooth && isTargetBluetoothDevice(context, device, settings)) {
                    when (newState) {
                        BluetoothProfile.STATE_CONNECTING, BluetoothProfile.STATE_CONNECTED -> {
                            Logger.log(context, "[Vigia]: Dispositivo alvo CONECTANDO/CONECTADO. Ativando Player Fantasma.")
                            context.startService(mediaPlaybackServiceIntent)
                        }
                        BluetoothProfile.STATE_DISCONNECTED -> {
                            Logger.log(context, "[Vigia]: Dispositivo alvo DESCONECTADO. Desativando Player Fantasma.")
                            context.stopService(mediaPlaybackServiceIntent)
                        }
                    }
                }
            }
        }
    }

    private fun isTargetBluetoothDevice(context: Context, device: BluetoothDevice?, settings: UserSettings): Boolean {
        if (device == null || ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            return false
        }

        val targetName = settings.targetDeviceName
        val targetAddress = settings.targetDeviceAddress
        if (targetName == null || targetAddress == null) return false

        val deviceName = try { device.name } catch (_: SecurityException) { "Nome Desconhecido" } ?: "Nome Desconhecido"
        val deviceAddress = device.address

        Logger.log(context, "Verificando dispositivo: Nome='$deviceName', Endereço='$deviceAddress' contra Alvo: Nome='$targetName', Endereço='$targetAddress'")
        return deviceName.equals(targetName, ignoreCase = true) && deviceAddress.equals(targetAddress, ignoreCase = true)
    }
}