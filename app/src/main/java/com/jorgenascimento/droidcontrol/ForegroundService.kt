package com.jorgenascimento.droidcontrol

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.car.app.connection.CarConnection
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.Observer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ForegroundService : LifecycleService() {

    private val connectionReceiver = BluetoothConnectionReceiver()
    private lateinit var settingsManager: SettingsManager

    // --- MUDANÇA: Criando nosso próprio escopo de corrotina ---
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)

    companion object {
        var isRunning = false
    }

    override fun onCreate() {
        super.onCreate()
        settingsManager = SettingsManager(this)
        Logger.log(this, "Serviço está sendo criado (onCreate).")
        setupCarConnectionListener()
    }

    private fun setupCarConnectionListener() {
        Logger.log(this, "Configurando listener oficial do Android Auto.")
        val carConnection = CarConnection(this)
        carConnection.type.observe(this, Observer { connectionState ->
            if (connectionState == CarConnection.CONNECTION_TYPE_PROJECTION) {
                Logger.log(this, "[CONEXÃO OFICIAL]: Android Auto CONECTADO.")
                // --- MUDANÇA: Usando nosso 'serviceScope' em vez do 'lifecycleScope' ---
                serviceScope.launch {
                    val settings = settingsManager.userSettingsFlow.first()
                    if (settings.isEnabledForAndroidAuto) {
                        Logger.log(this@ForegroundService, "Monitoramento para Android Auto está ATIVADO. Executando estratégia.")
                        BluetoothConnectionReceiver.executeAntiAutoplayStrategy(this@ForegroundService, settings)
                    } else {
                        Logger.log(this@ForegroundService, "Monitoramento para Android Auto está DESATIVADO. Ignorando.")
                    }
                }
            } else {
                Logger.log(this, "[CONEXÃO OFICIAL]: Android Auto DESCONECTADO.")
            }
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            Constants.ACTION_START_SERVICE -> {
                if (!isRunning) {
                    Logger.log(this, "Ação para INICIAR serviço recebida.")
                    isRunning = true
                    startForegroundService()
                    registerBluetoothReceiver()
                }
            }
            Constants.ACTION_STOP_SERVICE -> {
                Logger.log(this, "Ação para PARAR serviço recebida.")
                stopForegroundService()
            }
        }
        return START_STICKY
    }

    private fun registerBluetoothReceiver() {
        val intentFilter = IntentFilter(BluetoothDevice.ACTION_ACL_CONNECTED)
        ContextCompat.registerReceiver(
            this,
            connectionReceiver,
            intentFilter,
            ContextCompat.RECEIVER_EXPORTED
        )
        Logger.log(this, "Receiver registrado APENAS para Bluetooth.")
    }

    private fun stopForegroundService() {
        isRunning = false
        Logger.log(this, "Parando serviço...")
        unregisterReceiver(connectionReceiver)
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            BluetoothConnectionReceiver.audioFocusRequest?.let {
                audioManager.abandonAudioFocusRequest(it)
                Logger.log(this, "Foco de áudio liberado.")
            }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
            Logger.log(this, "Foco de áudio liberado (método legado).")
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        Logger.log(this, "Serviço efetivamente parado.")
    }

    override fun onDestroy() {
        super.onDestroy()
        // --- MUDANÇA: Cancelando nosso escopo quando o serviço é destruído ---
        serviceJob.cancel()
        isRunning = false
        Logger.log(this, "Serviço destruído (onDestroy).")
        try {
            unregisterReceiver(connectionReceiver)
        } catch (_: Exception) {
            // Ignora o erro
        }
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
        Logger.log(this, "Serviço iniciado em primeiro plano.")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(Constants.NOTIFICATION_CHANNEL_ID, getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }
}