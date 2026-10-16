package com.example.data.db

import com.example.data.api.AppMoshi
import com.example.data.model.QuestionPaperData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PaperRepository(private val paperDao: PaperDao) {
    private val adapter = AppMoshi.moshi.adapter(QuestionPaperData::class.java)

    val allPapers: Flow<List<QuestionPaperData>> = paperDao.getAllPapers().map { entities ->
        entities.mapNotNull { entity ->
            try {
                adapter.fromJson(entity.paperJson)
            } catch (e: Exception) {
                null
            }
        }
    }

    suspend fun savePaper(paper: QuestionPaperData) {
        val json = adapter.toJson(paper)
        val entity = SavedPaperEntity(
            id = paper.id,
            title = paper.subjectTitle,
            subject = paper.subjectTitle,
            institution = paper.institutionName,
            totalMarks = paper.totalMarks,
            language = paper.language,
            paperJson = json,
            createdAt = paper.timestamp
        )
        paperDao.insertPaper(entity)
    }

    suspend fun deletePaper(id: String) {
        paperDao.deletePaperById(id)
    }

    suspend fun getPaperById(id: String): QuestionPaperData? {
        val entity = paperDao.getPaperById(id) ?: return null
        return try {
            adapter.fromJson(entity.paperJson)
        } catch (e: Exception) {
            null
        }
    }
}
