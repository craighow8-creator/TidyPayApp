package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Native Android PdfDocument renderer + zero-permission PrintManager / FileProvider / SAF exporter
 * for TidyPay Weekly Fridge Chore Charts and Monthly Allowance Statements.
 */
object TidyPayPdfExporter {

    private const val PAGE_WIDTH = 595 // A4 portrait width in PostScript points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 portrait height in PostScript points (72 dpi)
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2f
    private const val FOOTER_Y = PAGE_HEIGHT - 24f
    private const val MAX_BODY_Y = PAGE_HEIGHT - 54f

    private val COLOR_NAVY = Color.rgb(17, 35, 64)
    private val COLOR_COBALT = Color.rgb(37, 99, 235)
    private val COLOR_EMERALD = Color.rgb(16, 138, 92)
    private val COLOR_CORAL = Color.rgb(198, 56, 56)
    private val COLOR_TEXT_PRIMARY = Color.rgb(24, 34, 48)
    private val COLOR_TEXT_MUTED = Color.rgb(98, 112, 132)
    private val COLOR_SURFACE_SUBTLE = Color.rgb(244, 247, 252)
    private val COLOR_SURFACE_ALT = Color.rgb(249, 251, 255)
    private val COLOR_BORDER = Color.rgb(214, 222, 234)
    private val COLOR_PILL_BG = Color.rgb(232, 240, 254)

    private val WEEK_COLUMNS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    internal interface PdfPageSink {
        fun beginPage(pageNumber: Int, width: Int, height: Int): Canvas
        fun endPage()
    }

    fun renderChoreChartPdfBytes(model: PrintableChoreChartModel): ByteArray {
        val doc = PdfDocument()
        try {
            var currentPage: PdfDocument.Page? = null
            renderChoreChartToSink(
                model = model,
                sink = object : PdfPageSink {
                    override fun beginPage(pageNumber: Int, width: Int, height: Int): Canvas {
                        val page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create())
                        currentPage = page
                        return page.canvas
                    }

                    override fun endPage() {
                        currentPage?.let { doc.finishPage(it) }
                        currentPage = null
                    }
                }
            )
            return ByteArrayOutputStream().use { out ->
                doc.writeTo(out)
                out.toByteArray()
            }
        } finally {
            doc.close()
        }
    }

    internal fun renderChoreChartToSink(model: PrintableChoreChartModel, sink: PdfPageSink): Int {
        var pageNumber = 0
        val sections = model.childCharts
        if (sections.isEmpty()) {
            pageNumber = 1
            val canvas = sink.beginPage(pageNumber, PAGE_WIDTH, PAGE_HEIGHT)
            drawBanner(
                canvas = canvas,
                title = "${model.familyName} — Weekly Chore Chart",
                subtitle = model.weekRangeLabel,
                rightTag = "Fridge Checklist"
            )
            drawEmptyNotice(canvas, 136f, "No child profiles found. Add a child in TidyPay to generate their weekly chore chart.")
            drawFooter(canvas, model.generatedDateLabel, pageNumber)
            sink.endPage()
            return pageNumber
        }

        sections.forEach { child ->
            pageNumber += 1
            var canvas = sink.beginPage(pageNumber, PAGE_WIDTH, PAGE_HEIGHT)
            var y = drawBanner(
                canvas = canvas,
                title = "${child.childName}'s Weekly Chore Chart",
                subtitle = "${model.familyName} · ${model.weekRangeLabel}",
                rightTag = child.ageModeLabel
            )

            // Goal & cap info strip
            y = drawInfoStrip(
                canvas = canvas,
                y = y + 10f,
                leftLabel = "Savings Goal: ${child.currentSavingsGoalLabel}",
                rightLabel = "Weekly Cap: ${child.weeklyCapLabel}"
            )

            fun ensureSpace(needed: Float) {
                if (y + needed > MAX_BODY_Y) {
                    drawFooter(canvas, model.generatedDateLabel, pageNumber)
                    sink.endPage()
                    pageNumber += 1
                    canvas = sink.beginPage(pageNumber, PAGE_WIDTH, PAGE_HEIGHT)
                    y = drawCompactHeader(canvas, "${child.childName}'s Weekly Chore Chart (cont.)", model.weekRangeLabel)
                }
            }

            // Daily Habits Mon-Sun Check-off Grid
            y += 14f
            ensureSpace(70f)
            y = drawSectionTitle(canvas, y, "${com.example.TidyTerms.TERM_DAILY_STANDARDS} (Tick off each day)")
            y = drawHabitsGridHeader(canvas, y + 6f)

            if (child.dailyStandards.isEmpty()) {
                y = drawTableEmptyRow(canvas, y, "No ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} configured yet.")
            } else {
                child.dailyStandards.forEachIndexed { idx, habit ->
                    ensureSpace(32f)
                    y = drawHabitGridRow(canvas, y, habit, striped = idx % 2 == 1)
                }
            }

            // Extra Paid Chores
            y += 18f
            ensureSpace(70f)
            y = drawSectionTitle(canvas, y, "Extra Paid Chores")
            y = drawChoresHeader(canvas, y + 6f)

            if (child.assignedChores.isEmpty()) {
                y = drawTableEmptyRow(canvas, y, "No extra chores assigned yet.")
            } else {
                child.assignedChores.forEachIndexed { idx, chore ->
                    ensureSpace(32f)
                    y = drawChoreRow(canvas, y, chore, striped = idx % 2 == 1)
                }
            }

            // Parent Sign-Off Box
            y += 20f
            ensureSpace(64f)
            drawSignOffBox(canvas, y, model.currencySymbol)

            drawFooter(canvas, model.generatedDateLabel, pageNumber)
            sink.endPage()
        }
        return pageNumber
    }

    fun renderMonthlyStatementPdfBytes(model: MonthlyStatementModel): ByteArray {
        val doc = PdfDocument()
        try {
            var currentPage: PdfDocument.Page? = null
            renderMonthlyStatementToSink(
                model = model,
                sink = object : PdfPageSink {
                    override fun beginPage(pageNumber: Int, width: Int, height: Int): Canvas {
                        val page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create())
                        currentPage = page
                        return page.canvas
                    }

                    override fun endPage() {
                        currentPage?.let { doc.finishPage(it) }
                        currentPage = null
                    }
                }
            )
            return ByteArrayOutputStream().use { out ->
                doc.writeTo(out)
                out.toByteArray()
            }
        } finally {
            doc.close()
        }
    }

    internal fun renderMonthlyStatementToSink(model: MonthlyStatementModel, sink: PdfPageSink): Int {
        var pageNumber = 0
        val sections = model.childStatements
        if (sections.isEmpty()) {
            pageNumber = 1
            val canvas = sink.beginPage(pageNumber, PAGE_WIDTH, PAGE_HEIGHT)
            drawBanner(
                canvas = canvas,
                title = "${model.familyName} — Monthly Statement",
                subtitle = model.monthLabel,
                rightTag = "Allowance Ledger"
            )
            drawEmptyNotice(canvas, 136f, "No child profiles available for this statement.")
            drawFooter(canvas, model.generatedDateLabel, pageNumber)
            sink.endPage()
            return pageNumber
        }

        sections.forEach { child ->
            pageNumber += 1
            var canvas = sink.beginPage(pageNumber, PAGE_WIDTH, PAGE_HEIGHT)
            var y = drawBanner(
                canvas = canvas,
                title = "${child.childName} — Monthly Statement",
                subtitle = "${model.familyName} · ${model.monthLabel}",
                rightTag = "Allowance Ledger"
            )

            fun ensureSpace(needed: Float) {
                if (y + needed > MAX_BODY_Y) {
                    drawFooter(canvas, model.generatedDateLabel, pageNumber)
                    sink.endPage()
                    pageNumber += 1
                    canvas = sink.beginPage(pageNumber, PAGE_WIDTH, PAGE_HEIGHT)
                    y = drawCompactHeader(canvas, "${child.childName} — ${model.monthLabel} Statement (cont.)", model.familyName)
                }
            }

            // 4 KPI Summary Tiles
            y = drawStatementKpiRow(canvas, y + 12f, child, model.currencySymbol)

            // Breakdown strip
            y = drawInfoStrip(
                canvas = canvas,
                y = y + 10f,
                leftLabel = "Habits: ${formatCurrencyPence(child.habitsEarnedPence, model.currencySymbol)}  ·  Chores: ${formatCurrencyPence(child.choresEarnedPence, model.currencySymbol)}  ·  Bonuses: ${formatCurrencyPence(child.bonusesAndInterestPence, model.currencySymbol)}",
                rightLabel = "Give Jar: ${formatCurrencyPence(child.giveJarPence, model.currencySymbol)} · Screen: ${ScreenTimeBankEngine.formatMinutesLabel(child.screenTimeBankMinutes)}"
            )

            // Ledger Table
            y += 16f
            ensureSpace(64f)
            y = drawSectionTitle(canvas, y, "Activity Ledger (${child.transactions.size} entries)")
            y = drawLedgerHeader(canvas, y + 6f)

            if (child.transactions.isEmpty()) {
                y = drawTableEmptyRow(canvas, y, "No transactions recorded in ${model.monthLabel}.")
            } else {
                child.transactions.forEachIndexed { idx, row ->
                    ensureSpace(26f)
                    y = drawLedgerRow(canvas, y, row, striped = idx % 2 == 1)
                }
            }

            drawFooter(canvas, model.generatedDateLabel, pageNumber)
            sink.endPage()
        }
        return pageNumber
    }

    // --- NATIVE ANDROID PRINT, SAVE (SAF), AND SHARE (FILEPROVIDER) ---

    fun printPdfBytes(
        activity: Activity,
        jobName: String,
        pdfBytes: ByteArray
    ): Result<Unit> = runCatching {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("System Print Service is unavailable on this device.")
        val safeName = jobName.trim().ifBlank { "TidyPay Document" }
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$safeName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }
                try {
                    val fd = destination?.fileDescriptor
                        ?: throw IllegalStateException("Missing print output descriptor.")
                    FileOutputStream(fd).use { out ->
                        out.write(pdfBytes)
                        out.flush()
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage ?: "Failed to write PDF for printing.")
                }
            }
        }
        printManager.print(safeName, adapter, PrintAttributes.Builder().build())
    }

    fun writePdfBytesToUri(
        context: Context,
        uri: Uri,
        pdfBytes: ByteArray
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(pdfBytes)
            out.flush()
        } ?: throw IllegalStateException("Could not open destination file for writing.")
    }

    fun sharePdfBytes(
        context: Context,
        fileName: String,
        shareTitle: String,
        pdfBytes: ByteArray
    ): Result<Unit> = runCatching {
        val safeFileName = fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Keep export cache tidy (prune old temporary PDFs beyond 8 files)
        exportDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(7)
            ?.forEach { runCatching { it.delete() } }

        val target = File(exportDir, safeFileName)
        if (!target.canonicalPath.startsWith(exportDir.canonicalPath + File.separator)) {
            throw SecurityException("Invalid PDF export path.")
        }
        FileOutputStream(target).use { out ->
            out.write(pdfBytes)
            out.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, shareTitle).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    // --- CANVAS DRAWING PRIMITIVES ---

    private fun drawBanner(canvas: Canvas, title: String, subtitle: String, rightTag: String): Float {
        val rect = RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, MARGIN + 68f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY }
        canvas.drawRoundRect(rect, 12f, 12f, bgPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(198, 214, 238)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(ellipsize(title, titlePaint, CONTENT_WIDTH - 115f), MARGIN + 16f, MARGIN + 29f, titlePaint)
        canvas.drawText(ellipsize(subtitle, subPaint, CONTENT_WIDTH - 115f), MARGIN + 16f, MARGIN + 50f, subPaint)

        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tagW = tagPaint.measureText(rightTag) + 18f
        val pillRect = RectF(PAGE_WIDTH - MARGIN - tagW - 14f, MARGIN + 22f, PAGE_WIDTH - MARGIN - 14f, MARGIN + 44f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_COBALT }
        canvas.drawRoundRect(pillRect, 11f, 11f, pillPaint)
        canvas.drawText(rightTag, pillRect.left + 9f, pillRect.top + 14.5f, tagPaint)

        return rect.bottom
    }

    private fun drawCompactHeader(canvas: Canvas, title: String, subtitle: String): Float {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9.5f
        }
        canvas.drawText(title, MARGIN, MARGIN + 12f, titlePaint)
        canvas.drawText(subtitle, MARGIN, MARGIN + 26f, subPaint)
        val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 1f }
        canvas.drawLine(MARGIN, MARGIN + 34f, PAGE_WIDTH - MARGIN, MARGIN + 34f, linePaint)
        return MARGIN + 40f
    }

    private fun drawInfoStrip(canvas: Canvas, y: Float, leftLabel: String, rightLabel: String): Float {
        val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_SUBTLE }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        canvas.drawRoundRect(rect, 8f, 8f, bg)
        canvas.drawRoundRect(rect, 8f, 8f, border)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_COBALT
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(ellipsize(leftLabel, paint, CONTENT_WIDTH * 0.62f), rect.left + 10f, rect.top + 16.5f, paint)
        canvas.drawText(ellipsize(rightLabel, rightPaint, CONTENT_WIDTH * 0.35f), rect.right - 10f, rect.top + 16.5f, rightPaint)
        return rect.bottom
    }

    private fun drawSectionTitle(canvas: Canvas, y: Float, title: String): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(title, MARGIN, y + 12f, paint)
        return y + 16f
    }

    private fun drawHabitsGridHeader(canvas: Canvas, y: Float): Float {
        val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f)
        canvas.drawRect(rect, Paint().apply { color = COLOR_PILL_BG })
        val hdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Habit", MARGIN + 8f, y + 14.5f, hdr)
        canvas.drawText("Value", MARGIN + 220f, y + 14.5f, hdr)

        val dayStartX = MARGIN + 275f
        val dayStep = (CONTENT_WIDTH - 275f) / 7f
        val centerHdr = Paint(hdr).apply { textAlign = Paint.Align.CENTER }
        WEEK_COLUMNS.forEachIndexed { idx, day ->
            canvas.drawText(day, dayStartX + idx * dayStep + dayStep / 2f, y + 14.5f, centerHdr)
        }
        return rect.bottom
    }

    private fun drawHabitGridRow(canvas: Canvas, y: Float, habit: PrintableHabitRow, striped: Boolean): Float {
        val rowH = 28f
        val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH)
        if (striped) {
            canvas.drawRect(rect, Paint().apply { color = COLOR_SURFACE_ALT })
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 7.8f
        }
        val meta = buildString {
            append(habit.periodLabel)
            if (habit.schoolOnly) append(" · School days")
        }
        canvas.drawText(ellipsize(habit.title, titlePaint, 206f), MARGIN + 8f, y + 12f, titlePaint)
        canvas.drawText(ellipsize(meta, subPaint, 206f), MARGIN + 8f, y + 22.5f, subPaint)

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(habit.rewardLabel, MARGIN + 220f, y + 17f, valPaint)

        // 7 printable square check-off boxes (Mon..Sun)
        val dayStartX = MARGIN + 275f
        val dayStep = (CONTENT_WIDTH - 275f) / 7f
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
        }
        val boxSize = 13f
        for (i in 0 until 7) {
            val cx = dayStartX + i * dayStep + dayStep / 2f
            val cy = y + rowH / 2f
            canvas.drawRoundRect(
                RectF(cx - boxSize / 2f, cy - boxSize / 2f, cx + boxSize / 2f, cy + boxSize / 2f),
                2.5f,
                2.5f,
                boxPaint
            )
        }
        canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f })
        return y + rowH
    }

    private fun drawChoresHeader(canvas: Canvas, y: Float): Float {
        val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f)
        canvas.drawRect(rect, Paint().apply { color = COLOR_PILL_BG })
        val hdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Extra Chore", MARGIN + 8f, y + 14.5f, hdr)
        canvas.drawText("Schedule / Turn", MARGIN + 235f, y + 14.5f, hdr)
        canvas.drawText("Reward", MARGIN + 390f, y + 14.5f, hdr)
        val rightHdr = Paint(hdr).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("Done", PAGE_WIDTH - MARGIN - 22f, y + 14.5f, rightHdr)
        return rect.bottom
    }

    private fun drawChoreRow(canvas: Canvas, y: Float, chore: PrintableChoreRow, striped: Boolean): Float {
        val rowH = 26f
        val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH)
        if (striped) canvas.drawRect(rect, Paint().apply { color = COLOR_SURFACE_ALT })

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 8.5f
        }
        val rewardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(ellipsize(chore.title, titlePaint, 220f), MARGIN + 8f, y + 16.5f, titlePaint)
        canvas.drawText(
            ellipsize("${chore.scheduleLabel} · ${chore.rotationHint}", metaPaint, 148f),
            MARGIN + 235f,
            y + 16.5f,
            metaPaint
        )
        val rewardDisplay = if (chore.screenTimeBonusLabel.isNotBlank()) {
            "${chore.rewardLabel} ${chore.screenTimeBonusLabel}"
        } else {
            chore.rewardLabel
        }
        canvas.drawText(ellipsize(rewardDisplay, rewardPaint, 95f), MARGIN + 390f, y + 16.5f, rewardPaint)

        val cx = PAGE_WIDTH - MARGIN - 22f
        val cy = y + rowH / 2f
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
        }
        canvas.drawRoundRect(RectF(cx - 6.5f, cy - 6.5f, cx + 6.5f, cy + 6.5f), 2.5f, 2.5f, boxPaint)
        canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f })
        return y + rowH
    }

    private fun drawSignOffBox(canvas: Canvas, y: Float, currencySymbol: String) {
        val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 48f)
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_SUBTLE })
        canvas.drawRoundRect(
            rect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.9f }
        )
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Parent Check-Off Signature: ___________________________", MARGIN + 14f, y + 29f, labelPaint)
        canvas.drawText("Weekly Total: $currencySymbol ________", PAGE_WIDTH - MARGIN - 145f, y + 29f, labelPaint)
    }

    private fun drawStatementKpiRow(
        canvas: Canvas,
        y: Float,
        child: ChildMonthlyStatementSection,
        currencySymbol: String
    ): Float {
        val gap = 8f
        val cardW = (CONTENT_WIDTH - gap * 3f) / 4f
        val cardH = 54f
        val cards = listOf(
            Triple("Earned This Month", formatCurrencyPence(child.totalEarnedPence, currencySymbol), COLOR_EMERALD),
            Triple("Spent / Redeemed", formatCurrencyPence(child.totalSpentPence, currencySymbol), COLOR_CORAL),
            Triple(com.example.TidyTerms.TERM_AVAILABLE_BALANCE, formatCurrencyPence(child.spendableBalancePence, currencySymbol), COLOR_NAVY),
            Triple("Savings Vault", formatCurrencyPence(child.savingsVaultPence, currencySymbol), COLOR_COBALT)
        )
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_SUBTLE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        cards.forEachIndexed { idx, (label, value, accent) ->
            val left = MARGIN + idx * (cardW + gap)
            val rect = RectF(left, y, left + cardW, y + cardH)
            canvas.drawRoundRect(rect, 9f, 9f, bgPaint)
            canvas.drawRoundRect(rect, 9f, 9f, borderPaint)
            canvas.drawText(label, left + 10f, y + 18f, labelPaint)
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 14.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(value, left + 10f, y + 40f, valPaint)
        }
        return y + cardH
    }

    private fun drawLedgerHeader(canvas: Canvas, y: Float): Float {
        val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f)
        canvas.drawRect(rect, Paint().apply { color = COLOR_PILL_BG })
        val hdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightHdr = Paint(hdr).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Date", MARGIN + 8f, y + 14.5f, hdr)
        canvas.drawText("Description", MARGIN + 72f, y + 14.5f, hdr)
        canvas.drawText("Category", MARGIN + 335f, y + 14.5f, hdr)
        canvas.drawText("Amount", PAGE_WIDTH - MARGIN - 8f, y + 14.5f, rightHdr)
        return rect.bottom
    }

    private fun drawLedgerRow(canvas: Canvas, y: Float, row: PrintableTransactionRow, striped: Boolean): Float {
        val rowH = 23f
        val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH)
        if (striped) canvas.drawRect(rect, Paint().apply { color = COLOR_SURFACE_ALT })

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TEXT_MUTED; textSize = 8.6f }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TEXT_PRIMARY; textSize = 9f }
        val typePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TEXT_MUTED; textSize = 8.4f }
        val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                row.amountPence > 0L -> COLOR_EMERALD
                row.amountPence < 0L -> COLOR_CORAL
                else -> COLOR_TEXT_MUTED
            }
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(row.dateLabel, MARGIN + 8f, y + 15f, datePaint)
        canvas.drawText(ellipsize(row.title, titlePaint, 254f), MARGIN + 72f, y + 15f, titlePaint)
        canvas.drawText(ellipsize(row.typeLabel, typePaint, 110f), MARGIN + 335f, y + 15f, typePaint)
        canvas.drawText(row.signedAmountLabel, PAGE_WIDTH - MARGIN - 8f, y + 15f, amtPaint)

        canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.5f })
        return y + rowH
    }

    private fun drawTableEmptyRow(canvas: Canvas, y: Float, message: String): Float {
        val rowH = 28f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TEXT_MUTED; textSize = 9.2f }
        canvas.drawText(message, MARGIN + 10f, y + 18f, paint)
        canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f })
        return y + rowH
    }

    private fun drawEmptyNotice(canvas: Canvas, y: Float, message: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TEXT_MUTED; textSize = 11f }
        canvas.drawText(message, MARGIN, y, paint)
    }

    private fun drawFooter(canvas: Canvas, generatedDate: String, pageNumber: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TEXT_MUTED; textSize = 8.2f }
        val rightPaint = Paint(paint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Generated by TidyPay · $generatedDate", MARGIN, FOOTER_Y, paint)
        canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN, FOOTER_Y, rightPaint)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end -= 1
        }
        return text.substring(0, end) + "…"
    }
}
