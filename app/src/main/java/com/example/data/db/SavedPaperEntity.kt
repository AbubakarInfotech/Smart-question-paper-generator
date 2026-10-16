package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_papers")
data class SavedPaperEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subject: String,
    val institution: String,
    val totalMarks: Int,
    val language: String,
    val paperJson: String,
    val createdAt: Long = System.currentTimeMillis()
)
