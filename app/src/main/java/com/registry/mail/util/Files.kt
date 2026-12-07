package com.registry.mail.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.registry.mail.data.Kind
import java.io.File
import java.util.UUID

object Files {
    fun attachDir(ctx: Context): File = File(ctx.filesDir, "attachments").apply { if (!exists()) mkdirs() }
    fun exportDir(ctx: Context): File = File(ctx.cacheDir, "exports").apply { if (!exists()) mkdirs() }
    fun backupDir(ctx: Context): File = File(ctx.filesDir, "backups").apply { if (!exists()) mkdirs() }

    data class Imported(val path: String, val mime: String, val kind: String, val size: Long, val name: String)

    fun import(ctx: Context, uri: Uri): Imported? {
        return try {
            val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
            val name = displayName(ctx, uri)
            val ext = when {
                mime.startsWith("image/") -> mime.substringAfter("/").let { if (it == "jpeg") "jpg" else it }
                name.contains('.') -> name.substringAfterLast('.')
                mime == "application/pdf" -> "pdf"
                else -> "bin"
            }
            val target = File(attachDir(ctx), "${UUID.randomUUID()}.$ext")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            val kind = if (mime.startsWith("image/")) Kind.IMAGE else Kind.DOCUMENT
            Imported(target.absolutePath, mime, kind, target.length(), name)
        } catch (t: Throwable) {
            null
        }
    }

    fun displayName(ctx: Context, uri: Uri): String {
        return try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) ?: "" else ""
            } ?: uri.lastPathSegment ?: ""
        } catch (t: Throwable) {
            uri.lastPathSegment ?: ""
        }
    }

    fun delete(path: String) {
        try {
            val f = File(path)
            if (f.exists() && f.absolutePath.contains("/attachments/")) f.delete()
        } catch (_: Throwable) {
        }
    }

    fun imageSize(path: String): Pair<Int, Int> {
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, o)
            o.outWidth to o.outHeight
        } catch (t: Throwable) {
            0 to 0
        }
    }

    fun decodeSampled(path: String, maxDim: Int): Bitmap? {
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, o)
            var sample = 1
            while (o.outWidth / sample > maxDim || o.outHeight / sample > maxDim) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (t: Throwable) {
            null
        }
    }
}

object Images {
    fun loadRotated(path: String, maxDim: Int): Bitmap? {
        return try {
            val bmp = Files.decodeSampled(path, maxDim) ?: return null
            val exif = androidx.exifinterface.media.ExifInterface(path)
            val orientation = exif.getAttributeInt(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
            )
            val m = android.graphics.Matrix()
            when (orientation) {
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            }
            if (orientation == androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL) bmp
            else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        } catch (t: Throwable) {
            try {
                Files.decodeSampled(path, maxDim)
            } catch (t2: Throwable) {
                null
            }
        }
    }
}
