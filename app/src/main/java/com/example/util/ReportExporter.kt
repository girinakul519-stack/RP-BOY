package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.AttendanceRecord
import com.example.data.model.Employee
import com.example.data.model.LongStayAlert
import com.example.data.model.RoutePoint
import java.io.File
import java.io.FileOutputStream

data class ReportExportPayload(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
)

object ReportExporter {

    fun buildReportPayload(
        tabIndex: Int,
        employees: List<Employee>,
        attendance: List<AttendanceRecord>,
        routePoints: List<RoutePoint>,
        longStays: List<LongStayAlert>,
    ): ReportExportPayload {
        val today = LocationUtils.todayDateKey()
        return when (tabIndex) {
            0 -> { // Daily Attendance
                val todayRecords = attendance.filter { it.dateKey == today }
                ReportExportPayload(
                    title = "NAKUL • Daily Attendance Report ($today)",
                    subtitle = "RP BOY ADMIN • Owner: নকুল",
                    headers = listOf("Emp ID", "Name", "Start", "End", "Hours", "Status"),
                    rows = todayRecords.map {
                        listOf(
                            it.employeeId,
                            it.employeeName,
                            it.startTime?.toDate()?.time?.let(LocationUtils::formatTime) ?: "-",
                            it.endTime?.toDate()?.time?.let(LocationUtils::formatTime) ?: "Active",
                            LocationUtils.formatDurationMinutes(it.totalWorkingMinutes),
                            it.status
                        )
                    }
                )
            }
            1 -> { // Weekly Reports
                val cutoff = System.currentTimeMillis() - 7L * 24L * 3600L * 1000L
                val weekly = attendance.filter { (it.startTime?.toDate()?.time ?: 0L) >= cutoff }
                ReportExportPayload(
                    title = "NAKUL • Weekly Attendance Report (Last 7 Days)",
                    subtitle = "RP BOY ADMIN • Owner: নকুল",
                    headers = listOf("Date", "Emp ID", "Name", "Hours", "Start Area", "Status"),
                    rows = weekly.map {
                        listOf(
                            it.dateKey,
                            it.employeeId,
                            it.employeeName,
                            LocationUtils.formatDurationMinutes(it.totalWorkingMinutes),
                            it.startAddress.take(28),
                            it.status
                        )
                    }
                )
            }
            2 -> { // Monthly Reports
                val monthPrefix = today.substring(0, 7)
                val monthly = attendance.filter { it.dateKey.startsWith(monthPrefix) }
                ReportExportPayload(
                    title = "NAKUL • Monthly Report ($monthPrefix)",
                    subtitle = "RP BOY ADMIN • Owner: নকুল",
                    headers = listOf("Date", "Emp ID", "Name", "Hours", "End Area", "Status"),
                    rows = monthly.map {
                        listOf(
                            it.dateKey,
                            it.employeeId,
                            it.employeeName,
                            LocationUtils.formatDurationMinutes(it.totalWorkingMinutes),
                            (it.endAddress ?: it.startAddress).take(28),
                            it.status
                        )
                    }
                )
            }
            3 -> { // Route History
                ReportExportPayload(
                    title = "NAKUL • Route History Log",
                    subtitle = "RP BOY ADMIN • Owner: নকুল",
                    headers = listOf("Date", "Emp ID", "Name", "Lat, Lng", "Accuracy", "Address"),
                    rows = routePoints.takeLast(120).reversed().map {
                        listOf(
                            it.dateKey,
                            it.employeeId,
                            it.employeeName,
                            "%.4f, %.4f".format(it.latitude, it.longitude),
                            "${it.accuracyMeters.toInt()}m",
                            (it.address ?: "-").take(26)
                        )
                    }
                )
            }
            4 -> { // Stop Duration
                ReportExportPayload(
                    title = "NAKUL • Long Stay & Stop Duration Report",
                    subtitle = "RP BOY ADMIN • Owner: নকুল",
                    headers = listOf("Date", "Emp ID", "Name", "Duration", "Address", "Ack"),
                    rows = longStays.map {
                        listOf(
                            it.dateKey,
                            it.employeeId,
                            it.employeeName,
                            "${it.stayDurationMinutes}m",
                            it.address.take(28),
                            if (it.acknowledged) "Yes" else "Pending"
                        )
                    }
                )
            }
            else -> { // Employee Performance
                ReportExportPayload(
                    title = "NAKUL • Employee Performance Report",
                    subtitle = "RP BOY ADMIN • Owner: নকুল",
                    headers = listOf("Emp ID", "Name", "Duties", "Hours", "Stops", "Status"),
                    rows = employees.map { emp ->
                        val empAtt = attendance.filter { it.employeeDocId == emp.id }
                        val mins = empAtt.sumOf { it.totalWorkingMinutes }
                        val stops = longStays.count { it.employeeDocId == emp.id }
                        listOf(
                            emp.employeeId,
                            emp.fullName,
                            empAtt.size.toString(),
                            LocationUtils.formatDurationMinutes(mins),
                            stops.toString(),
                            emp.status
                        )
                    }
                )
            }
        }
    }

    fun exportPdfAndShare(context: Context, payload: ReportExportPayload): Result<Uri> {
        return try {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = "NAKUL_RPBoy_Report_${System.currentTimeMillis()}.pdf"
            val file = File(reportsDir, safeName)

            val doc = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 32f
            val colWidth = (pageWidth - margin * 2) / payload.headers.size.coerceAtLeast(1)

            val headerPaint = Paint().apply {
                color = Color.rgb(217, 30, 42)
                style = Paint.Style.FILL
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply {
                color = Color.rgb(255, 230, 230)
                textSize = 10f
            }
            val colHeaderPaint = Paint().apply {
                color = Color.rgb(30, 36, 43)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rowPaint = Paint().apply {
                color = Color.rgb(40, 40, 40)
                textSize = 9f
            }
            val linePaint = Paint().apply {
                color = Color.rgb(225, 210, 210)
                strokeWidth = 1f
            }

            val rowsPerPage = 28
            val totalPages = if (payload.rows.isEmpty()) 1 else ((payload.rows.size - 1) / rowsPerPage) + 1

            for (pageIndex in 0 until totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 66f, headerPaint)
                canvas.drawText(payload.title, margin, 28f, titlePaint)
                canvas.drawText("${payload.subtitle}  •  Page ${pageIndex + 1}/$totalPages", margin, 48f, subPaint)

                var y = 94f
                payload.headers.forEachIndexed { idx, h ->
                    canvas.drawText(h.take(14), margin + idx * colWidth, y, colHeaderPaint)
                }
                y += 8f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 16f

                val sliceStart = pageIndex * rowsPerPage
                val sliceEnd = minOf(payload.rows.size, sliceStart + rowsPerPage)
                if (payload.rows.isEmpty()) {
                    canvas.drawText("No records available for selected period.", margin, y, rowPaint)
                } else {
                    for (r in sliceStart until sliceEnd) {
                        val row = payload.rows[r]
                        row.forEachIndexed { idx, cell ->
                            canvas.drawText(cell.take(18), margin + idx * colWidth, y, rowPaint)
                        }
                        y += 18f
                        canvas.drawLine(margin, y - 10f, pageWidth - margin, y - 10f, linePaint)
                    }
                }
                doc.finishPage(page)
            }

            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            launchShareIntent(context, uri, "application/pdf", payload.title)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportExcelAndShare(context: Context, payload: ReportExportPayload): Result<Uri> {
        return try {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = "NAKUL_RPBoy_Report_${System.currentTimeMillis()}.xls"
            val file = File(reportsDir, safeName)

            val sb = StringBuilder()
            sb.append("""<?xml version="1.0"?>""").append("\n")
            sb.append("""<?mso-application progid="Excel.Sheet"?>""").append("\n")
            sb.append("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
            sb.append("""<Worksheet ss:Name="RPBoyReport"><Table>""")
            sb.append("<Row><Cell><Data ss:Type=\"String\">${escapeXml(payload.title)}</Data></Cell></Row>")
            sb.append("<Row>")
            payload.headers.forEach { header ->
                sb.append("<Cell><Data ss:Type=\"String\">${escapeXml(header)}</Data></Cell>")
            }
            sb.append("</Row>")
            payload.rows.forEach { row ->
                sb.append("<Row>")
                row.forEach { cell ->
                    sb.append("<Cell><Data ss:Type=\"String\">${escapeXml(cell)}</Data></Cell>")
                }
                sb.append("</Row>")
            }
            sb.append("</Table></Worksheet></Workbook>")

            file.writeText(sb.toString(), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            launchShareIntent(context, uri, "application/vnd.ms-excel", payload.title)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun launchShareIntent(context: Context, uri: Uri, mimeType: String, subject: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun escapeXml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
