package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
import com.example.model.AccountTransfer
import com.example.model.ClubAccount
import com.example.model.ClubConfig
import com.example.model.ClubMember
import com.example.model.ContributionRecord
import com.example.model.DonationRecord
import com.example.model.ExpenseRecord
import com.example.model.HumanitarianCase
import com.example.model.IncomeEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReportTable(
    val title: String,
    val subtitle: String,
    val columns: List<String>,
    val rows: List<List<String>>,
    val summaryLines: List<Pair<String, String>>
)

object ExportManager {
    private const val A4_WIDTH_PT = 595
    private const val A4_HEIGHT_PT = 842

    private fun exportsDir(context: Context): File {
        return File(context.cacheDir, "exports").apply { mkdirs() }
    }

    fun buildCsvFile(context: Context, fileNamePrefix: String, table: ReportTable): Result<File> {
        return try {
            val file = File(exportsDir(context), "${fileNamePrefix}_${timestampSlug()}.csv")
            val sb = StringBuilder()
            // UTF-8 BOM for seamless Excel compatibility
            sb.append('\uFEFF')
            sb.append(escapeCsv(table.title)).append("\n")
            sb.append(escapeCsv(table.subtitle)).append("\n\n")
            sb.append(table.columns.joinToString(",") { escapeCsv(it) }).append("\n")
            table.rows.forEach { row ->
                sb.append(row.joinToString(",") { escapeCsv(it) }).append("\n")
            }
            if (table.summaryLines.isNotEmpty()) {
                sb.append("\n")
                table.summaryLines.forEach { (k, v) ->
                    sb.append(escapeCsv(k)).append(",").append(escapeCsv(v)).append("\n")
                }
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildA4PdfFile(context: Context, fileNamePrefix: String, table: ReportTable): Result<File> {
        return try {
            val file = File(exportsDir(context), "${fileNamePrefix}_${timestampSlug()}.pdf")
            val document = PdfDocument()

            val headerPaint = Paint().apply {
                color = Color.rgb(8, 59, 116)
                style = Paint.Style.FILL
            }
            val emeraldPaint = Paint().apply {
                color = Color.rgb(5, 150, 105)
                style = Paint.Style.FILL
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subWhitePaint = Paint().apply {
                color = Color.rgb(219, 234, 254)
                textSize = 9.5f
            }
            val sectionPaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 8.5f
            }
            val boldBodyPaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val linePaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }
            val zebraPaint = Paint().apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }

            val margin = 36f
            val contentWidth = A4_WIDTH_PT - margin * 2
            val colCount = table.columns.size.coerceAtLeast(1)
            val colWidth = contentWidth / colCount

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas

            fun drawHeader(c: Canvas, isContinuation: Boolean) {
                c.drawRect(0f, 0f, A4_WIDTH_PT.toFloat(), 66f, headerPaint)
                c.drawRect(0f, 66f, A4_WIDTH_PT.toFloat(), 70f, emeraldPaint)
                c.drawText("MANIKPUR UNITED CLUB & PROBASHI SANGHA (MUCP)", margin, 28f, titlePaint)
                c.drawText(
                    "${table.title}${if (isContinuation) " (Cont.)" else ""}  •  ${table.subtitle}",
                    margin,
                    48f,
                    subWhitePaint
                )
            }

            drawHeader(canvas, false)
            var y = 92f

            // Table Header
            fun drawTableHeader(c: Canvas, startY: Float): Float {
                c.drawRect(margin, startY, margin + contentWidth, startY + 20f, zebraPaint)
                table.columns.forEachIndexed { idx, col ->
                    val x = margin + idx * colWidth + 4f
                    c.drawText(col.take(22), x, startY + 13f, boldBodyPaint)
                }
                c.drawLine(margin, startY + 20f, margin + contentWidth, startY + 20f, linePaint)
                return startY + 24f
            }

            y = drawTableHeader(canvas, y)

            table.rows.forEachIndexed { index, row ->
                if (y > A4_HEIGHT_PT - 110f) {
                    canvas.drawFooter(pageNumber, margin, subWhitePaint)
                    document.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
                    page = document.startPage(pageInfo)
                    canvas = page.canvas
                    drawHeader(canvas, true)
                    y = drawTableHeader(canvas, 92f)
                }
                if (index % 2 == 1) {
                    canvas.drawRect(margin, y - 10f, margin + contentWidth, y + 6f, zebraPaint)
                }
                row.forEachIndexed { colIdx, cell ->
                    val x = margin + colIdx * colWidth + 4f
                    canvas.drawText(cell.take(24), x, y, bodyPaint)
                }
                canvas.drawLine(margin, y + 6f, margin + contentWidth, y + 6f, linePaint)
                y += 18f
            }

            if (y > A4_HEIGHT_PT - 130f) {
                canvas.drawFooter(pageNumber, margin, subWhitePaint)
                document.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                drawHeader(canvas, true)
                y = 92f
            }

            y += 14f
            if (table.summaryLines.isNotEmpty()) {
                canvas.drawText("Summary", margin, y, sectionPaint)
                y += 16f
                table.summaryLines.forEach { (k, v) ->
                    canvas.drawText(k, margin, y, boldBodyPaint)
                    canvas.drawText(v, margin + 220f, y, boldBodyPaint)
                    y += 16f
                }
            }

            y += 26f
            canvas.drawLine(margin, y, margin + 150f, y, linePaint)
            canvas.drawLine(margin + 200f, y, margin + 350f, y, linePaint)
            canvas.drawText("Finance Secretary", margin, y + 12f, bodyPaint)
            canvas.drawText("President / General Secretary", margin + 200f, y + 12f, bodyPaint)
            canvas.drawFooter(pageNumber, margin, bodyPaint)

            document.finishPage(page)
            FileOutputStream(file).use { out -> document.writeTo(out) }
            document.close()
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun Canvas.drawFooter(pageNumber: Int, margin: Float, paint: Paint) {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        drawText(
            "Generated by MUCP Financial Suite on $stamp  •  Page $pageNumber",
            margin,
            A4_HEIGHT_PT - 24f,
            paint
        )
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun buildBackupJsonFile(
        context: Context,
        config: ClubConfig,
        members: List<ClubMember>,
        accounts: List<ClubAccount>,
        contributions: List<ContributionRecord>,
        donations: List<DonationRecord>,
        incomes: List<IncomeEntry>,
        expenses: List<ExpenseRecord>,
        humanitarian: List<HumanitarianCase>,
        transfers: List<AccountTransfer>
    ): Result<File> {
        return try {
            val root = JSONObject().apply {
                put("backupVersion", 1)
                put("clubName", config.clubName)
                put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
                put("members", JSONArray().apply {
                    members.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("memberCode", m.memberCode)
                            put("fullName", m.fullName)
                            put("membershipType", m.membershipType)
                            put("status", m.status)
                            put("village", m.village)
                            put("country", m.country)
                            put("joiningDate", m.joiningDate)
                        })
                    }
                })
                put("accounts", JSONArray().apply {
                    accounts.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id)
                            put("name", a.name)
                            put("accountType", a.accountType)
                            put("openingBalance", a.openingBalance)
                            put("currentBalance", a.currentBalance)
                        })
                    }
                })
                put("contributionsCount", contributions.size)
                put("donationsCount", donations.size)
                put("incomesCount", incomes.size)
                put("expensesCount", expenses.size)
                put("humanitarianCount", humanitarian.size)
                put("transfersCount", transfers.size)
            }
            val file = File(exportsDir(context), "MUCP_Backup_${timestampSlug()}.json")
            file.writeText(root.toString(2), Charsets.UTF_8)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\n", " ").replace("\r", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    private fun timestampSlug(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
}
