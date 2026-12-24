package com.acropin.owner.data.local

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

@Entity(tableName = "easy_setup_state")
data class EasySetupStateEntity(
    @PrimaryKey val id: Int = 1,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val activeTenantSlug: String = ""
)

@Dao
interface EasySetupDao {
    @Query("SELECT * FROM easy_setup_state WHERE id = 1 LIMIT 1")
    fun observeState(): Flow<EasySetupStateEntity?>

    @Query("SELECT * FROM easy_setup_state WHERE id = 1 LIMIT 1")
    suspend fun getState(): EasySetupStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(state: EasySetupStateEntity)
}

@Database(
    entities = [EasySetupStateEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AcropinOwnerDatabase : RoomDatabase() {
    abstract fun easySetupDao(): EasySetupDao

    companion object {
        @Volatile
        private var INSTANCE: AcropinOwnerDatabase? = null

        fun getInstance(context: Context): AcropinOwnerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AcropinOwnerDatabase::class.java,
                    "acropin_owner.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
