package com.example.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "question_bank")
data class QuestionBankEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val questionText: String,
    val questionType: String,
    val subject: String,
    val difficulty: String = "Medium",
    val optionsJson: String? = null,
    val columnAJson: String? = null,
    val columnBJson: String? = null,
    val answerText: String = "",
    val explanation: String? = null,
    val marks: Int = 1,
    val isStarred: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface QuestionBankDao {
    @Query("SELECT * FROM question_bank ORDER BY createdAt DESC")
    fun getAllQuestions(): Flow<List<QuestionBankEntity>>

    @Query("SELECT * FROM question_bank WHERE subject LIKE '%' || :subjectQuery || '%' AND questionType LIKE '%' || :typeQuery || '%' ORDER BY createdAt DESC")
    fun filterQuestions(subjectQuery: String, typeQuery: String): Flow<List<QuestionBankEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestion(question: QuestionBankEntity)

    @Query("DELETE FROM question_bank WHERE id = :id")
    suspend fun deleteQuestion(id: String)

    @Query("SELECT questionText FROM question_bank")
    suspend fun getAllQuestionTexts(): List<String>
}
