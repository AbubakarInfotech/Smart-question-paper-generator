package com.example.utils

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ExtractedSource(
    val fileName: String,
    val text: String,
    val inlineDataMimeType: String? = null,
    val inlineDataBase64: String? = null,
    val isTrimmed: Boolean = false,
    val originalCharCount: Int = 0,
    val isImageOrScanned: Boolean = false,
    val previewText: String = ""
)

object FileExtractor {

    private const val MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024L // 10 MB
    const val MAX_TEXT_CHAR_LIMIT = 40_000

    fun extractFromFile(context: Context, uri: Uri): ExtractedSource {
        val contentResolver = context.contentResolver
        val fileName = getFileName(context, uri) ?: "document"
        val mimeType = contentResolver.getType(uri) ?: getMimeFromExtension(fileName)

        // 1. Check file size
        val fileSize = getFileSize(context, uri)
        if (fileSize > MAX_FILE_SIZE_BYTES) {
            throw IllegalArgumentException("File size (${fileSize / (1024 * 1024)} MB) exceeds the maximum allowed 10 MB limit.")
        }

        // 2. Route based on file type
        return when {
            isImageMime(mimeType, fileName) -> {
                extractImage(context, uri, fileName, mimeType)
            }
            isPdf(mimeType, fileName) -> {
                extractPdf(context, uri, fileName)
            }
            isDocx(mimeType, fileName) -> {
                extractDocx(context, uri, fileName)
            }
            else -> {
                // Default: Plain text or markdown
                extractPlainText(context, uri, fileName)
            }
        }
    }

    private fun extractPlainText(context: Context, uri: Uri, fileName: String): ExtractedSource {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open input stream for $fileName")

        val rawText = inputStream.use { it.bufferedReader(Charsets.UTF_8).readText() }
        val (finalText, isTrimmed) = enforceLengthLimit(rawText)
        val preview = generatePreview(finalText)

        return ExtractedSource(
            fileName = fileName,
            text = finalText,
            isTrimmed = isTrimmed,
            originalCharCount = rawText.length,
            previewText = preview
        )
    }

    private fun extractPdf(context: Context, uri: Uri, fileName: String): ExtractedSource {
        PDFBoxResourceLoader.init(context.applicationContext)
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open PDF stream for $fileName")

        val rawExtracted = try {
            inputStream.use { stream ->
                PDDocument.load(stream).use { document ->
                    val stripper = PDFTextStripper()
                    stripper.getText(document).trim()
                }
            }
        } catch (e: Exception) {
            ""
        }

        // Check if scanned PDF (nearly empty text)
        if (rawExtracted.length < 50) {
            // Read PDF bytes and pass as inline_data for Gemini multimodal OCR
            val pdfBytes = readUriBytes(context, uri)
            val base64Data = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
            return ExtractedSource(
                fileName = fileName,
                text = "Scanned PDF document with visual text content. Please perform optical recognition and extract the study material.",
                inlineDataMimeType = "application/pdf",
                inlineDataBase64 = base64Data,
                isImageOrScanned = true,
                originalCharCount = 0,
                previewText = "[Scanned PDF detected - Gemini OCR will extract text directly from document images]"
            )
        }

        val (finalText, isTrimmed) = enforceLengthLimit(rawExtracted)
        val preview = generatePreview(finalText)

        return ExtractedSource(
            fileName = fileName,
            text = finalText,
            isTrimmed = isTrimmed,
            originalCharCount = rawExtracted.length,
            previewText = preview
        )
    }

    private fun extractDocx(context: Context, uri: Uri, fileName: String): ExtractedSource {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open DOCX stream for $fileName")

        val extractedText = inputStream.use { stream ->
            parseDocxStream(stream)
        }

        val (finalText, isTrimmed) = enforceLengthLimit(extractedText)
        val preview = generatePreview(finalText)

        return ExtractedSource(
            fileName = fileName,
            text = finalText,
            isTrimmed = isTrimmed,
            originalCharCount = extractedText.length,
            previewText = preview
        )
    }

    fun parseDocxStream(inputStream: InputStream): String {
        val zip = ZipInputStream(inputStream)
        var docXmlContent = ""

        var entry = zip.nextEntry
        while (entry != null) {
            if (entry.name == "word/document.xml") {
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                var len: Int
                while (zip.read(buffer).also { len = it } != -1) {
                    out.write(buffer, 0, len)
                }
                docXmlContent = out.toString("UTF-8")
                break
            }
            entry = zip.nextEntry
        }
        zip.close()

        if (docXmlContent.isBlank()) {
            return ""
        }

        return try {
            val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = true
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(java.io.ByteArrayInputStream(docXmlContent.toByteArray(Charsets.UTF_8)))

            val stringBuilder = StringBuilder()
            val paragraphs = doc.getElementsByTagNameNS("*", "p")
            val pCount = paragraphs.length

            if (pCount > 0) {
                for (i in 0 until pCount) {
                    val p = paragraphs.item(i) as? org.w3c.dom.Element ?: continue
                    val textNodes = p.getElementsByTagNameNS("*", "t")
                    for (j in 0 until textNodes.length) {
                        stringBuilder.append(textNodes.item(j).textContent)
                    }
                    stringBuilder.append("\n")
                }
            } else {
                // Fallback if no namespace
                val allTextNodes = doc.getElementsByTagName("w:t")
                for (k in 0 until allTextNodes.length) {
                    stringBuilder.append(allTextNodes.item(k).textContent)
                }
            }

            stringBuilder.toString().trim()
        } catch (e: Exception) {
            // Regex fallback if DOM parse fails
            val regex = Regex("<w:t[^>]*>(.*?)</w:t>")
            regex.findAll(docXmlContent).joinToString(" ") { it.groupValues[1] }
        }
    }

    private fun extractImage(context: Context, uri: Uri, fileName: String, mimeType: String): ExtractedSource {
        val imageBytes = readUriBytes(context, uri)
        val base64Data = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
        val actualMime = if (mimeType.startsWith("image/")) mimeType else "image/jpeg"

        return ExtractedSource(
            fileName = fileName,
            text = "Image containing study material/notes. Please perform optical recognition and extract the study questions and material.",
            inlineDataMimeType = actualMime,
            inlineDataBase64 = base64Data,
            isImageOrScanned = true,
            originalCharCount = 0,
            previewText = "[Image note detected - Gemini OCR will extract questions and study notes from image]"
        )
    }

    private fun readUriBytes(context: Context, uri: Uri): ByteArray {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot read file stream")
        return inputStream.use { it.readBytes() }
    }

    private fun enforceLengthLimit(text: String): Pair<String, Boolean> {
        return if (text.length > MAX_TEXT_CHAR_LIMIT) {
            Pair(text.substring(0, MAX_TEXT_CHAR_LIMIT), true)
        } else {
            Pair(text, false)
        }
    }

    private fun generatePreview(text: String): String {
        val trimmed = text.trim()
        return if (trimmed.length > 500) {
            trimmed.substring(0, 500) + "..."
        } else {
            trimmed
        }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) result = cursor.getString(index)
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) result = result?.substring(cut + 1)
        }
        return result
    }

    private fun getFileSize(context: Context, uri: Uri): Long {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex != -1) return cursor.getLong(sizeIndex)
                }
            }
        }
        return 0L
    }

    private fun isPdf(mimeType: String, fileName: String): Boolean {
        return mimeType == "application/pdf" || fileName.endsWith(".pdf", ignoreCase = true)
    }

    private fun isDocx(mimeType: String, fileName: String): Boolean {
        return mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
                fileName.endsWith(".docx", ignoreCase = true)
    }

    private fun isImageMime(mimeType: String, fileName: String): Boolean {
        return mimeType.startsWith("image/") ||
                fileName.endsWith(".jpg", ignoreCase = true) ||
                fileName.endsWith(".jpeg", ignoreCase = true) ||
                fileName.endsWith(".png", ignoreCase = true) ||
                fileName.endsWith(".webp", ignoreCase = true)
    }

    private fun getMimeFromExtension(fileName: String): String {
        return when {
            fileName.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            fileName.endsWith(".docx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            fileName.endsWith(".txt", ignoreCase = true) -> "text/plain"
            fileName.endsWith(".md", ignoreCase = true) -> "text/markdown"
            fileName.endsWith(".jpg", ignoreCase = true) || fileName.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
            fileName.endsWith(".png", ignoreCase = true) -> "image/png"
            fileName.endsWith(".webp", ignoreCase = true) -> "image/webp"
            else -> "text/plain"
        }
    }
}
