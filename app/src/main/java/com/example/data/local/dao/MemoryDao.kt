package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.MemoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM context_memory")
    fun getAllMemoryFlow(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM context_memory")
    suspend fun getAllMemory(): List<MemoryEntity>

    @Query("SELECT value FROM context_memory WHERE `key` = :key")
    suspend fun getMemoryValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity)

    @Query("DELETE FROM context_memory WHERE `key` = :key")
    suspend fun deleteMemory(key: String)

    @Query("DELETE FROM context_memory")
    suspend fun clearAllMemory()
}
