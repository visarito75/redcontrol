package com.victorsr.redcontrol.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {

    @Query("SELECT * FROM devices ORDER BY ip")
    fun observeAll(): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM devices")
    suspend fun getAll(): List<DeviceEntity>

    @Query("SELECT * FROM devices WHERE id = :id")
    suspend fun getById(id: Long): DeviceEntity?

    @Query("SELECT * FROM devices WHERE ip = :ip LIMIT 1")
    suspend fun getByIp(ip: String): DeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(device: DeviceEntity): Long

    @Update
    suspend fun update(device: DeviceEntity)

    @Query("DELETE FROM devices WHERE id = :id")
    suspend fun delete(id: Long)

    @Upsert
    suspend fun upsertSubnet(config: SubnetConfigEntity)

    @Query("SELECT * FROM subnet_config WHERE id = 0")
    fun observeSubnet(): Flow<SubnetConfigEntity?>

    @Query("SELECT * FROM subnet_config WHERE id = 0")
    suspend fun getSubnet(): SubnetConfigEntity?
}
