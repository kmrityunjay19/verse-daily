package com.versedaily.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** A saved verse. Stores a text snapshot plus the reference to open it in the reader. */
@Entity(
    tableName = "favorites",
    indices = [Index(value = ["bookId", "chapter", "verse"], unique = true)],
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val translationId: Int,
    val translationShort: String,
    val languageCode: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val reference: String,
    val text: String,
    val createdAt: Long,
)

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity)

    @Delete
    suspend fun delete(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE bookId = :bookId AND chapter = :chapter AND verse = :verse")
    suspend fun deleteByReference(bookId: Int, chapter: Int, verse: Int)
}

@Database(entities = [FavoriteEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "user.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
