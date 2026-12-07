package com.registry.mail.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.registry.mail.R
import com.registry.mail.data.Attachment
import com.registry.mail.data.FollowUp
import com.registry.mail.data.Kind
import com.registry.mail.data.Notification
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.Navy
import com.registry.mail.util.Dates
import com.registry.mail.util.Images
import com.registry.mail.util.Labels
import java.io.File
import java.io.OutputStreamWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val NAVY = 0xFF0B1F3A.toInt()
private const val GOLD = 0xFFC9A227.toInt()
private const val INK = 0xFF12203A.toInt()
private const val MUTED = 0xFF6B7A90.toInt()
private const val LINE = 0xFFE2E6EC.toInt()

object Fonts {
    fun regular(ctx: Context): Typeface =
        try {
            ResourcesCompat.getFont(ctx, R.font.cairo_regular) ?: Typeface.SANS_SERIF
        } catch (t: Throwable) {
            Typeface.SANS_SERIF
        }

    fun bold(ctx: Context): Typeface =
        try {
            ResourcesCompat.getFont(ctx, R.font.cairo_bold) ?: Typeface.DEFAULT_BOLD
        } catch (t: Throwable) {
            Typeface.DEFAULT_BOLD
        }
}

object PdfExporter {

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return listOf("")
        val words = text.split(" ")
        val out = mutableListOf<String>()
        var line = ""
        for (w in words) {
            val test = if (line.isEmpty()) w else "$line $w"
            if (paint.measureText(test) <= maxWidth) line = test
            else {
                if (line.isNotEmpty()) out.add(line)
                line = w
            }
        }
        if (line.isNotEmpty()) out.add(line)
        return out.ifEmpty { listOf("") }
    }

    fun notification(
        ctx: Context,
        appName: String,
        n: Notification,
        attachments: List<Attachment>,
        followUps: List<FollowUp>,
        includeImages: Boolean
    ): File {
        val pageW = 595
        val pageH = 842
        val margin = 36f
        val doc = PdfDocument()
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        var canvas = page.canvas

        val regular = Fonts.regular(ctx)
        val bold = Fonts.bold(ctx)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = bold
            textAlign = Paint.Align.RIGHT
        }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFC9D3E0.toInt()
            textSize = 9f
            typeface = regular
            textAlign = Paint.Align.RIGHT
        }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            textSize = 9f
            typeface = regular
            textAlign = Paint.Align.RIGHT
        }
        val value = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 10.5f
            typeface = regular
            textAlign = Paint.Align.RIGHT
        }
        val section = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textSize = 12f
            typeface = bold
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply { color = LINE; strokeWidth = 0.8f }

        fun header() {
            canvas.drawRect(0f, 0f, pageW.toFloat(), 78f, Paint().apply { color = NAVY })
            canvas.drawRect(0f, 78f, pageW.toFloat(), 82f, Paint().apply { color = GOLD })
            canvas.drawText(appName, pageW - margin, 32f, title)
            canvas.drawText("سجل الإشعارات والتكليفات", pageW - margin, 50f, small)
            canvas.drawText("صفحة $pageNo", margin, 70f, Paint(small).apply { textAlign = Paint.Align.LEFT })
        }

        fun newPage() {
            doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            canvas = page.canvas
            header()
        }

        header()
        var y = 112f

        fun ensure(space: Float) {
            if (y + space > pageH - 40f) newPage()
        }

        fun kv(k: String, v: String) {
            if (v.isBlank()) return
            val lines = wrap(v, value, pageW - margin * 2 - 92f)
            ensure(18f + lines.size * 14f)
            canvas.drawText(k, pageW - margin, y, label)
            var yy = y
            lines.forEach { l ->
                canvas.drawText(l, pageW - margin - 92f, yy, value)
                yy += 14f
            }
            y = yy + 4f
        }

        fun heading(t: String) {
            ensure(34f)
            y += 8f
            canvas.drawText(t, pageW - margin, y, section)
            canvas.drawRect(pageW - margin - 40f, y + 5f, pageW - margin, y + 6.5f, Paint().apply { color = GOLD })
            y += 20f
        }

        canvas.drawText(n.title, pageW - margin, y, Paint(section).apply { textSize = 17f })
        y += 22f
        canvas.drawText(
            "${n.number}  ·  ${Labels.status(n.status)}  ·  ${Labels.cat(n.category)}",
            pageW - margin, y, Paint(value).apply { color = MUTED; textSize = 9.5f }
        )
        y += 16f

        heading("بيانات الإشعار")
        kv("رقم الإشعار", n.number)
        kv("التاريخ", Dates.fmtDate(n.dateMillis) + " - " + Dates.fmtTime(n.timeMinutes))
        kv("التاريخ الهجري", Dates.fmtHijri(n.dateMillis))
        kv("الحالة", Labels.status(n.status))
        kv("طريقة الإشعار", Labels.method(n.method))
        kv("تاريخ المتابعة", n.followUpDate?.let { Dates.fmtDate(it) } ?: "")

        heading("بيانات الشخص")
        kv("الاسم", n.personName)
        kv("التصنيف", Labels.cat(n.category))
        kv("الرتبة", n.rankTitle)
        kv("القسم", n.department)
        kv("المسؤول", n.handlerName)

        heading("التفاصيل")
        kv("الموضوع", n.subject)
        val descLines = wrap(n.description.ifBlank { "لا يوجد وصف" }, value, pageW - margin * 2)
        descLines.forEach { l ->
            ensure(16f)
            canvas.drawText(l, pageW - margin, y, value)
            y += 15f
        }
        y += 4f
        if (n.notes.isNotBlank()) {
            kv("ملاحظات", n.notes)
        }

        if (followUps.isNotEmpty()) {
            heading("سجل المتابعة")
            followUps.sortedBy { it.ts }.forEach { f ->
                ensure(40f)
                canvas.drawText(Dates.fmtDateTime(f.ts), pageW - margin, y, label)
                y += 13f
                wrap(f.note.ifBlank { "—" }, value, pageW - margin * 2).forEach { l ->
                    ensure(14f)
                    canvas.drawText(l, pageW - margin, y, value)
                    y += 13f
                }
                if (f.response.isNotBlank()) {
                    wrap("الرد: ${f.response}", Paint(value).apply { color = MUTED }, pageW - margin * 2).forEach { l ->
                        ensure(14f)
                        canvas.drawText(l, pageW - margin, y, Paint(value).apply { color = MUTED })
                        y += 13f
                    }
                }
                y += 6f
            }
        }

        if (includeImages && attachments.any { it.kind == Kind.IMAGE }) {
            heading("المرفقات (${attachments.count { it.kind == Kind.IMAGE }})")
            attachments.filter { it.kind == Kind.IMAGE }.forEachIndexed { i, a ->
                val bmp = Images.loadRotated(a.path, 1400)
                if (bmp == null) {
                    ensure(16f)
                    canvas.drawText("تعذر تحميل الصورة: ${File(a.path).name}", pageW - margin, y, label)
                    y += 16f
                } else {
                    val maxW = pageW - margin * 2
                    val maxH = 320f
                    val ratio = minOf(maxW / bmp.width, maxH / bmp.height)
                    val w = bmp.width * ratio
                    val h = bmp.height * ratio
                    ensure(h + 30f)
                    val left = pageW - margin - w
                    canvas.drawBitmap(
                        bmp,
                        null,
                        RectF(left, y, left + w, y + h),
                        Paint(Paint.FILTER_BITMAP_FLAG)
                    )
                    y += h + 6f
                    if (a.caption.isNotBlank()) {
                        canvas.drawText(a.caption, pageW - margin, y + 8f, label)
                        y += 14f
                    }
                    canvas.drawText("صورة ${i + 1}", margin, y, label)
                    y += 12f
                }
            }
        }

        ensure(30f)
        canvas.drawRect(margin, y + 6f, pageW - margin, y + 7f, linePaint)
        canvas.drawText(
            "تم إنشاء هذا المستند من التطبيق - ${Dates.fmtDate(System.currentTimeMillis())}",
            pageW - margin, y + 20f, Paint(label).apply { textSize = 8f }
        )

        doc.finishPage(page)
        val out = File(com.registry.mail.util.Files.exportDir(ctx), "notification_${n.number.replace('/', '-')}.pdf")
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
        return out
    }

    fun table(
        ctx: Context,
        appName: String,
        docTitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val pageW = 842
        val pageH = 595
        val margin = 30f
        val doc = PdfDocument()
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        var canvas = page.canvas
        val bold = Fonts.bold(ctx)
        val regular = Fonts.regular(ctx)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = bold
            textAlign = Paint.Align.CENTER
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 8.5f
            typeface = regular
            textAlign = Paint.Align.CENTER
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textSize = 15f
            typeface = bold
            textAlign = Paint.Align.RIGHT
        }
        val cols = headers.size.coerceAtLeast(1)
        val tableW = pageW - margin * 2
        val colW = tableW / cols
        val rowH = 22f

        fun drawHeader() {
            canvas.drawRect(0f, 0f, pageW.toFloat(), 46f, Paint().apply { color = NAVY })
            canvas.drawRect(0f, 46f, pageW.toFloat(), 49f, Paint().apply { color = GOLD })
            canvas.drawText(appName, pageW - margin, 22f, Paint(titlePaint).apply { color = Color.WHITE; textSize = 12f })
            canvas.drawText(docTitle, pageW - margin, 38f, Paint(titlePaint).apply { color = 0xFFC9D3E0.toInt(); textSize = 8.5f })
            canvas.drawText("صفحة $pageNo", margin, 38f, Paint(titlePaint).apply { color = 0xFFC9D3E0.toInt(); textSize = 8.5f })
        }

        fun drawTableHeader(y: Float) {
            canvas.drawRect(margin, y, pageW - margin, y + rowH + 2f, Paint().apply { color = NAVY })
            headers.forEachIndexed { i, h ->
                val cx = pageW - margin - colW * i - colW / 2
                canvas.drawText(h, cx, y + 15f, headerPaint)
            }
        }

        drawHeader()
        var y = 64f
        drawTableHeader(y)
        y += rowH + 2f
        var shade = false
        rows.forEach { row ->
            if (y + rowH > pageH - 26f) {
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
                canvas = page.canvas
                drawHeader()
                y = 64f
                drawTableHeader(y)
                y += rowH + 2f
                shade = false
            }
            if (shade) {
                canvas.drawRect(margin, y, pageW - margin, y + rowH, Paint().apply { color = 0xFFF5F6F8.toInt() })
            }
            shade = !shade
            row.forEachIndexed { i, cell ->
                val cx = pageW - margin - colW * i - colW / 2
                val max = colW - 8f
                var text = cell
                while (textPaintMeasure(text, cellPaint) > max && text.length > 2) {
                    text = text.dropLast(2) + "…"
                }
                canvas.drawText(text, cx, y + 15f, cellPaint)
            }
            canvas.drawRect(margin, y + rowH - 0.6f, pageW - margin, y + rowH, Paint().apply { color = LINE })
            y += rowH
        }
        doc.finishPage(page)
        val out = File(com.registry.mail.util.Files.exportDir(ctx), "report_${System.currentTimeMillis()}.pdf")
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
        return out
    }

    private fun textPaintMeasure(text: String, paint: Paint): Float = paint.measureText(text)
}

object ImageExporter {

    fun notification(
        ctx: Context,
        appName: String,
        n: Notification,
        attachments: List<Attachment>,
        includeImages: Boolean,
        jpeg: Boolean
    ): File {
        val width = 1400
        val margin = 56f
        val bold = Fonts.bold(ctx)
        val regular = Fonts.regular(ctx)

        val images = if (includeImages) attachments.filter { it.kind == Kind.IMAGE } else emptyList()
        val loaded = images.mapNotNull { a -> Images.loadRotated(a.path, 1400)?.let { a to it } }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 30f
            typeface = regular
            textAlign = Paint.Align.RIGHT
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            textSize = 26f
            typeface = regular
            textAlign = Paint.Align.RIGHT
        }

        val fieldHeight = 62f
        val descLines = wrapText(n.description.ifBlank { "لا يوجد وصف" }, textPaint, width - margin * 2)
        var height = 360f + descLines.size * 42f + fieldHeight * 6 + 60f
        loaded.forEach { (_, bmp) ->
            val ratio = (width - margin * 2) / bmp.width
            height += bmp.height * ratio + 50f
        }
        height = height.coerceAtMost(12000f)

        val bmp = Bitmap.createBitmap(width, height.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#FFFFFF"))

        c.drawRect(0f, 0f, width.toFloat(), 150f, Paint().apply { color = NAVY })
        c.drawRect(0f, 150f, width.toFloat(), 158f, Paint().apply { color = GOLD })
        c.drawText(
            appName,
            width - margin, 70f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 40f; typeface = bold; textAlign = Paint.Align.RIGHT
            }
        )
        c.drawText(
            "سجل الإشعارات والتكليفات",
            width - margin, 115f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFC9D3E0.toInt(); textSize = 26f; typeface = regular; textAlign = Paint.Align.RIGHT
            }
        )

        var y = 220f
        c.drawText(
            n.title,
            width - margin, y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK; textSize = 40f; typeface = bold; textAlign = Paint.Align.RIGHT
            }
        )
        y += 46f
        c.drawText(
            "${n.number}  ·  ${Labels.status(n.status)}",
            width - margin, y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = MUTED; textSize = 26f; typeface = regular; textAlign = Paint.Align.RIGHT
            }
        )
        y += 40f

        fun kv(k: String, v: String) {
            if (v.isBlank()) return
            c.drawText(k, width - margin, y, labelPaint)
            c.drawText(v, width - margin - 240f, y, textPaint)
            y += fieldHeight
        }

        kv("التاريخ", Dates.fmtDate(n.dateMillis) + " - " + Dates.fmtTime(n.timeMinutes))
        kv("الشخص", n.personName)
        kv("التصنيف", Labels.cat(n.category))
        kv("الرتبة", n.rankTitle)
        kv("القسم", n.department)
        kv("طريقة الإشعار", Labels.method(n.method))
        kv("المسؤول", n.handlerName)

        y += 10f
        c.drawRect(margin, y, width - margin, y + 3f, Paint().apply { color = LINE })
        y += 30f
        descLines.forEach { l ->
            c.drawText(l, width - margin, y, textPaint)
            y += 42f
        }
        y += 20f

        loaded.forEach { (a, img) ->
            val ratio = (width - margin * 2) / img.width
            val w = img.width * ratio
            val h = img.height * ratio
            c.drawBitmap(img, null, RectF(width - margin - w, y, width - margin, y + h), Paint(Paint.FILTER_BITMAP_FLAG))
            y += h + 14f
            if (a.caption.isNotBlank()) {
                c.drawText(a.caption, width - margin, y + 24f, labelPaint)
                y += 34f
            }
            y += 20f
        }

        c.drawText(
            "تم إنشاء هذه الصورة من التطبيق - ${Dates.fmtDate(System.currentTimeMillis())}",
            width - margin, (height - 30f).coerceAtLeast(y + 30f), labelPaint
        )

        val name = "notification_${n.number.replace('/', '-')}.${if (jpeg) "jpg" else "png"}"
        val out = File(com.registry.mail.util.Files.exportDir(ctx), name)
        out.outputStream().use {
            bmp.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 95, it)
        }
        bmp.recycle()
        return out
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(" ")
        val out = mutableListOf<String>()
        var line = ""
        for (w in words) {
            val test = if (line.isEmpty()) w else "$line $w"
            if (paint.measureText(test) <= maxWidth) line = test
            else {
                if (line.isNotEmpty()) out.add(line)
                line = w
            }
        }
        if (line.isNotEmpty()) out.add(line)
        return out.ifEmpty { listOf("") }
    }
}

object ImageTable {
    fun render(
        ctx: Context,
        appName: String,
        title: String,
        headers: List<String>,
        rows: List<List<String>>,
        jpeg: Boolean
    ): File {
        val width = 1600
        val margin = 40f
        val rowH = 54f
        val headerH = 60f
        val cols = headers.size.coerceAtLeast(1)
        val colW = (width - margin * 2) / cols
        val height = (220 + headerH + rows.size * rowH + 60).toInt()
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        val bold = Fonts.bold(ctx)
        val regular = Fonts.regular(ctx)

        c.drawRect(0f, 0f, width.toFloat(), 130f, Paint().apply { color = NAVY })
        c.drawRect(0f, 130f, width.toFloat(), 136f, Paint().apply { color = GOLD })
        c.drawText(
            appName, width - margin, 60f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 34f; typeface = bold; textAlign = Paint.Align.RIGHT
            }
        )
        c.drawText(
            title, width - margin, 106f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFC9D3E0.toInt(); textSize = 26f; typeface = regular; textAlign = Paint.Align.RIGHT
            }
        )
        c.drawText(
            "${rows.size} سجل", margin, 106f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFC9D3E0.toInt(); textSize = 24f; typeface = regular; textAlign = Paint.Align.LEFT
            }
        )

        var y = 160f
        c.drawRect(margin, y, width - margin, y + headerH, Paint().apply { color = NAVY })
        headers.forEachIndexed { i, h ->
            val cx = width - margin - colW * i - colW / 2
            c.drawText(
                h, cx, y + 40f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 24f; typeface = bold; textAlign = Paint.Align.CENTER
                }
            )
        }
        y += headerH
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK; textSize = 22f; typeface = regular; textAlign = Paint.Align.CENTER
        }
        rows.forEachIndexed { r, row ->
            if (r % 2 == 1) {
                c.drawRect(margin, y, width - margin, y + rowH, Paint().apply { color = 0xFFF5F6F8.toInt() })
            }
            row.forEachIndexed { i, cell ->
                val cx = width - margin - colW * i - colW / 2
                var text = cell
                while (cellPaint.measureText(text) > colW - 14f && text.length > 2) {
                    text = text.dropLast(2) + "…"
                }
                c.drawText(text, cx, y + 36f, cellPaint)
            }
            c.drawRect(margin, y + rowH - 1f, width - margin, y + rowH, Paint().apply { color = LINE })
            y += rowH
        }
        c.drawText(
            "تم إنشاء هذه الصورة من التطبيق - ${Dates.fmtDate(System.currentTimeMillis())}",
            width - margin, height - 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = MUTED; textSize = 20f; typeface = regular; textAlign = Paint.Align.RIGHT
            }
        )
        val out = File(
            com.registry.mail.util.Files.exportDir(ctx),
            "table_${System.currentTimeMillis()}.${if (jpeg) "jpg" else "png"}"
        )
        out.outputStream().use {
            bmp.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 95, it)
        }
        bmp.recycle()
        return out
    }
}

object Xlsx {
    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("\n", " ")

    private fun colName(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = i / 26 - 1
        }
        return sb.toString()
    }

    fun write(file: File, sheetName: String, headers: List<String>, rows: List<List<String>>) {
        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            fun entry(name: String, body: String) {
                zip.putNextEntry(ZipEntry(name))
                OutputStreamWriter(zip, Charsets.UTF_8).apply { write(body); flush() }
                zip.closeEntry()
            }

            entry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            entry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            entry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="${esc(sheetName.take(28))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            entry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            entry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font></fonts>
<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0B1F3A"/><bgColor indexed="64"/></patternFill></fill></fills>
<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFill="1" applyFont="1"/></cellXfs>
</styleSheet>"""
            )

            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            sb.append("""<sheetViews><sheetView rightToLeft="1" workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
            sb.append("""<cols>""")
            headers.indices.forEach { i ->
                sb.append("""<col min="${i + 1}" max="${i + 1}" width="24" customWidth="1"/>""")
            }
            sb.append("""</cols><sheetData>""")

            sb.append("""<row r="1">""")
            headers.forEachIndexed { i, h ->
                sb.append("""<c r="${colName(i)}1" t="inlineStr" s="1"><is><t>${esc(h)}</t></is></c>""")
            }
            sb.append("</row>")

            rows.forEachIndexed { r, row ->
                val rowNum = r + 2
                sb.append("""<row r="$rowNum">""")
                row.forEachIndexed { i, cell ->
                    sb.append("""<c r="${colName(i)}$rowNum" t="inlineStr"><is><t>${esc(cell)}</t></is></c>""")
                }
                sb.append("</row>")
            }
            sb.append("</sheetData></worksheet>")
            entry("xl/worksheets/sheet1.xml", sb.toString())
        }
    }
}
