package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_progress")
data class PlayerProgressEntity(
    @PrimaryKey val id: Int = 1,
    val usdBalance: Double = 25.0,
    val btcBalance: Double = 0.0,
    val totalBtcMined: Double = 0.0,
    val totalUsdEarned: Double = 0.0,
    val unlockedSlotsMask: Int = 1, // bit 0 = slot 1 unlocked
    val autoExchangeBtc: Boolean = false,
    val lastSavedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "inventory_parts")
data class InventoryPartEntity(
    @PrimaryKey val partId: String,
    val quantity: Int,
)

@Entity(tableName = "owned_rigs")
data class OwnedRigEntity(
    @PrimaryKey val uid: String,
    val displayName: String,
    val isPrebuilt: Boolean,
    val prebuiltId: String?,
    val deskSlotIndex: Int?,
    val isPoweredOn: Boolean,
    val currentTempC: Float,
    val shutdownReasonName: String,
    val osName: String,
    val cpuPartId: String?,
    val motherboardPartId: String?,
    val ramPartId: String?,
    val gpuPartIdsCsv: String,
    val psuPartId: String?,
    val storagePartId: String?,
    val coolerPartId: String?,
    val casePartId: String?,
    val pastePartId: String?,
    val sortOrder: Int = 0,
)

@Dao
interface GameDao {
    @Query("SELECT * FROM player_progress WHERE id = 1")
    fun observeProgress(): Flow<PlayerProgressEntity?>

    @Query("SELECT * FROM player_progress WHERE id = 1")
    suspend fun getProgressOnce(): PlayerProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: PlayerProgressEntity)

    @Query("SELECT * FROM inventory_parts WHERE quantity > 0")
    fun observeInventory(): Flow<List<InventoryPartEntity>>

    @Query("SELECT * FROM inventory_parts")
    suspend fun getInventoryOnce(): List<InventoryPartEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInventoryPart(item: InventoryPartEntity)

    @Query("SELECT * FROM owned_rigs ORDER BY sortOrder ASC")
    fun observeRigs(): Flow<List<OwnedRigEntity>>

    @Query("SELECT * FROM owned_rigs ORDER BY sortOrder ASC")
    suspend fun getRigsOnce(): List<OwnedRigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRig(rig: OwnedRigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRigs(rigs: List<OwnedRigEntity>)

    @Query("DELETE FROM owned_rigs WHERE uid = :uid")
    suspend fun deleteRig(uid: String)
}

@Database(
    entities = [PlayerProgressEntity::class, InventoryPartEntity::class, OwnedRigEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: GameDatabase? = null

        fun getInstance(context: Context): GameDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "crypto_miner_pc_db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
