package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.repository.ZoyaRepository
import com.example.device.LaptopConnectionManager
import com.example.live.LiveSessionManager
import com.example.live.ZoyaState
import com.example.tools.ToolExecutionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class BackgroundAudioService : Service() {
    private val tag = "BackgroundAudioService"
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val binder = LocalBinder()

    lateinit var repository: ZoyaRepository
    lateinit var laptopManager: LaptopConnectionManager
    lateinit var toolEngine: ToolExecutionEngine
    lateinit var liveSessionManager: LiveSessionManager

    companion object {
        const val CHANNEL_ID = "zoya_assistant_channel"
        const val NOTIFICATION_ID = 1337
        var isServiceRunning = false
            private set
    }

    inner class LocalBinder : Binder() {
        fun getService(): BackgroundAudioService = this@BackgroundAudioService
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(tag, "Service onCreate")
        isServiceRunning = true

        val database = AppDatabase.getDatabase(applicationContext)
        repository = ZoyaRepository(database)
        laptopManager = LaptopConnectionManager(applicationContext, repository)
        toolEngine = ToolExecutionEngine(applicationContext, repository, laptopManager)
        liveSessionManager = LiveSessionManager(applicationContext, repository, toolEngine)

        createNotificationChannel()
        startForegroundServiceWithNotification()

        // Observe assistant state to update the ongoing notification!
        scope.launch {
            liveSessionManager.state.collectLatest { state ->
                updateNotificationForState(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(tag, "Service onStartCommand")
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Zoya Voice Core",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Zoya voice activation and task planner service"
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundServiceWithNotification() {
        val notification = buildNotification("Zoya is listening for wake-word", "Active")
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to start service in foreground: ${e.message}")
        }
    }

    private fun buildNotification(title: String, content: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Using standard launcher icon from android drawables as fallback
        val icon = android.R.drawable.ic_btn_speak_now

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(icon)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    private fun updateNotificationForState(state: ZoyaState) {
        val title = when (state) {
            ZoyaState.IDLE -> "Zoya is sleeping"
            ZoyaState.LISTENING -> "Zoya is listening..."
            ZoyaState.THINKING -> "Zoya is thinking..."
            ZoyaState.SPEAKING -> "Zoya is speaking..."
            ZoyaState.EXECUTING -> "Zoya is executing actions..."
            ZoyaState.ERROR -> "Zoya has hit an error"
            ZoyaState.RECONNECTING -> "Zoya is connecting..."
        }
        val content = when (state) {
            ZoyaState.IDLE -> "Say \"Zoya\" or tap the central orb to wake me"
            ZoyaState.LISTENING -> "Streaming real-time audio to Gemini Live"
            ZoyaState.THINKING -> "Processing commands & reasoning plans"
            ZoyaState.SPEAKING -> "Generating natural vocal feedback"
            ZoyaState.EXECUTING -> "Running safe tools & verifying steps"
            ZoyaState.ERROR -> "Something went wrong. Tap orb to retry"
            ZoyaState.RECONNECTING -> "Handshaking with Gemini servers"
        }

        val notification = buildNotification(title, content)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(tag, "Service onDestroy")
        isServiceRunning = false
        liveSessionManager.onDestroy()
        scope.cancel()
    }
}
