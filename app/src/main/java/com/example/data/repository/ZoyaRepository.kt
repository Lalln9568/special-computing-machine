package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.entity.DeviceEntity
import com.example.data.local.entity.HistoryEntity
import com.example.data.local.entity.MemoryEntity
import kotlinx.coroutines.flow.Flow

class ZoyaRepository(private val database: AppDatabase) {

    private val historyDao = database.historyDao()
    private val deviceDao = database.deviceDao()
    private val memoryDao = database.memoryDao()

    // History / Audit Logs
    val allHistory: Flow<List<HistoryEntity>> = historyDao.getAllHistory()

    suspend fun insertLog(device: String, command: String, tool: String, result: String, status: String) {
        val log = HistoryEntity(
            device = device,
            command = command,
            tool = tool,
            result = result,
            status = status
        )
        historyDao.insertLog(log)
    }

    suspend fun clearHistory() {
        historyDao.clearHistory()
    }

    // Devices (Laptops)
    val pairedDevices: Flow<List<DeviceEntity>> = deviceDao.getDevicesFlow()

    suspend fun getDevices(): List<DeviceEntity> = deviceDao.getDevices()

    suspend fun getDeviceById(id: String): DeviceEntity? = deviceDao.getDeviceById(id)

    suspend fun insertOrUpdateDevice(device: DeviceEntity) {
        deviceDao.insertOrUpdateDevice(device)
    }

    suspend fun deleteDevice(device: DeviceEntity) {
        deviceDao.deleteDevice(device)
    }

    suspend fun setMainDevice(mainId: String) {
        deviceDao.setMainDevice(mainId)
    }

    // Memory / Preferences
    val allMemory: Flow<List<MemoryEntity>> = memoryDao.getAllMemoryFlow()

    suspend fun getAllMemoryList(): List<MemoryEntity> = memoryDao.getAllMemory()

    suspend fun getMemoryValue(key: String): String? = memoryDao.getMemoryValue(key)

    suspend fun insertMemory(key: String, value: String) {
        memoryDao.insertMemory(MemoryEntity(key, value))
    }

    suspend fun deleteMemory(key: String) {
        memoryDao.deleteMemory(key)
    }

    suspend fun clearAllMemory() {
        memoryDao.clearAllMemory()
    }
}
