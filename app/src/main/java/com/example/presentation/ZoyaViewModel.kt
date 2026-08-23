package com.example.presentation

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.DeviceEntity
import com.example.data.local.entity.HistoryEntity
import com.example.data.local.entity.MemoryEntity
import com.example.live.ZoyaState
import com.example.service.BackgroundAudioService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

class ZoyaViewModel(application: Application) : AndroidViewModel(application) {
    private val tag = "ZoyaViewModel"
    private val context = application.applicationContext

    // Service binding state
    private val _isServiceBound = MutableStateFlow(false)
    val isServiceBound: StateFlow<Boolean> = _isServiceBound

    private var zoyaService: BackgroundAudioService? = null
    private var isServiceStarted = false

    // Reactive streams backed by Room DB, exposed only if service is bound
    private val _pairedDevices = MutableStateFlow<List<DeviceEntity>>(emptyList())
    val pairedDevices: StateFlow<List<DeviceEntity>> = _pairedDevices

    private val _historyLogs = MutableStateFlow<List<HistoryEntity>>(emptyList())
    val historyLogs: StateFlow<List<HistoryEntity>> = _historyLogs

    private val _contextMemory = MutableStateFlow<List<MemoryEntity>>(emptyList())
    val contextMemory: StateFlow<List<MemoryEntity>> = _contextMemory

    // Real-time voice states collected from service
    private val _zoyaState = MutableStateFlow(ZoyaState.IDLE)
    val zoyaState: StateFlow<ZoyaState> = _zoyaState

    private val _statusText = MutableStateFlow("Speak \"Zoya\" or tap orb to start")
    val statusText: StateFlow<String> = _statusText

    // Settings parameters
    private val _wakeWordEnabled = MutableStateFlow(true)
    val wakeWordEnabled: StateFlow<Boolean> = _wakeWordEnabled

    private val _speakingSpeed = MutableStateFlow(1.0f)
    val speakingSpeed: StateFlow<Float> = _speakingSpeed

    private val _personalityIntensity = MutableStateFlow(0.8f)
    val personalityIntensity: StateFlow<Float> = _personalityIntensity

    // Permissions list we require
    val requiredPermissions = arrayOf(
        android.Manifest.permission.RECORD_AUDIO,
        android.Manifest.permission.READ_CONTACTS,
        android.Manifest.permission.CALL_PHONE
    ).plus(
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            arrayOf(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyArray()
        }
    )

    private val _allPermissionsGranted = MutableStateFlow(false)
    val allPermissionsGranted: StateFlow<Boolean> = _allPermissionsGranted

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.d(tag, "Foreground service connected!")
            val binder = service as BackgroundAudioService.LocalBinder
            val srv = binder.getService()
            zoyaService = srv
            _isServiceBound.value = true

            // Start collecting live flows from service
            viewModelScope.launch {
                srv.liveSessionManager.state.collectLatest { state ->
                    _zoyaState.value = state
                }
            }
            viewModelScope.launch {
                srv.liveSessionManager.statusText.collectLatest { text ->
                    _statusText.value = text
                }
            }
            
            // Collect database entities reactively
            viewModelScope.launch {
                srv.repository.pairedDevices.collectLatest { list ->
                    _pairedDevices.value = list
                }
            }
            viewModelScope.launch {
                srv.repository.allHistory.collectLatest { list ->
                    _historyLogs.value = list
                }
            }
            viewModelScope.launch {
                srv.repository.allMemory.collectLatest { list ->
                    _contextMemory.value = list
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(tag, "Foreground service disconnected!")
            zoyaService = null
            _isServiceBound.value = false
        }
    }

    init {
        checkPermissions()
    }

    fun checkPermissions() {
        var granted = true
        for (permission in requiredPermissions) {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                granted = false
                break
            }
        }
        _allPermissionsGranted.value = granted
        if (granted && !isServiceStarted) {
            startAndBindService()
        }
    }

    private fun startAndBindService() {
        isServiceStarted = true
        val intent = Intent(context, BackgroundAudioService::class.java)
        context.startForegroundService(intent)
        context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    fun toggleWakeWord(enabled: Boolean) {
        _wakeWordEnabled.value = enabled
        zoyaService?.liveSessionManager?.setWakeWordEnabled(enabled)
    }

    fun setSpeakingSpeed(speed: Float) {
        _speakingSpeed.value = speed
    }

    fun setPersonalityIntensity(intensity: Float) {
        _personalityIntensity.value = intensity
    }

    fun triggerZoyaOrbTap() {
        val srv = zoyaService ?: return
        when (srv.liveSessionManager.state.value) {
            ZoyaState.IDLE, ZoyaState.ERROR -> {
                srv.liveSessionManager.triggerWakeUp()
            }
            ZoyaState.SPEAKING -> {
                srv.liveSessionManager.stopZoyaSpeaking()
            }
            else -> {
                srv.liveSessionManager.disconnectSession()
            }
        }
    }

    // --- PAIRING OPERATIONS ---

    fun pairNewLaptop(name: String, ip: String, port: Int, pairingCode: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val srv = zoyaService ?: return@launch
            val id = UUID.randomUUID().toString().substring(0, 8)
            val newDevice = DeviceEntity(
                id = id,
                name = name,
                ipAddress = ip,
                port = port,
                pairingCode = pairingCode,
                isMain = _pairedDevices.value.isEmpty() // Set as main if it's the first laptop
            )
            srv.repository.insertOrUpdateDevice(newDevice)
            srv.repository.insertLog("Laptop", "Pair Laptop", "pairNewLaptop", "Paired laptop: $name", "SUCCESS")
        }
    }

    fun removeLaptop(device: DeviceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val srv = zoyaService ?: return@launch
            srv.repository.deleteDevice(device)
            srv.repository.insertLog("Laptop", "Unpair Laptop", "removeLaptop", "Unpaired laptop: ${device.name}", "SUCCESS")
        }
    }

    fun setMainLaptop(device: DeviceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val srv = zoyaService ?: return@launch
            srv.repository.setMainDevice(device.id)
        }
    }

    // --- MEMORY OPERATIONS ---

    fun addMemory(key: String, value: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val srv = zoyaService ?: return@launch
            srv.repository.insertMemory(key, value)
        }
    }

    fun removeMemory(key: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val srv = zoyaService ?: return@launch
            srv.repository.deleteMemory(key)
        }
    }

    fun clearAllMemory() {
        viewModelScope.launch(Dispatchers.IO) {
            val srv = zoyaService ?: return@launch
            srv.repository.clearAllMemory()
        }
    }

    // --- AUDIT HISTORY ---

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            val srv = zoyaService ?: return@launch
            srv.repository.clearHistory()
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            context.unbindService(serviceConnection)
        } catch (e: Exception) {
            // Ignore
        }
    }
}
