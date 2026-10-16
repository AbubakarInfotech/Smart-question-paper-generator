package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.ExportCopyType
import com.example.data.model.QuestionPaperData
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in points
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN = 36f // 0.5 inch margin
    private const val HEADER_TOP = 36f
    private const val FOOTER_BOTTOM_MARGIN = 36f

    fun generatePdf(
        context: Context,
        paper: QuestionPaperData,
        copyType: ExportCopyType = ExportCopyType.TEACHER
    ): File {
        val pdfDocument = PdfDocument()

        val isUrdu = paper.language.equals("Urdu", ignoreCase = true) ||
                paper.language.contains("اردو", ignoreCase = true)

        // Load proper Typeface
        val urduTypeface: Typeface? = if (isUrdu) {
            try {
                ResourcesCompat.getFont(context, R.font.noto_nastaliq_urdu)
                    ?: ResourcesCompat.getFont(context, R.font.noto_naskh_arabic)
            } catch (e: Exception) {
                null
            }
        } else null

        val normalTypeface = urduTypeface ?: Typeface.DEFAULT
        val boldTypeface = urduTypeface ?: Typeface.DEFAULT_BOLD

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas

        val textPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = if (isUrdu) 11f else 10f
            typeface = normalTypeface
            isAntiAlias = true
        }

        val boldPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = if (isUrdu) 11f else 10.5f
            typeface = boldTypeface
            isAntiAlias = true
        }

        val titlePaint = TextPaint().apply {
            color = Color.rgb(30, 58, 138) // Deep Academic Blue
            textSize = if (isUrdu) 16f else 15f
            typeface = boldTypeface
            isAntiAlias = true
        }

        val subTitlePaint = TextPaint().apply {
            color = Color.rgb(30, 41, 59) // Slate
            textSize = if (isUrdu) 12f else 11.5f
            typeface = boldTypeface
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        val sectionHeaderPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }

        val printableWidth = (PAGE_WIDTH - (MARGIN * 2)).toInt()
        var currentY = HEADER_TOP

        // Helper to load optional school logo
        val logoBitmap: Bitmap? = paper.headerCustomization.schoolLogoUri?.let { uriStr ->
            try {
                val uri = Uri.parse(uriStr)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } catch (e: Exception) {
                null
            }
        }

        // Helper to check if new page is needed
        fun ensureSpace(requiredHeight: Float) {
            val bottomLimit = PAGE_HEIGHT - FOOTER_BOTTOM_MARGIN - 20f
            if (currentY + requiredHeight > bottomLimit) {
                pdfDocument.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                currentY = HEADER_TOP
            }
        }

        // Draw text with StaticLayout for shaping and RTL
        fun drawStaticText(
            text: String,
            paint: TextPaint,
            isBold: Boolean = false,
            alignOpposite: Boolean = isUrdu,
            width: Int = printableWidth,
            startX: Float = MARGIN
        ): Float {
            val alignment = if (alignOpposite) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            val staticLayout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                    .setAlignment(alignment)
                    .setLineSpacing(2f, 1.15f)
                    .setIncludePad(false)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                StaticLayout(text, paint, width, alignment, 1.15f, 2f, false)
            }

            ensureSpace(staticLayout.height.toFloat() + 4f)

            canvas.save()
            canvas.translate(startX, currentY)
            staticLayout.draw(canvas)
            canvas.restore()

            val consumed = staticLayout.height.toFloat()
            currentY += consumed
            return consumed
        }

        // DRAW HEADER (Only for Student and Teacher copies, or brief header for Answer Key Only)
        if (copyType != ExportCopyType.ANSWER_KEY_ONLY) {
            // Optional School Logo
            if (logoBitmap != null) {
                try {
                    val maxLogoDim = 48f
                    val scale = minOf(maxLogoDim / logoBitmap.width, maxLogoDim / logoBitmap.height)
                    val scaledW = logoBitmap.width * scale
                    val scaledH = logoBitmap.height * scale
                    val logoX = if (isUrdu) (PAGE_WIDTH - MARGIN - scaledW) else MARGIN
                    val srcRect = android.graphics.Rect(0, 0, logoBitmap.width, logoBitmap.height)
                    val dstRect = android.graphics.RectF(logoX, currentY, logoX + scaledW, currentY + scaledH)
                    canvas.drawBitmap(logoBitmap, srcRect, dstRect, null)
                    currentY += (scaledH + 8f)
                } catch (e: Exception) {
                    // Ignore logo drawing error
                }
            }

            // Institution Name
            drawStaticText(
                paper.institutionName.uppercase(),
                titlePaint,
                isBold = true,
                alignOpposite = isUrdu
            )
            currentY += 4f

            // Subject Title
            drawStaticText(
                paper.subjectTitle,
                subTitlePaint,
                isBold = true,
                alignOpposite = isUrdu
            )
            currentY += 4f

            // Meta banner: Time Allowed & Total Marks
            val timeLabel = if (isUrdu) "وقت: ${paper.timeAllowed}" else "Time Allowed: ${paper.timeAllowed}"
            val marksLabel = if (isUrdu) "کل نمبر: ${paper.totalMarks}" else "Total Marks: ${paper.totalMarks}"
            val copyLabel = when (copyType) {
                ExportCopyType.STUDENT -> if (isUrdu) "(طلبہ کا پرچہ)" else "[Student Copy]"
                ExportCopyType.TEACHER -> if (isUrdu) "(اساتذہ کا پرچہ مع حل)" else "[Teacher Copy]"
                ExportCopyType.ANSWER_KEY_ONLY -> "[Answer Key]"
            }

            val metaText = "$timeLabel   •   $marksLabel   •   $copyLabel"
            drawStaticText(metaText, boldPaint, isBold = true, alignOpposite = isUrdu)
            currentY += 6f

            // Candidate Information Box / Line (B3)
            val candLine = paper.headerCustomization.candidateInfoLine
            if (candLine.isNotBlank()) {
                canvas.drawRect(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + 24f, Paint().apply {
                    color = Color.rgb(248, 250, 252)
                    style = Paint.Style.FILL
                })
                canvas.drawRect(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + 24f, Paint().apply {
                    color = Color.rgb(226, 232, 240)
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                })
                val infoPaint = TextPaint(boldPaint).apply { textSize = if (isUrdu) 9.5f else 8.5f; color = Color.rgb(71, 85, 105) }
                canvas.save()
                canvas.translate(MARGIN + 6f, currentY + 5f)
                val infoLayout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    StaticLayout.Builder.obtain(candLine, 0, candLine.length, infoPaint, printableWidth - 12)
                        .setAlignment(if (isUrdu) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
                        .build()
                } else {
                    @Suppress("DEPRECATION")
                    StaticLayout(candLine, infoPaint, printableWidth - 12, if (isUrdu) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL, 1.0f, 0f, false)
                }
                infoLayout.draw(canvas)
                canvas.restore()
                currentY += 28f
            }

            // Divider line
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
            currentY += 12f

            // General Instructions
            if (paper.instructions.isNotEmpty()) {
                val instHeader = if (isUrdu) "عمومی ہدایات:" else "General Instructions:"
                drawStaticText(instHeader, boldPaint, isBold = true, alignOpposite = isUrdu)
                currentY += 4f

                paper.instructions.forEach { inst ->
                    val bullet = if (isUrdu) "$inst •" else "• $inst"
                    drawStaticText(bullet, textPaint, alignOpposite = isUrdu)
                    currentY += 2f
                }
                currentY += 10f
            }

            // EXAM SECTIONS
            paper.sections.forEach { section ->
                ensureSpace(40f)

                // Section Title Banner
                val sectionBannerHeight = 22f
                canvas.drawRect(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + sectionBannerHeight, sectionHeaderPaint)

                val secTitle = section.sectionTitle
                val secMarks = if (isUrdu) "[${section.totalSectionMarks} نمبر]" else "[${section.totalSectionMarks} Marks]"

                if (isUrdu) {
                    canvas.drawText(secMarks, MARGIN + 6f, currentY + 15f, boldPaint)
                    canvas.drawText(secTitle, PAGE_WIDTH - MARGIN - boldPaint.measureText(secTitle) - 6f, currentY + 15f, boldPaint)
                } else {
                    canvas.drawText(secTitle, MARGIN + 6f, currentY + 15f, boldPaint)
                    canvas.drawText(secMarks, PAGE_WIDTH - MARGIN - boldPaint.measureText(secMarks) - 6f, currentY + 15f, boldPaint)
                }
                currentY += (sectionBannerHeight + 6f)

                if (section.instructions.isNotBlank()) {
                    val noteText = if (isUrdu) "نوٹ: ${section.instructions}" else "Note: ${section.instructions}"
                    val notePaint = TextPaint(textPaint).apply { color = Color.DKGRAY }
                    drawStaticText(noteText, notePaint, alignOpposite = isUrdu)
                    currentY += 4f
                }

                if (!section.wordBank.isNullOrEmpty()) {
                    val wbHeader = if (isUrdu) "الفاظ کی فہرست: " else "Word Bank: [ "
                    val wbTail = if (isUrdu) "" else " ]"
                    val wbBody = section.wordBank.joinToString(if (isUrdu) " ، " else ", ")
                    val wbText = "$wbHeader$wbBody$wbTail"
                    val wbPaint = TextPaint(boldPaint).apply { color = Color.rgb(180, 83, 9) }
                    drawStaticText(wbText, wbPaint, alignOpposite = isUrdu)
                    currentY += 6f
                }

                // Render questions
                section.questions.forEach { q ->
                    val qNumPrefix = if (isUrdu) "سوال ${q.number}۔ " else "Q${q.number}. "
                    val qMarksSuffix = if (isUrdu) " [${q.marks} نمبر]" else " [${q.marks} Marks]"
                    val qFullText = if (isUrdu) "$qMarksSuffix $qNumPrefix${q.questionText}" else "$qNumPrefix${q.questionText}$qMarksSuffix"

                    drawStaticText(qFullText, boldPaint, isBold = true, alignOpposite = isUrdu)
                    currentY += 4f

                    // MCQs (4 options)
                    if (!q.options.isNullOrEmpty()) {
                        q.options.forEach { opt ->
                            val indent = 16f
                            drawStaticText(
                                opt,
                                textPaint,
                                alignOpposite = isUrdu,
                                width = (printableWidth - indent).toInt(),
                                startX = if (isUrdu) MARGIN else (MARGIN + indent)
                            )
                            currentY += 2f
                        }
                        currentY += 4f
                    }

                    // Match Columns Table
                    if (!q.columnA.isNullOrEmpty() && !q.columnB.isNullOrEmpty()) {
                        ensureSpace(50f)
                        val colWidth = printableWidth / 2f
                        val leftColX = MARGIN
                        val rightColX = MARGIN + colWidth

                        val headerLeft = if (isUrdu) "کالم ب" else "Column A"
                        val headerRight = if (isUrdu) "کالم الف" else "Column B"

                        canvas.drawText(headerLeft, leftColX + 8f, currentY + 12f, boldPaint)
                        canvas.drawText(headerRight, rightColX + 8f, currentY + 12f, boldPaint)
                        currentY += 18f

                        val maxRows = maxOf(q.columnA.size, q.columnB.size)
                        for (r in 0 until maxRows) {
                            val aText = q.columnA.getOrNull(r) ?: ""
                            val bText = q.columnB.getOrNull(r) ?: ""

                            val col1 = if (isUrdu) bText else aText
                            val col2 = if (isUrdu) aText else bText

                            ensureSpace(18f)
                            canvas.drawText(col1, leftColX + 8f, currentY + 12f, textPaint)
                            canvas.drawText(col2, rightColX + 8f, currentY + 12f, textPaint)
                            currentY += 16f
                        }
                        currentY += 6f
                    }

                    currentY += 4f
                }

                currentY += 8f
            }
        }

        // ANSWER KEY RENDERING (Included in Teacher copy or Answer Key Only)
        if (copyType == ExportCopyType.TEACHER || copyType == ExportCopyType.ANSWER_KEY_ONLY) {
            if (copyType == ExportCopyType.TEACHER) {
                // Force page break or spacing for answer key section
                ensureSpace(120f)
            } else {
                // Header for Answer Key Only
                drawStaticText(
                    paper.institutionName.uppercase(),
                    titlePaint,
                    isBold = true,
                    alignOpposite = isUrdu
                )
                currentY += 4f
                drawStaticText(
                    "${paper.subjectTitle} — OFFICIAL ANSWER KEY",
                    subTitlePaint,
                    isBold = true,
                    alignOpposite = isUrdu
                )
                currentY += 10f
                canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
                currentY += 12f
            }

            val akTitle = if (isUrdu) "جوابات اور حل (Answer Key & Solutions)" else "ANSWER KEY & SOLUTIONS"
            drawStaticText(akTitle, titlePaint, isBold = true, alignOpposite = isUrdu)
            currentY += 10f

            paper.answerKey.forEach { akSec ->
                ensureSpace(30f)
                val secTitle = akSec.sectionTitle
                drawStaticText(secTitle, boldPaint, isBold = true, alignOpposite = isUrdu)
                currentY += 4f

                akSec.items.forEach { item ->
                    val qPref = if (isUrdu) "سوال ${item.questionNumber}: " else "Q${item.questionNumber}: "
                    val solText = "$qPref${item.answerText}"
                    drawStaticText(solText, boldPaint, isBold = true, alignOpposite = isUrdu)
                    currentY += 2f

                    if (!item.explanation.isNullOrBlank()) {
                        val expPref = if (isUrdu) "وضاحت: " else "Explanation: "
                        val expPaint = TextPaint(textPaint).apply { color = Color.rgb(71, 85, 105) }
                        drawStaticText("$expPref${item.explanation}", expPaint, alignOpposite = isUrdu)
                        currentY += 2f
                    }
                }
                currentY += 6f
            }
        }

        pdfDocument.finishPage(page)

        // Save file to cache
        val outputDir = File(context.cacheDir, "question_papers").apply { mkdirs() }
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val suffix = when (copyType) {
            ExportCopyType.STUDENT -> "Student"
            ExportCopyType.TEACHER -> "Teacher"
            ExportCopyType.ANSWER_KEY_ONLY -> "AnswerKey"
        }
        val safeSubject = paper.subjectTitle.replace("[^a-zA-Z0-9.-]".toRegex(), "_").take(25)
        val file = File(outputDir, "Paper_${safeSubject}_${suffix}_$timeStamp.pdf")

        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return file
    }

    fun openOrSharePdf(context: Context, file: File, isShare: Boolean = false) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(if (isShare) Intent.ACTION_SEND else Intent.ACTION_VIEW).apply {
            if (isShare) {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
            } else {
                setDataAndType(uri, "application/pdf")
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserTitle = if (isShare) "Share Exam Paper" else "Open Exam Paper"
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printPdf(context: Context, file: File) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val printAdapter = object : android.print.PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val pdi = android.print.PrintDocumentInfo.Builder(file.name)
                    .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(pdi, true)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: android.os.ParcelFileDescriptor?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Destination is null")
                    return
                }
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print("ExamPaper_${file.name}", printAdapter, PrintAttributes.Builder().build())
    }
}
