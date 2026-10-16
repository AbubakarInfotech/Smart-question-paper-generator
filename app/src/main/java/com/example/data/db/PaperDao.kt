package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PaperDao {
    @Query("SELECT * FROM saved_papers ORDER BY createdAt DESC")
    fun getAllPapers(): Flow<List<SavedPaperEntity>>

    @Query("SELECT * FROM saved_papers WHERE id = :id LIMIT 1")
    suspend fun getPaperById(id: String): SavedPaperEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaper(paper: SavedPaperEntity)

    @Query("DELETE FROM saved_papers WHERE id = :id")
    suspend fun deletePaperById(id: String)
}
