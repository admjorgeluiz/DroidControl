package com.jorgenascimento.droidcontrol

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import androidx.car.app.connection.CarConnection
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.Observer
import kotlinx.coroutines.*
import androidx.lifecycle.lifecycleScope


class ForegroundService : LifecycleService() {

    private lateinit var settingsManager: SettingsManager
    private val mediaPlaybackServiceIntent by lazy { Intent(this, MediaPlaybackService::class.java) }
    private var suppressionJob: Job? = null
    private var cachedSettings: UserSettings? = null

    // O "Vigia" interno, agora com a "Ação Imediata"
    private val connectionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED) {
                val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }

                val newState = intent.getIntExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, -1)

                cachedSettings?.let { settings ->
                    if (settings.isEnabledForBluetooth && isTargetBluetoothDevice(context, device, settings)) {

                        // --- LÓGICA DE AÇÃO IMEDIATA APLICADA AQUI ---
                        when (newState) {
                            BluetoothProfile.STATE_CONNECTING -> {
                                Logger.log(context, "[Vigia Interno]: Dispositivo alvo INICIANDO CONEXÃO. Ação Imediata de Foco de Áudio.")
                                requestInitialAudioFocus(context) // Ação Imediata!
                                handleConnectionState(newState)
                            }
                            BluetoothProfile.STATE_CONNECTED -> {
                                Logger.log(context, "[Vigia Interno]: Dispositivo alvo JÁ CONECTADO. Acionando estratégia.")
                                handleConnectionState(newState)
                            }
                            BluetoothProfile.STATE_DISCONNECTED -> {
                                Logger.log(context, "[Vigia Interno]: Dispositivo alvo DESCONECTADO. Parando estratégia.")
                                handleConnectionState(newState)
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        var isRunning = false
        var audioFocusRequest: AudioFocusRequest? = null
    }

    override fun onCreate() {
        super.onCreate()
        settingsManager = SettingsManager(this)
        cacheInitialSettings()
        setupCarConnectionListener()
        Logger.log(this, "Serviço criado e configurações iniciais cacheadas.")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == Constants.ACTION_START_SERVICE && !isRunning) {
            isRunning = true
            startForegroundService()
            registerBluetoothReceiver()
        } else if (intent?.action == Constants.ACTION_STOP_SERVICE) {
            stopForegroundService()
        }
        return START_STICKY
    }

    private fun cacheInitialSettings() {
        lifecycleScope.launch {
            settingsManager.userSettingsFlow.collect { settings ->
                cachedSettings = settings
                Logger.log(this@ForegroundService, "Configurações atualizadas em cache.")
            }
        }
    }

    private fun setupCarConnectionListener() {
        CarConnection(this).type.observe(this, Observer { connectionState ->
            cachedSettings?.let { settings ->
                if (settings.isEnabledForAndroidAuto) {
                    if (connectionState == CarConnection.CONNECTION_TYPE_PROJECTION) {
                        Logger.log(this@ForegroundService, "[Controlador]: Android Auto CONECTADO. Ativando Estratégia Combinada.")
                        startCombinedStrategy()
                    } else {
                        Logger.log(this@ForegroundService, "[Controlador]: Android Auto DESCONECTADO. Desativando Estratégia Combinada.")
                        stopCombinedStrategy()
                    }
                }
            }
        })
    }

    private fun handleConnectionState(newState: Int) {
        when (newState) {
            BluetoothProfile.STATE_CONNECTING, BluetoothProfile.STATE_CONNECTED -> {
                startCombinedStrategy()
            }
            BluetoothProfile.STATE_DISCONNECTED -> {
                stopCombinedStrategy()
            }
        }
    }

    private fun startCombinedStrategy() {
        startService(mediaPlaybackServiceIntent)
        suppressionJob?.cancel()
        suppressionJob = lifecycleScope.launch(Dispatchers.IO) {
            cachedSettings?.let {
                executeSaturationAttack(this@ForegroundService, it)
            }
        }
    }

    private fun stopCombinedStrategy() {
        stopService(mediaPlaybackServiceIntent)
        suppressionJob?.cancel()
        releaseAudioFocus()
    }

    // --- NOVA FUNÇÃO DE "REFLEXO" PARA AÇÃO IMEDIATA ---
    private fun requestInitialAudioFocus(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .build()
            audioManager.requestAudioFocus(audioFocusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        }
    }

    private suspend fun executeSaturationAttack(context: Context, settings: UserSettings) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        Logger.log(context, "--- [Saturação] Iniciando ataque de ${settings.pauseRepetitions} repetições ---")
        requestAudioFocus(audioManager)
        repeat(settings.pauseRepetitions) {
            if (suppressionJob?.isActive != true) return@repeat
            sendCommands(context, audioManager)
            delay(settings.pauseDelayMs)
        }
        Logger.log(context, "--- [Saturação] Ataque finalizado. Player Fantasma continua de guarda. ---")
    }

    private fun requestAudioFocus(audioManager: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .build()
            audioFocusRequest?.let { audioManager.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
        Logger.log(this, "[Executor]: Foco de áudio solicitado.")
    }

    private fun releaseAudioFocus() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
        Logger.log(this, "[Executor]: Foco de áudio liberado.")
    }

    private fun sendCommands(context: Context, audioManager: AudioManager) {
        val keyEventPauseDown = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
        audioManager.dispatchMediaKeyEvent(keyEventPauseDown)
        val keyEventStopDown = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_STOP)
        audioManager.dispatchMediaKeyEvent(keyEventStopDown)
        Logger.log(context, "[Executor]: Comandos de PAUSA e STOP enviados.")
    }

    private fun registerBluetoothReceiver() {
        val intentFilter = IntentFilter(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
        ContextCompat.registerReceiver(this, connectionReceiver, intentFilter, ContextCompat.RECEIVER_EXPORTED)
        Logger.log(this, "Vigia (Receiver) registrado para MUDANÇAS DE ESTADO da conexão Bluetooth.")
    }

    private fun stopForegroundService() {
        if (isRunning) {
            isRunning = false
            stopCombinedStrategy()
            try { unregisterReceiver(connectionReceiver) } catch (_: Exception) {}
            stopSelf()
            Logger.log(this, "Serviço Controlador parado.")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        suppressionJob?.cancel()
        isRunning = false
        Logger.log(this, "Serviço Controlador destruído.")
    }

    private fun startForegroundService() {
        createNotificationChannel()
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE)
        val notification: Notification = NotificationCompat.Builder(this, Constants.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
        startForeground(Constants.NOTIFICATION_ID, notification)
        Logger.log(this, "Serviço Controlador em primeiro plano.")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(Constants.NOTIFICATION_CHANNEL_ID, getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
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
        return deviceName.equals(targetName, ignoreCase = true) && deviceAddress.equals(targetAddress, ignoreCase = true)
    }
}