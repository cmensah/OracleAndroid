package app.oracle.observatoire.data.local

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
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val payloadJson: String,
    val sortOrder: Int
)

@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val id: String,
    val payloadJson: String
)

@Entity(tableName = "predictions")
data class PredictionEntity(
    @PrimaryKey val id: String,
    val payloadJson: String
)

@Dao
interface OracleDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM sources")
    fun observeSources(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM predictions")
    fun observePredictions(): Flow<List<PredictionEntity>>

    @Query("SELECT id FROM predictions")
    suspend fun getAllPredictionIds(): List<String>

    @Query("SELECT COUNT(*) FROM predictions")
    suspend fun getPredictionCount(): Int

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM sources")
    suspend fun clearSources()

    @Query("DELETE FROM predictions")
    suspend fun clearPredictions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSources(items: List<SourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPredictions(items: List<PredictionEntity>)

    @Transaction
    suspend fun replaceAllContent(
        categories: List<CategoryEntity>,
        sources: List<SourceEntity>,
        predictions: List<PredictionEntity>
    ) {
        clearCategories()
        clearSources()
        clearPredictions()
        insertCategories(categories)
        insertSources(sources)
        insertPredictions(predictions)
    }
}

@Database(
    entities = [CategoryEntity::class, SourceEntity::class, PredictionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class OracleDatabase : RoomDatabase() {
    abstract fun oracleDao(): OracleDao

    companion object {
        @Volatile
        private var INSTANCE: OracleDatabase? = null

        fun getInstance(context: Context): OracleDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OracleDatabase::class.java,
                    "oracle_observatoire.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
