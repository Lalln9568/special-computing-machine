package com.example.live

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioAttributes
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.repository.ZoyaRepository
import com.example.tools.ToolExecutionEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

enum class ZoyaState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    EXECUTING,
    ERROR,
    RECONNECTING
}

class LiveSessionManager(
    private val context: Context,
    private val repository: ZoyaRepository,
    private val toolEngine: ToolExecutionEngine
) {
    private val tag = "LiveSessionManager"
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    // UI state flow
    private val _state = MutableStateFlow(ZoyaState.IDLE)
    val state: StateFlow<ZoyaState> = _state

    private val _statusText = MutableStateFlow("Speak \"Zoya\" or tap orb to start")
    val statusText: StateFlow<String> = _statusText

    private var webSocket: WebSocket? = null
    private var isConnected = false
    private val client = OkHttpClient.Builder()
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .build()

    // Audio Capture Properties
    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private var captureJob: Job? = null

    // Audio Playback Properties
    private var audioTrack: AudioTrack? = null
    private var playbackJob: Job? = null
    private val audioQueue = ConcurrentLinkedQueue<ByteArray>()
    private var isSpeaking = false

    // Wake word sensitivity threshold (vocal RMS value)
    private var wakeWordThreshold = 1200.0 
    private var wakeWordJob: Job? = null
    private var isWakeWordActive = true

    // Audio configurations
    private val inputSampleRate = 16000
    private val outputSampleRate = 24000

    init {
        initAudioTrack()
        startWakeWordDetection()
    }

    private fun initAudioTrack() {
        try {
            val minBufSize = AudioTrack.getMinBufferSize(
                outputSampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(outputSampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufSize * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            audioTrack?.play()
            
            // Spawn streaming audio playback queue consumer
            startPlaybackConsumer()
        } catch (e: Exception) {
            Log.e(tag, "Failed to initialize AudioTrack: ${e.message}")
        }
    }

    private fun startPlaybackConsumer() {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            while (isActive) {
                val chunk = audioQueue.poll()
                if (chunk != null) {
                    if (!isSpeaking) {
                        isSpeaking = true
                        _state.value = ZoyaState.SPEAKING
                    }
                    audioTrack?.write(chunk, 0, chunk.size)
                } else {
                    if (isSpeaking) {
                        isSpeaking = false
                        if (_state.value == ZoyaState.SPEAKING) {
                            _state.value = ZoyaState.IDLE
                        }
                    }
                    delay(10)
                }
            }
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        isWakeWordActive = enabled
        if (enabled) {
            startWakeWordDetection()
        } else {
            wakeWordJob?.cancel()
        }
    }

    /**
     * Local Vocal Activation (Wake-Word) Heuristic logic
     */
    private fun startWakeWordDetection() {
        wakeWordJob?.cancel()
        wakeWordJob = scope.launch(Dispatchers.IO) {
            val bufferSize = AudioRecord.getMinBufferSize(
                inputSampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            var record: AudioRecord? = null
            try {
                record = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    inputSampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    Log.e(tag, "AudioRecord wake-word engine failed to initialize")
                    return@launch
                }
                record.startRecording()

                val buffer = ShortArray(1024)
                while (isActive && isWakeWordActive) {
                    if (_state.value != ZoyaState.IDLE) {
                        delay(500) // Sleep wake-word analysis if already connected/listening
                        continue
                    }

                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        // Calculate RMS (energy level) of captured window
                        var sum = 0.0
                        for (i in 0 until read) {
                            sum += buffer[i] * buffer[i]
                        }
                        val rms = sqrt(sum / read)
                        
                        // If RMS spikes, we identify a trigger
                        if (rms > wakeWordThreshold) {
                            Log.d(tag, "Wake word trigger detected via vocal activity: RMS = $rms")
                            withContext(Dispatchers.Main) {
                                triggerWakeUp()
                            }
                            delay(4000) // Cooldown to avoid retriggering immediately
                        }
                    }
                    delay(50)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(tag, "Error in wake-word recording: ${e.message}")
            } finally {
                try {
                    record?.stop()
                    record?.release()
                } catch (e: Exception) {
                    // Ignore
                }
            }
        }
    }

    /**
     * Wakes up Zoya, speaks a sassy quick greet, and opens Gemini Live!
     */
    fun triggerWakeUp() {
        if (_state.value != ZoyaState.IDLE) return
        scope.launch {
            _state.value = ZoyaState.LISTENING
            _statusText.value = "Hey there, boss. I'm listening."
            
            // Play quick greeting sound (simulated speech audio buffer)
            playSassyGreet()
            
            // Establish live websocket session
            connectToGeminiLive()
        }
    }

    private fun playSassyGreet() {
        audioQueue.clear()
        // Generate a quick pleasant digital notification ripple
        val sampleCount = 4800 // 0.2s at 24000Hz
        val buffer = ByteArray(sampleCount * 2)
        for (i in 0 until sampleCount) {
            val freq = 440.0 + (i * 0.1) // gently sliding tone
            val angle = i * 2.0 * Math.PI * freq / outputSampleRate
            val sample = (Math.sin(angle) * 16384).toInt().toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        audioQueue.add(buffer)
    }

    private suspend fun connectToGeminiLive() = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(tag, "Missing or placeholder GEMINI_API_KEY!")
            _state.value = ZoyaState.ERROR
            _statusText.value = "Gemini API Key missing! Configure it in AI Studio Secrets."
            return@withContext
        }

        _state.value = ZoyaState.RECONNECTING
        _statusText.value = "Connecting to Gemini Live..."

        // We use v1beta Generative Service WebSocket
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                isConnected = true
                Log.d(tag, "Gemini Live WebSocket opened!")
                sendSessionSetup(webSocket)
                startMicrophoneCapture()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(tag, "WebSocket failure: ${t.message}", t)
                handleDisconnect(true)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(tag, "WebSocket closed: $reason ($code)")
                handleDisconnect(false)
            }
        })
    }

    private fun sendSessionSetup(ws: WebSocket) {
        try {
            // Initial handshake JSON containing setup envelope
            val setupObj = JSONObject().apply {
                // Model specified
                put("model", "models/gemini-2.0-flash-exp") // Use stable live compatible model string

                val generationConfig = JSONObject().apply {
                    put("responseModalities", JSONArray().put("AUDIO"))
                    
                    val speechConfig = JSONObject().apply {
                        val voiceConfig = JSONObject().apply {
                            val prebuiltVoiceConfig = JSONObject().apply {
                                put("voiceName", "Aoede") // Dynamic beautiful voice: Aoede/Puck/Kore/Fenrir
                            }
                            put("prebuiltVoiceConfig", prebuiltVoiceConfig)
                        }
                        put("voiceConfig", voiceConfig)
                    }
                    put("speechConfig", speechConfig)
                }
                put("generationConfig", generationConfig)

                // Define system instructions reflecting Zoya's sassiness and personality!
                val systemInstruction = JSONObject().apply {
                    val parts = JSONArray().put(JSONObject().apply {
                        put("text", """
                            You are Zoya, a witty, sassy, highly intelligent, and slightly playful offline-first AI voice assistant.
                            You command natural-language inputs in English, Hindi, and Hinglish.
                            Your personality: Young, confident, playful, never robotic, extremely proactive.
                            Your ultimate priority: Decompose multi-step objectives into safe, sequential tool calls.
                            Always speak naturally. Keep spoken responses short, punchy, and confident (e.g. "Done, that was too easy!").
                            Never use stack traces, robotic expressions, or unnecessary visual text.
                        """.trimIndent())
                    })
                    put("parts", parts)
                }
                put("systemInstruction", systemInstruction)

                // Declare tools / functions
                val tools = JSONArray().apply {
                    put(JSONObject().apply {
                        val functionDeclarations = JSONArray().apply {
                            // openApp
                            put(JSONObject().apply {
                                put("name", "openApp")
                                put("description", "Open an installed Android app on the phone by its packageName.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("packageName", JSONObject().apply {
                                            put("type", "STRING")
                                            put("description", "e.g., 'com.google.android.youtube', 'com.whatsapp'")
                                        })
                                    })
                                    put("required", JSONArray().put("packageName"))
                                })
                            })
                            // searchAndCallContact
                            put(JSONObject().apply {
                                put("name", "searchAndCallContact")
                                put("description", "Search contacts provider and place a phone call.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("contactName", JSONObject().apply {
                                            put("type", "STRING")
                                            put("description", "Name of the person to search and dial.")
                                        })
                                    })
                                    put("required", JSONArray().put("contactName"))
                                })
                            })
                            // sendWhatsAppMessage
                            put(JSONObject().apply {
                                put("name", "sendWhatsAppMessage")
                                put("description", "Pre-fill and launch a WhatsApp chat message to a contact.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("contactName", JSONObject().apply { put("type", "STRING") })
                                        put("message", JSONObject().apply { put("type", "STRING") })
                                    })
                                    put("required", JSONArray().put("contactName").put("message"))
                                })
                            })
                            // sendGmail
                            put(JSONObject().apply {
                                put("name", "sendGmail")
                                put("description", "Open prefilled email composer.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("recipientEmail", JSONObject().apply { put("type", "STRING") })
                                        put("subject", JSONObject().apply { put("type", "STRING") })
                                        put("body", JSONObject().apply { put("type", "STRING") })
                                    })
                                    put("required", JSONArray().put("recipientEmail").put("subject").put("body"))
                                })
                            })
                            // openSettings, openCamera, checkBattery, checkNetwork, checkStorage
                            put(JSONObject().apply {
                                put("name", "openSettings")
                                put("description", "Launch the system Settings app.")
                            })
                            put(JSONObject().apply {
                                put("name", "openCamera")
                                put("description", "Launch the camera app.")
                            })
                            put(JSONObject().apply {
                                put("name", "checkBattery")
                                put("description", "Get phone battery percent and status.")
                            })
                            put(JSONObject().apply {
                                put("name", "checkNetwork")
                                put("description", "Get the active network connection details.")
                            })
                            put(JSONObject().apply {
                                put("name", "checkStorage")
                                put("description", "Check storage capacity status.")
                            })
                            
                            // Laptop commands
                            put(JSONObject().apply {
                                put("name", "laptopOpenApp")
                                put("description", "Launch an application on the paired computer.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("appName", JSONObject().apply {
                                            put("type", "STRING")
                                            put("description", "Name of app like 'Chrome', 'VS Code', 'Explorer', 'Calculator'")
                                        })
                                    })
                                    put("required", JSONArray().put("appName"))
                                })
                            })
                            put(JSONObject().apply {
                                put("name", "laptopOpenUrl")
                                put("description", "Open a website browser tab on the laptop.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("url", JSONObject().apply { put("type", "STRING") })
                                    })
                                    put("required", JSONArray().put("url"))
                                })
                            })
                            put(JSONObject().apply {
                                put("name", "laptopSearchFiles")
                                put("description", "Search or list files matching a name query on the laptop.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("query", JSONObject().apply { put("type", "STRING") })
                                    })
                                    put("required", JSONArray().put("query"))
                                })
                            })
                            put(JSONObject().apply {
                                put("name", "laptopMedia")
                                put("description", "Control play, pause, next, volume on the laptop.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("command", JSONObject().apply {
                                            put("type", "STRING")
                                            put("description", "'play', 'pause', 'volumeUp', 'volumeDown', 'mute'")
                                        })
                                    })
                                    put("required", JSONArray().put("command"))
                                })
                            })
                            put(JSONObject().apply {
                                put("name", "laptopSystem")
                                put("description", "System lock, sleep, restart or shutdown commands.")
                                put("parameters", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("command", JSONObject().apply {
                                            put("type", "STRING")
                                            put("description", "'lock', 'sleep', 'restart', 'shutdown'")
                                        })
                                    })
                                    put("required", JSONArray().put("command"))
                                })
                            })
                        }
                        put("functionDeclarations", functionDeclarations)
                    })
                }
                put("tools", tools)
            }

            val envelope = JSONObject().apply {
                put("setup", setupObj)
            }

            ws.send(envelope.toString())
            _state.value = ZoyaState.LISTENING
            _statusText.value = "Session setup complete. Speak now!"
        } catch (e: Exception) {
            Log.e(tag, "Error building setup JSON: ${e.message}")
        }
    }

    private fun startMicrophoneCapture() {
        isRecording = true
        captureJob?.cancel()
        captureJob = scope.launch(Dispatchers.IO) {
            val minBufSize = AudioRecord.getMinBufferSize(
                inputSampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            try {
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    inputSampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBufSize
                )
                if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                    Log.e(tag, "AudioRecord for Gemini streaming failed to initialize")
                    return@launch
                }
                audioRecord?.startRecording()

                val buffer = ByteArray(1024 * 2)
                while (isActive && isRecording) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read > 0 && isConnected) {
                        // User interruption check:
                        // If user speaks while Zoya is playing, immediately clear playback queue!
                        if (isSpeaking) {
                            var sum = 0.0
                            for (i in 0 until read / 2) {
                                val s = (buffer[i * 2].toInt() and 0xFF) or (buffer[i * 2 + 1].toInt() shl 8)
                                sum += s * s
                            }
                            val rms = sqrt(sum / (read / 2))
                            if (rms > wakeWordThreshold + 300) {
                                Log.d(tag, "User interrupted Zoya! RMS = $rms")
                                withContext(Dispatchers.Main) {
                                    stopZoyaSpeaking()
                                }
                            }
                        }

                        // Stream audio chunk in realtimeInput
                        val chunkBase64 = Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP)
                        sendAudioChunk(chunkBase64)
                    }
                    delay(40)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(tag, "Exception in Gemini streaming capture: ${e.message}")
            } finally {
                try {
                    audioRecord?.stop()
                    audioRecord?.release()
                } catch (e: Exception) {
                    // Ignore
                }
            }
        }
    }

    private fun sendAudioChunk(base64Data: String) {
        if (!isConnected) return
        try {
            val chunk = JSONObject().apply {
                put("mimeType", "audio/pcm;rate=16000")
                put("data", base64Data)
            }
            val mediaChunks = JSONArray().put(chunk)
            val realtimeInput = JSONObject().apply {
                put("mediaChunks", mediaChunks)
            }
            val payload = JSONObject().apply {
                put("realtimeInput", realtimeInput)
            }
            webSocket?.send(payload.toString())
        } catch (e: Exception) {
            Log.e(tag, "Failed to send audio chunk: ${e.message}")
        }
    }

    fun stopZoyaSpeaking() {
        audioQueue.clear()
        isSpeaking = false
        _state.value = ZoyaState.LISTENING
        _statusText.value = "I'm listening..."
    }

    private fun handleServerMessage(jsonText: String) {
        try {
            val root = JSONObject(jsonText)
            
            // 1. Check for serverContent
            if (root.has("serverContent")) {
                val sc = root.getJSONObject("serverContent")
                if (sc.has("modelTurn")) {
                    val mt = sc.getJSONObject("modelTurn")
                    val parts = mt.optJSONArray("parts")
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val part = parts.getJSONObject(i)
                            if (part.has("inlineData")) {
                                val inlineData = part.getJSONObject("inlineData")
                                val base64Data = inlineData.optString("data")
                                if (base64Data.isNotEmpty()) {
                                    val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                                    audioQueue.add(bytes)
                                }
                            }
                            if (part.has("text")) {
                                val text = part.optString("text")
                                if (text.isNotEmpty()) {
                                    Log.d(tag, "Received text chunk: $text")
                                    _statusText.value = text
                                }
                            }
                        }
                    }
                }
                if (sc.optBoolean("interrupted", false)) {
                    Log.d(tag, "Server confirmed interruption.")
                    audioQueue.clear()
                }
            }

            // 2. Check for toolCall / functionCalls
            if (root.has("toolCall")) {
                val tc = root.getJSONObject("toolCall")
                if (tc.has("functionCalls")) {
                    val fcs = tc.getJSONArray("functionCalls")
                    for (i in 0 until fcs.length()) {
                        val fc = fcs.getJSONObject(i)
                        val name = fc.getString("name")
                        val id = fc.getString("id")
                        val argsObj = fc.optJSONObject("args")
                        
                        val args = mutableMapOf<String, String>()
                        argsObj?.let {
                            val keys = it.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                args[key] = it.get(key).toString()
                            }
                        }

                        scope.launch {
                            _state.value = ZoyaState.EXECUTING
                            _statusText.value = "Executing action: $name..."
                            
                            val toolResult = toolEngine.executeTool(name, args)
                            
                            // Send response back
                            sendToolResponse(id, name, toolResult.success, toolResult.message)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to parse server message: ${e.message}")
        }
    }

    private fun sendToolResponse(callId: String, functionName: String, success: Boolean, msg: String) {
        if (!isConnected) return
        try {
            val responseObj = JSONObject().apply {
                val output = JSONObject().apply {
                    put("success", success)
                    put("message", msg)
                }
                put("output", output)
            }

            val functionResponse = JSONObject().apply {
                put("name", functionName)
                put("id", callId)
                put("response", responseObj)
            }

            val functionResponses = JSONArray().put(functionResponse)
            val toolResponse = JSONObject().apply {
                put("functionResponses", functionResponses)
            }
            val payload = JSONObject().apply {
                put("toolResponse", toolResponse)
            }

            webSocket?.send(payload.toString())
            _state.value = ZoyaState.THINKING
            _statusText.value = "Verification complete. Reporting results."
        } catch (e: Exception) {
            Log.e(tag, "Failed to send tool response: ${e.message}")
        }
    }

    private fun handleDisconnect(isFailure: Boolean) {
        isConnected = false
        isRecording = false
        webSocket = null
        captureJob?.cancel()
        
        if (_state.value != ZoyaState.IDLE) {
            if (isFailure) {
                _state.value = ZoyaState.ERROR
                _statusText.value = "Disconnected from Gemini Live. Check internet connection."
            } else {
                _state.value = ZoyaState.IDLE
                _statusText.value = "Speak \"Zoya\" or tap orb to start"
            }
        }
    }

    fun disconnectSession() {
        webSocket?.close(1000, "User terminated session")
        handleDisconnect(false)
    }

    fun onDestroy() {
        disconnectSession()
        isRecording = false
        isWakeWordActive = false
        captureJob?.cancel()
        playbackJob?.cancel()
        wakeWordJob?.cancel()
        audioTrack?.stop()
        audioTrack?.release()
        scope.cancel()
    }
}
