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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BluetoothConnectionReceiver : BroadcastReceiver() {

    companion object {
        var audioFocusRequest: AudioFocusRequest? = null

        // --- MUDANÇA: A estratégia agora recebe as configurações como parâmetro ---
        fun executeAntiAutoplayStrategy(context: Context, settings: UserSettings) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            Logger.log(context, "--- Iniciando Estratégia Anti-Autoplay com config: delay=${settings.pauseDelayMs}ms, reps=${settings.pauseRepetitions} ---")

            // Foco de Áudio (código existente)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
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

            // --- MUDANÇA: O loop agora usa os valores salvos pelo usuário ---
            CoroutineScope(Dispatchers.IO).launch {
                Logger.log(context, "[Saturação]: Iniciando loop de ${settings.pauseRepetitions} repetições.")
                repeat(settings.pauseRepetitions) {
                    sendCommands(context, audioManager)
                    delay(settings.pauseDelayMs)
                }
                Logger.log(context, "[Saturação]: Loop finalizado.")
                Logger.log(context, "--- Fim da Estratégia ---")
            }
        }

        private fun sendCommands(context: Context, audioManager: AudioManager) {
            val keyEventPauseDown = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
            audioManager.dispatchMediaKeyEvent(keyEventPauseDown)
            val keyEventPauseUp = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
            audioManager.dispatchMediaKeyEvent(keyEventPauseUp)

            val keyEventStopDown = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_STOP)
            audioManager.dispatchMediaKeyEvent(keyEventStopDown)
            val keyEventStopUp = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_STOP)
            audioManager.dispatchMediaKeyEvent(keyEventStopUp)

            Logger.log(context, "[Saturação]: Comandos de PAUSA e STOP enviados.")
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == BluetoothDevice.ACTION_ACL_CONNECTED) {
            Logger.log(context, "Receiver de Bluetooth recebeu uma conexão.")

            // --- MUDANÇA: Lançamos uma coroutine para ler as configurações salvas ---
            val pendingResult = goAsync() // Mantém o receiver vivo para trabalho assíncrono
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settingsManager = SettingsManager(context)
                    val settings = settingsManager.userSettingsFlow.first()

                    if (settings.isEnabledForBluetooth) {
                        Logger.log(context, "Monitoramento para Bluetooth está ATIVADO.")
                        if (isTargetBluetoothDevice(context, intent, settings)) {
                            Logger.log(context, "Dispositivo Bluetooth Alvo Conectado. Executando estratégia.")
                            executeAntiAutoplayStrategy(context, settings)
                        } else {
                            Logger.log(context, "Dispositivo Bluetooth conectado não é o alvo. Ignorando.")
                        }
                    } else {
                        Logger.log(context, "Monitoramento para Bluetooth está DESATIVADO. Ignorando.")
                    }
                } finally {
                    pendingResult.finish() // Finaliza o receiver
                }
            }
        }
    }

    // --- MUDANÇA: A função agora recebe as configurações para saber qual dispositivo é o alvo ---
    private fun isTargetBluetoothDevice(context: Context, intent: Intent, settings: UserSettings): Boolean {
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

        // Agora compara com os valores salvos, não mais com constantes
        val targetName = settings.targetDeviceName
        val targetAddress = settings.targetDeviceAddress

        if (targetName == null || targetAddress == null) {
            Logger.log(context, "Nenhum dispositivo alvo definido nas configurações.")
            return false // Nenhum dispositivo alvo foi salvo ainda
        }

        return device?.let {
            val deviceName = it.name ?: "Nome Desconhecido"
            val deviceAddress = it.address
            Logger.log(context, "Verificando dispositivo: Nome='$deviceName', Endereço='$deviceAddress' contra Alvo: Nome='$targetName', Endereço='$targetAddress'")
            deviceName.equals(targetName, ignoreCase = true) && deviceAddress.equals(targetAddress, ignoreCase = true)
        } ?: false
    }
}