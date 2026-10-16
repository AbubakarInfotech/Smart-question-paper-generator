package com.example

import com.example.utils.FileExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileExtractorTest {

    @Test
    fun testParseDocxStreamExtractsParagraphText() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                <w:body>
                    <w:p>
                        <w:r><w:t>Chapter 1: Quantum Mechanics.</w:t></w:r>
                    </w:p>
                    <w:p>
                        <w:r><w:t>Wave-particle duality is fundamental.</w:t></w:r>
                    </w:p>
                </w:body>
            </w:document>
        """.trimIndent()

        // Create in-memory zip simulating docx
        val byteOut = ByteArrayOutputStream()
        val zipOut = ZipOutputStream(byteOut)
        zipOut.putNextEntry(ZipEntry("word/document.xml"))
        zipOut.write(sampleXml.toByteArray(Charsets.UTF_8))
        zipOut.closeEntry()
        zipOut.close()

        val parsedText = FileExtractor.parseDocxStream(ByteArrayInputStream(byteOut.toByteArray()))

        assertTrue(parsedText.contains("Chapter 1: Quantum Mechanics."))
        assertTrue(parsedText.contains("Wave-particle duality is fundamental."))
    }

    @Test
    fun testMaxTextCharLimitConstant() {
        assertEquals(40_000, FileExtractor.MAX_TEXT_CHAR_LIMIT)
    }
}
