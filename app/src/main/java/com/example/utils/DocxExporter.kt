package com.example.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.ExportCopyType
import com.example.data.model.QuestionPaperData
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxExporter {

    fun generateDocx(
        context: Context,
        paper: QuestionPaperData,
        copyType: ExportCopyType = ExportCopyType.TEACHER
    ): File {
        val outputDir = File(context.cacheDir, "question_papers").apply { mkdirs() }
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val suffix = when (copyType) {
            ExportCopyType.STUDENT -> "Student"
            ExportCopyType.TEACHER -> "Teacher"
            ExportCopyType.ANSWER_KEY_ONLY -> "AnswerKey"
        }
        val safeSubject = paper.subjectTitle.replace("[^a-zA-Z0-9.-]".toRegex(), "_").take(25)
        val file = File(outputDir, "Paper_${safeSubject}_${suffix}_$timeStamp.docx")

        val documentXml = buildDocumentXml(paper, copyType)
        val contentTypesXml = buildContentTypesXml()
        val relsXml = buildRelsXml()
        val docRelsXml = buildDocRelsXml()

        FileOutputStream(file).use { fos ->
            ZipOutputStream(fos).use { zos ->
                // [Content_Types].xml
                zos.putNextEntry(ZipEntry("[Content_Types].xml"))
                zos.write(contentTypesXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // _rels/.rels
                zos.putNextEntry(ZipEntry("_rels/.rels"))
                zos.write(relsXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // word/_rels/document.xml.rels
                zos.putNextEntry(ZipEntry("word/_rels/document.xml.rels"))
                zos.write(docRelsXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // word/document.xml
                zos.putNextEntry(ZipEntry("word/document.xml"))
                zos.write(documentXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }

        return file
    }

    private fun escapeXml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun buildDocumentXml(paper: QuestionPaperData, copyType: ExportCopyType): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
        sb.append("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">\n")
        sb.append("<w:body>\n")

        val isUrdu = paper.language.equals("Urdu", ignoreCase = true) || paper.language.contains("اردو", ignoreCase = true)

        if (copyType != ExportCopyType.ANSWER_KEY_ONLY) {
            // Header: Institution Name
            sb.append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr>")
            sb.append("<w:r><w:rPr><w:b/><w:sz w:val=\"36\"/><w:color w:val=\"1E3A8A\"/></w:rPr>")
            sb.append("<w:t>${escapeXml(paper.institutionName.uppercase())}</w:t></w:r></w:p>\n")

            // Subject Title
            sb.append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr>")
            sb.append("<w:r><w:rPr><w:b/><w:sz w:val=\"28\"/></w:rPr>")
            sb.append("<w:t>${escapeXml(paper.subjectTitle)}</w:t></w:r></w:p>\n")

            // Meta line: Time & Total Marks
            sb.append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr>")
            sb.append("<w:r><w:rPr><w:i/><w:sz w:val=\"22\"/><w:color w:val=\"475569\"/></w:rPr>")
            sb.append("<w:t>Time Allowed: ${escapeXml(paper.timeAllowed)}   |   Total Marks: ${paper.totalMarks}   |   Language: ${escapeXml(paper.language)}</w:t></w:r></w:p>\n")

            // Candidate Information Box Line
            val candLine = paper.headerCustomization.candidateInfoLine
            if (candLine.isNotBlank()) {
                sb.append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr>")
                sb.append("<w:r><w:rPr><w:sz w:val=\"20\"/></w:rPr>")
                sb.append("<w:t>${escapeXml(candLine)}</w:t></w:r></w:p>\n")
            }

            // Divider line
            sb.append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr>")
            sb.append("<w:r><w:rPr><w:color w:val=\"94A3B8\"/></w:rPr>")
            sb.append("<w:t>____________________________________________________________________</w:t></w:r></w:p>\n")

            // General Instructions
            if (paper.instructions.isNotEmpty()) {
                sb.append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"22\"/></w:rPr>")
                sb.append("<w:t>General Instructions:</w:t></w:r></w:p>\n")
                paper.instructions.forEach { inst ->
                    sb.append("<w:p><w:pPr><w:ind w:left=\"360\"/></w:pPr>")
                    sb.append("<w:r><w:t>• ${escapeXml(inst)}</w:t></w:r></w:p>\n")
                }
            }

            // Sections
            paper.sections.forEach { section ->
                sb.append("<w:p><w:pPr><w:spacing w:before=\"240\"/></w:pPr>")
                sb.append("<w:r><w:rPr><w:b/><w:sz w:val=\"24\"/><w:color w:val=\"1E3A8A\"/></w:rPr>")
                sb.append("<w:t>${escapeXml(section.sectionTitle)}  [${section.totalSectionMarks} Marks]</w:t></w:r></w:p>\n")

                if (section.instructions.isNotBlank()) {
                    sb.append("<w:p><w:r><w:rPr><w:i/><w:sz w:val=\"20\"/><w:color w:val=\"475569\"/></w:rPr>")
                    sb.append("<w:t>Note: ${escapeXml(section.instructions)}</w:t></w:r></w:p>\n")
                }

                if (!section.wordBank.isNullOrEmpty()) {
                    sb.append("<w:p><w:r><w:rPr><w:b/><w:color w:val=\"B45309\"/></w:rPr>")
                    sb.append("<w:t>Word Bank: [ ${escapeXml(section.wordBank.joinToString(", "))} ]</w:t></w:r></w:p>\n")
                }

                section.questions.forEach { q ->
                    sb.append("<w:p><w:pPr><w:spacing w:before=\"120\"/></w:pPr>")
                    sb.append("<w:r><w:rPr><w:b/></w:rPr>")
                    sb.append("<w:t>Q${q.number}. ${escapeXml(q.questionText)}</w:t></w:r>")
                    sb.append("<w:r><w:rPr><w:b/><w:color w:val=\"64748B\"/></w:rPr>")
                    sb.append("<w:t>  [${q.marks} Marks]</w:t></w:r></w:p>\n")

                    if (!q.options.isNullOrEmpty()) {
                        q.options.forEach { opt ->
                            sb.append("<w:p><w:pPr><w:ind w:left=\"400\"/></w:pPr>")
                            sb.append("<w:r><w:t>${escapeXml(opt)}</w:t></w:r></w:p>\n")
                        }
                    }

                    if (!q.columnA.isNullOrEmpty() && !q.columnB.isNullOrEmpty()) {
                        sb.append("<w:p><w:pPr><w:ind w:left=\"400\"/></w:pPr>")
                        sb.append("<w:r><w:rPr><w:b/></w:rPr><w:t>Column A                   | Column B</w:t></w:r></w:p>\n")
                        val maxRows = maxOf(q.columnA.size, q.columnB.size)
                        for (r in 0 until maxRows) {
                            val a = q.columnA.getOrNull(r) ?: ""
                            val b = q.columnB.getOrNull(r) ?: ""
                            sb.append("<w:p><w:pPr><w:ind w:left=\"400\"/></w:pPr>")
                            sb.append("<w:r><w:t>${escapeXml(a)}  |  ${escapeXml(b)}</w:t></w:r></w:p>\n")
                        }
                    }
                }
            }
        }

        // Answer Key
        if (copyType == ExportCopyType.TEACHER || copyType == ExportCopyType.ANSWER_KEY_ONLY) {
            sb.append("<w:p><w:pPr><w:spacing w:before=\"400\"/><w:jc w:val=\"center\"/></w:pPr>")
            sb.append("<w:r><w:rPr><w:b/><w:sz w:val=\"28\"/><w:color w:val=\"1E3A8A\"/></w:rPr>")
            sb.append("<w:t>ANSWER KEY &amp; SOLUTIONS</w:t></w:r></w:p>\n")

            if (copyType == ExportCopyType.ANSWER_KEY_ONLY) {
                sb.append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr>")
                sb.append("<w:r><w:rPr><w:sz w:val=\"22\"/></w:rPr>")
                sb.append("<w:t>${escapeXml(paper.institutionName)} — ${escapeXml(paper.subjectTitle)}</w:t></w:r></w:p>\n")
            }

            paper.answerKey.forEach { akSec ->
                sb.append("<w:p><w:pPr><w:spacing w:before=\"200\"/></w:pPr>")
                sb.append("<w:r><w:rPr><w:b/><w:sz w:val=\"24\"/><w:color w:val=\"1E3A8A\"/></w:rPr>")
                sb.append("<w:t>${escapeXml(akSec.sectionTitle)}</w:t></w:r></w:p>\n")

                akSec.items.forEach { item ->
                    sb.append("<w:p><w:pPr><w:ind w:left=\"280\"/></w:pPr>")
                    sb.append("<w:r><w:rPr><w:b/></w:rPr><w:t>Q${item.questionNumber}: </w:t></w:r>")
                    sb.append("<w:r><w:t>${escapeXml(item.answerText)}</w:t></w:r>")
                    if (!item.explanation.isNullOrBlank()) {
                        sb.append("<w:r><w:rPr><w:i/><w:color w:val=\"475569\"/></w:rPr>")
                        sb.append("<w:t> (Note: ${escapeXml(item.explanation)})</w:t></w:r>")
                    }
                    sb.append("</w:p>\n")
                }
            }
        }

        // Footer note
        val footer = paper.headerCustomization.footerText
        if (footer.isNotBlank()) {
            sb.append("<w:p><w:pPr><w:spacing w:before=\"400\"/><w:jc w:val=\"center\"/></w:pPr>")
            sb.append("<w:r><w:rPr><w:sz w:val=\"18\"/><w:color w:val=\"94A3B8\"/></w:rPr>")
            sb.append("<w:t>${escapeXml(footer)}</w:t></w:r></w:p>\n")
        }

        sb.append("</w:body>\n")
        sb.append("</w:document>\n")
        return sb.toString()
    }

    private fun buildContentTypesXml(): String {
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                <Default Extension="xml" ContentType="application/xml"/>
                <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
            </Types>
        """.trimIndent()
    }

    private fun buildRelsXml(): String {
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()
    }

    private fun buildDocRelsXml(): String {
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            </Relationships>
        """.trimIndent()
    }

    fun openOrShareDocx(context: Context, file: File, isShare: Boolean = false) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(if (isShare) Intent.ACTION_SEND else Intent.ACTION_VIEW).apply {
            if (isShare) {
                type = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
            } else {
                setDataAndType(uri, "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserTitle = if (isShare) "Share Exam DOCX" else "Open Exam DOCX"
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
