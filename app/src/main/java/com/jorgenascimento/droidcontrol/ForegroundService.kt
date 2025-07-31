package com.jorgenascimento.droidcontrol

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class ForegroundService : Service() {

    private val connectionReceiver = BluetoothConnectionReceiver()

    // --- MUDANÇA 1: Adicionando o "interruptor" de status ---
    companion object {
        var isRunning = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            Constants.ACTION_START_SERVICE -> {
                if (!isRunning) { // Evita iniciar o serviço duas vezes
                    isRunning = true
                    startForegroundService()
                    registerCustomReceiver()
                }
            }
            Constants.ACTION_STOP_SERVICE -> {
                stopForegroundService()
            }
        }
        return START_STICKY
    }

    private fun startForegroundService() {
        createNotificationChannel()

        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE
        )

        // Usando os recursos de string aqui também
        val notification: Notification = NotificationCompat.Builder(this, Constants.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        startForeground(Constants.NOTIFICATION_ID, notification)
    }

    private fun stopForegroundService() {
        isRunning = false // Desliga o "interruptor"
        Log.d("ForegroundService", "Serviço de proteção parado.")
        unregisterReceiver(connectionReceiver)

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            BluetoothConnectionReceiver.audioFocusRequest?.let {
                audioManager.abandonAudioFocusRequest(it)
                Log.i("ForegroundService", "Foco de áudio liberado.")
            }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
            Log.i("ForegroundService", "Foco de áudio liberado (método legado).")
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun registerCustomReceiver() {
        val intentFilter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothConnectionReceiver.ACTION_ANDROID_AUTO_CONNECTED)
        }

        ContextCompat.registerReceiver(
            this,
            connectionReceiver,
            intentFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        Log.d("ForegroundService", "Receiver registrado para Bluetooth e Android Auto.")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                Constants.NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name), // Usando recurso de string
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        isRunning = false // Garante que o status seja falso se o serviço for destruído
        super.onDestroy()
        try {
            unregisterReceiver(connectionReceiver)
            Log.d("ForegroundService", "Receiver desregistrado no onDestroy.")
        } catch (e: IllegalArgumentException) {
            Log.w("ForegroundService", "Receiver não estava registrado.")
        }
    }
}