package com.jorgenascimento.droidcontrol

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BluetoothConnectionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_ANDROID_AUTO_CONNECTED = "com.google.android.gms.car.CONNECTED"
        // Criamos um objeto para manter o foco de áudio enquanto o serviço estiver ativo
        var audioFocusRequest: AudioFocusRequest? = null
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d("DroidControlReceiver", "Ação recebida: $action")

        val isAndroidAuto = action == ACTION_ANDROID_AUTO_CONNECTED
        val isBluetooth = action == BluetoothDevice.ACTION_ACL_CONNECTED

        if (isAndroidAuto) {
            Log.i("DroidControlReceiver", "Android Auto Conectado. Executando estratégia anti-autoplay.")
            executeAntiAutoplayStrategy(context)
            return
        }

        if (isBluetooth) {
            // Lógica para verificar se é o dispositivo Bluetooth alvo
            if (isTargetBluetoothDevice(context, intent)) {
                Log.i("DroidControlReceiver", "Dispositivo Bluetooth Alvo Conectado. Executando estratégia anti-autoplay.")
                executeAntiAutoplayStrategy(context)
            }
        }
    }

    private fun executeAntiAutoplayStrategy(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // --- FRENTE 1: ROUBAR O FOCO DE ÁUDIO ---
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener { } // Listener vazio, só queremos roubar o foco
                .build()
            audioFocusRequest?.let {
                audioManager.requestAudioFocus(it)
                Log.i("DroidControlReceiver", "Foco de áudio solicitado.")
            }
        } else {
            // Versão legada para Androids mais antigos
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            Log.i("DroidControlReceiver", "Foco de áudio solicitado (método legado).")
        }


        // --- FRENTE 2: PAUSA IMEDIATA E REPETIDA ---
        CoroutineScope(Dispatchers.IO).launch {
            Log.i("DroidControlReceiver", "Iniciando loop de pausa agressiva.")
            for (i in 1..5) {
                // Envia 5 comandos de pausa em 5 segundos
                sendPauseCommand(audioManager)
                delay(1000)
            }
            Log.i("DroidControlReceiver", "Loop de pausa finalizado.")
        }
    }

    private fun sendPauseCommand(audioManager: AudioManager) {
        val keyEventDown = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
        audioManager.dispatchMediaKeyEvent(keyEventDown)
        val keyEventUp = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
        audioManager.dispatchMediaKeyEvent(keyEventUp)
        Log.d("DroidControlReceiver", "Comando de PAUSA enviado.")
    }

    private fun isTargetBluetoothDevice(context: Context, intent: Intent): Boolean {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        return device?.let {
            val deviceName = it.name ?: ""
            val deviceAddress = it.address
            deviceName.equals(Constants.TARGET_DEVICE_NAME, ignoreCase = true) ||
                    deviceAddress.equals(Constants.TARGET_DEVICE_ADDRESS, ignoreCase = true)
        } ?: false
    }
}