package com.jorgenascimento.droidcontrol

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.car.app.connection.CarConnection
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// ForegroundService agora é apenas um controlador
class ForegroundService : LifecycleService() {

    private val connectionReceiver = BluetoothConnectionReceiver()
    private lateinit var settingsManager: SettingsManager
    private val mediaPlaybackServiceIntent by lazy { Intent(this, MediaPlaybackService::class.java) }

    companion object {
        var isRunning = false
    }

    override fun onCreate() {
        super.onCreate()
        settingsManager = SettingsManager(this)
        setupCarConnectionListener()
        Logger.log(this, "Serviço Controlador criado.")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            Constants.ACTION_START_SERVICE -> {
                if (!isRunning) {
                    isRunning = true
                    startForegroundService()
                    registerBluetoothReceiver()
                }
            }
            Constants.ACTION_STOP_SERVICE -> stopForegroundService()
        }
        return START_STICKY
    }

    private fun setupCarConnectionListener() {
        CarConnection(this).type.observe(this, Observer { connectionState ->
            lifecycleScope.launch {
                val settings = settingsManager.userSettingsFlow.first()
                if (settings.isEnabledForAndroidAuto) {
                    if (connectionState == CarConnection.CONNECTION_TYPE_PROJECTION) {
                        Logger.log(this@ForegroundService, "[Controlador]: Android Auto CONECTADO. Ativando Player Fantasma.")
                        startService(mediaPlaybackServiceIntent) // Ativa o player
                    } else {
                        Logger.log(this@ForegroundService, "[Controlador]: Android Auto DESCONECTADO. Desativando Player Fantasma.")
                        stopService(mediaPlaybackServiceIntent) // Desativa o player
                    }
                }
            }
        })
    }

    private fun registerBluetoothReceiver() {
        val intentFilter = IntentFilter(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
        ContextCompat.registerReceiver(this, connectionReceiver, intentFilter, ContextCompat.RECEIVER_EXPORTED)
        Logger.log(this, "Vigia (Receiver) de Bluetooth registrado.")
    }

    private fun stopForegroundService() {
        if (isRunning) {
            isRunning = false
            stopService(mediaPlaybackServiceIntent) // Garante que o player fantasma pare
            try { unregisterReceiver(connectionReceiver) } catch (_: Exception) {}
            stopSelf()
            Logger.log(this, "Serviço Controlador parado.")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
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
}