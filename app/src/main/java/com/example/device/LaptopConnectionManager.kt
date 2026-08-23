package com.example.device

import android.content.Context
import android.util.Log
import com.example.data.local.entity.DeviceEntity
import com.example.data.repository.ZoyaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class LaptopConnectionManager(
    private val context: Context,
    private val repository: ZoyaRepository
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS)
        .build()

    suspend fun executeCommandOnLaptop(commandType: String, targetApp: String = "", param: String = ""): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val devices = repository.getDevices()
        val mainDevice = devices.find { it.isMain } ?: devices.firstOrNull()
        if (mainDevice == null) {
            return@withContext Pair(false, "No paired laptop found. Please add a computer in Zoya settings first.")
        }

        val url = "http://${mainDevice.ipAddress}:${mainDevice.port}/execute"
        val payload = JSONObject().apply {
            put("device_id", mainDevice.id)
            put("pairing_code", mainDevice.pairingCode)
            put("command", commandType)
            put("target", targetApp)
            put("parameter", param)
        }

        val requestBody = payload.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val respBody = response.body?.string() ?: ""
                    val jsonResp = JSONObject(respBody)
                    val success = jsonResp.optBoolean("success", false)
                    val msg = jsonResp.optString("message", "Executed successfully")
                    
                    val battery = jsonResp.optInt("battery", -1)
                    val networkStatus = jsonResp.optString("networkStatus", "Online")
                    val osName = jsonResp.optString("osName", "Unknown")
                    
                    val updatedDevice = mainDevice.copy(
                        battery = if (battery != -1) battery else mainDevice.battery,
                        networkStatus = networkStatus,
                        osName = if (osName != "Unknown") osName else mainDevice.osName,
                        lastSeen = System.currentTimeMillis()
                    )
                    repository.insertOrUpdateDevice(updatedDevice)
                    
                    Pair(success, msg)
                } else {
                    Pair(false, "Laptop returned error code: ${response.code}")
                }
            }
        } catch (e: Exception) {
            Log.e("LaptopConnection", "Failed to reach laptop: ${e.message}")
            Pair(false, "Laptop is offline or unreachable. Please make sure both devices are on the same Wi-Fi network and Zoya Desktop Agent is active at http://${mainDevice.ipAddress}:${mainDevice.port}")
        }
    }
}
