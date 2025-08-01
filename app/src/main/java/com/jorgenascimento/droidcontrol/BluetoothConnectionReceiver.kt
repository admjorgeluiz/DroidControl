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
import android.view.KeyEvent
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BluetoothConnectionReceiver : BroadcastReceiver() {

    companion object {
        var audioFocusRequest: AudioFocusRequest? = null

        // TORNAMOS A ESTRATÉGIA PÚBLICA PARA SER CHAMADA PELO SERVIÇO
        fun executeAntiAutoplayStrategy(context: Context) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            Logger.log(context, "--- Iniciando Estratégia Anti-Autoplay ---")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioFocusRequest?.let {
                    val result = audioManager.requestAudioFocus(it)
                    if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                        Logger.log(context, "[Foco de Áudio]: Sucesso ao obter.")
                    } else {
                        Logger.log(context, "[Foco de Áudio]: Falha ao obter (Resultado: $result)")
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val result = audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    Logger.log(context, "[Foco de Áudio]: Sucesso ao obter (método legado).")
                } else {
                    Logger.log(context, "[Foco de Áudio]: Falha ao obter (método legado). Resultado: $result")
                }
            }

            CoroutineScope(Dispatchers.IO).launch {
                Logger.log(context, "[Pausa Agressiva]: Iniciando loop.")
                for (i in 1..5) {
                    sendPauseCommand(context, audioManager)
                    delay(1000)
                }
                Logger.log(context, "[Pausa Agressiva]: Loop finalizado.")
                Logger.log(context, "--- Fim da Estratégia ---")
            }
        }

        private fun sendPauseCommand(context: Context, audioManager: AudioManager) {
            val keyEventDown = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
            audioManager.dispatchMediaKeyEvent(keyEventDown)
            val keyEventUp = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
            audioManager.dispatchMediaKeyEvent(keyEventUp)
            Logger.log(context, "[Pausa Agressiva]: Comando de PAUSA enviado.")
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        // Agora este receiver só se preocupa com Bluetooth
        if (intent.action == BluetoothDevice.ACTION_ACL_CONNECTED) {
            Logger.log(context, "Receiver de Bluetooth recebeu uma conexão.")
            if (isTargetBluetoothDevice(context, intent)) {
                Logger.log(context, "Dispositivo Bluetooth Alvo Conectado. Executando estratégia anti-autoplay.")
                executeAntiAutoplayStrategy(context)
            } else {
                Logger.log(context, "Dispositivo Bluetooth conectado não é o alvo. Ignorando.")
            }
        }
    }

    private fun isTargetBluetoothDevice(context: Context, intent: Intent): Boolean {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            Logger.log(context, "Verificação de dispositivo alvo falhou: permissão BLUETOOTH_CONNECT negada.")
            return false
        }
        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        return device?.let {
            val deviceName = it.name ?: "Nome Desconhecido"
            val deviceAddress = it.address
            Logger.log(context, "Verificando dispositivo: Nome='$deviceName', Endereço='$deviceAddress'")
            deviceName.equals(Constants.TARGET_DEVICE_NAME, ignoreCase = true) ||
                    deviceAddress.equals(Constants.TARGET_DEVICE_ADDRESS, ignoreCase = true)
        } ?: false
    }
}