package com.registry.mail.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.registry.mail.data.Attachment
import com.registry.mail.data.FollowUp
import com.registry.mail.data.Notification
import com.registry.mail.data.NotificationListItem
import com.registry.mail.data.Person
import com.registry.mail.data.Repository
import com.registry.mail.util.Dates
import com.registry.mail.util.Labels
import java.io.File

object ExportManager {
    const val PDF = "PDF"
    const val XLSX = "XLSX"
    const val PNG = "PNG"
    const val JPG = "JPG"
    val formats = listOf(PDF, XLSX, PNG, JPG)

    data class Out(val file: File, val mime: String)

    fun mimeFor(format: String): String = when (format) {
        XLSX -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        PNG -> "image/png"
        JPG -> "image/jpeg"
        else -> "application/pdf"
    }

    fun notificationExport(
        ctx: Context,
        appName: String,
        n: Notification,
        attachments: List<Attachment>,
        followUps: List<FollowUp>,
        format: String,
        includeImages: Boolean
    ): Out {
        val file = when (format) {
            XLSX -> {
                val f = File(com.registry.mail.util.Files.exportDir(ctx), "notification_${n.number}.xlsx")
                Xlsx.write(
                    f,
                    "إشعار",
                    listOf("البيان", "القيمة"),
                    listOf(
                        listOf("رقم الإشعار", n.number),
                        listOf("العنوان", n.title),
                        listOf("الموضوع", n.subject),
                        listOf("الوصف", n.description),
                        listOf("التاريخ", Dates.fmtDate(n.dateMillis) + " - " + Dates.fmtTime(n.timeMinutes)),
                        listOf("الشخص", n.personName),
                        listOf("التصنيف", Labels.cat(n.category)),
                        listOf("الرتبة", n.rankTitle),
                        listOf("القسم", n.department),
                        listOf("طريقة الإشعار", Labels.method(n.method)),
                        listOf("المسؤول", n.handlerName),
                        listOf("الحالة", Labels.status(n.status)),
                        listOf("ملاحظات", n.notes),
                        listOf("عدد المرفقات", "${attachments.size}")
                    )
                )
                f
            }
            PNG -> ImageExporter.notification(ctx, appName, n, attachments, includeImages, false)
            JPG -> ImageExporter.notification(ctx, appName, n, attachments, includeImages, true)
            else -> PdfExporter.notification(ctx, appName, n, attachments, followUps, includeImages)
        }
        return Out(file, mimeFor(format))
    }

    fun listExport(
        ctx: Context,
        appName: String,
        title: String,
        items: List<NotificationListItem>,
        format: String
    ): Out {
        val headers = listOf("الرقم", "العنوان", "التاريخ", "الشخص", "التصنيف", "القسم", "الحالة", "المرفقات")
        val rows = items.map {
            listOf(
                it.number,
                it.title,
                Dates.fmtDateShort(it.dateMillis),
                it.personName,
                Labels.cat(it.category),
                it.department,
                Labels.status(it.status),
                "${it.attachCount}"
            )
        }
        val file = when (format) {
            XLSX -> File(com.registry.mail.util.Files.exportDir(ctx), "notifications_${System.currentTimeMillis()}.xlsx")
                .also { Xlsx.write(it, "الإشعارات", headers, rows) }
            PNG -> ImageTable.render(ctx, appName, title, headers, rows, false)
            JPG -> ImageTable.render(ctx, appName, title, headers, rows, true)
            else -> PdfExporter.table(ctx, appName, title, headers, rows)
        }
        return Out(file, mimeFor(format))
    }

    fun personnelExport(ctx: Context, appName: String, people: List<Person>, format: String): Out {
        val headers = listOf("الاسم", "التصنيف", "الرتبة", "القسم", "الرقم التعريفي", "الحالة")
        val rows = people.map {
            listOf(
                it.fullName,
                Labels.cat(it.category),
                it.rankTitle,
                it.department,
                it.idReference,
                if (it.archived) "مؤرشف" else "نشط"
            )
        }
        val file = when (format) {
            XLSX -> File(com.registry.mail.util.Files.exportDir(ctx), "personnel_${System.currentTimeMillis()}.xlsx")
                .also { Xlsx.write(it, "الأفراد", headers, rows) }
            PNG -> ImageTable.render(ctx, appName, "قاعدة بيانات الأفراد", headers, rows, false)
            JPG -> ImageTable.render(ctx, appName, "قاعدة بيانات الأفراد", headers, rows, true)
            else -> PdfExporter.table(ctx, appName, "قاعدة بيانات الأفراد", headers, rows)
        }
        return Out(file, mimeFor(format))
    }

    fun statsExport(
        ctx: Context,
        appName: String,
        title: String,
        pairs: List<Pair<String, Int>>,
        format: String
    ): Out {
        val headers = listOf("البيان", "العدد")
        val rows = pairs.map { listOf(it.first, "${it.second}") }
        val file = when (format) {
            XLSX -> File(com.registry.mail.util.Files.exportDir(ctx), "stats_${System.currentTimeMillis()}.xlsx")
                .also { Xlsx.write(it, "إحصائيات", headers, rows) }
            PNG -> ImageTable.render(ctx, appName, title, headers, rows, false)
            JPG -> ImageTable.render(ctx, appName, title, headers, rows, true)
            else -> PdfExporter.table(ctx, appName, title, headers, rows)
        }
        return Out(file, mimeFor(format))
    }

    fun share(ctx: Context, out: Out) {
        try {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", out.file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = out.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "مشاركة الملف").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) {
        }
    }

    fun saveToDevice(ctx: Context, out: Out): String? {
        return try {
            val isImage = out.mime.startsWith("image/")
            val name = out.file.name
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (isImage) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, out.mime)
                    if (isImage) put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Registry")
                    else put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Registry")
                }
                val uri: Uri? = ctx.contentResolver.insert(collection, values)
                if (uri != null) {
                    ctx.contentResolver.openOutputStream(uri)?.use { os ->
                        out.file.inputStream().use { it.copyTo(os) }
                    }
                    if (isImage) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS
                } else null
            } else {
                val dir = if (isImage) {
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Registry")
                } else {
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Registry")
                }
                if (!dir.exists()) dir.mkdirs()
                val target = File(dir, name)
                out.file.copyTo(target, overwrite = true)
                dir.absolutePath
            }
        } catch (t: Throwable) {
            null
        }
    }
}
