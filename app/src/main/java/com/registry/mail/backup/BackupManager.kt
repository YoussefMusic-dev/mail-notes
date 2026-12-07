package com.registry.mail.backup

import android.content.Context
import android.content.Intent
import com.registry.mail.MainActivity
import com.registry.mail.data.AppDatabase
import com.registry.mail.data.Repository
import com.registry.mail.util.Files
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupManager {
    private const val MAGIC = "RGRBK1"
    private const val ITER = 120000

    data class Info(val file: File, val size: Long, val date: Long, val label: String)

    fun list(ctx: Context): List<Info> {
        val dir = Files.backupDir(ctx)
        return (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && it.name.endsWith(".rgr") }
            .sortedByDescending { it.lastModified() }
            .map { Info(it, it.length(), it.lastModified(), it.name) }
    }

    private fun key(pass: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(pass.toCharArray(), salt, ITER, 256)
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(f.generateSecret(spec).encoded, "AES")
    }

    suspend fun create(ctx: Context, repo: Repository, pass: String): File {
        repo.checkpoint()
        val tmp = File(ctx.cacheDir, "backup_tmp.zip")
        ZipOutputStream(tmp.outputStream().buffered()).use { zip ->
            val dbFile = ctx.getDatabasePath("registry.db")
            if (dbFile.exists()) {
                zip.putNextEntry(ZipEntry("registry.db"))
                dbFile.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            val attDir = Files.attachDir(ctx)
            (attDir.listFiles() ?: emptyArray()).forEach { f ->
                if (f.isFile) {
                    zip.putNextEntry(ZipEntry("attachments/${f.name}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            val manifest = buildString {
                appendLine("app=registry")
                appendLine("version=1")
                appendLine("created=${System.currentTimeMillis()}")
                appendLine("notifications=${repo.notifications.countAll()}")
                appendLine("persons=${repo.persons.count()}")
                appendLine("attachments=${(attDir.listFiles() ?: emptyArray()).count { it.isFile }}")
            }
            zip.putNextEntry(ZipEntry("manifest.txt"))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(pass, salt), GCMParameterSpec(128, iv))
        val data = tmp.readBytes()
        val encrypted = cipher.doFinal(data)
        tmp.delete()

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val out = File(Files.backupDir(ctx), "backup_$stamp.rgr")
        out.outputStream().use { os ->
            os.write(MAGIC.toByteArray(Charsets.UTF_8))
            os.write(salt)
            os.write(iv)
            os.write(encrypted)
        }
        return out
    }

    private fun decrypt(file: File, pass: String): ByteArray? {
        return try {
            val bytes = file.readBytes()
            val magicLen = MAGIC.length
            if (bytes.size < magicLen + 28) return null
            val magic = String(bytes.copyOfRange(0, magicLen), Charsets.UTF_8)
            if (magic != MAGIC) return null
            val salt = bytes.copyOfRange(magicLen, magicLen + 16)
            val iv = bytes.copyOfRange(magicLen + 16, magicLen + 28)
            val payload = bytes.copyOfRange(magicLen + 28, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(pass, salt), GCMParameterSpec(128, iv))
            cipher.doFinal(payload)
        } catch (t: Throwable) {
            null
        }
    }

    fun verify(file: File, pass: String): Boolean {
        val zipBytes = decrypt(file, pass) ?: return false
        return try {
            ZipInputStream(zipBytes.inputStream()).use { zis ->
                var foundManifest = false
                var foundDb = false
                var e: ZipEntry? = zis.nextEntry
                while (e != null) {
                    if (e.name == "manifest.txt") foundManifest = true
                    if (e.name == "registry.db") foundDb = true
                    e = zis.nextEntry
                }
                foundManifest && foundDb
            }
        } catch (t: Throwable) {
            false
        }
    }

    fun restore(ctx: Context, file: File, pass: String): Boolean {
        val zipBytes = decrypt(file, pass) ?: return false
        val tempDir = File(ctx.cacheDir, "restore_tmp")
        try {
            if (tempDir.exists()) tempDir.deleteRecursively()
            tempDir.mkdirs()
            ZipInputStream(zipBytes.inputStream()).use { zis ->
                var e: ZipEntry? = zis.nextEntry
                while (e != null) {
                    val name = e.name
                    if (!name.contains("..")) {
                        val target = File(tempDir, name)
                        if (e.isDirectory) target.mkdirs()
                        else {
                            target.parentFile?.mkdirs()
                            target.outputStream().use { os -> zis.copyTo(os) }
                        }
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }
            val newDb = File(tempDir, "registry.db")
            if (!newDb.exists()) return false

            AppDatabase.close()
            val dbFile = ctx.getDatabasePath("registry.db")
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
            dbFile.parentFile?.mkdirs()
            newDb.copyTo(dbFile, overwrite = true)

            val attSource = File(tempDir, "attachments")
            val attTarget = Files.attachDir(ctx)
            (attTarget.listFiles() ?: emptyArray()).forEach { it.delete() }
            (attSource.listFiles() ?: emptyArray()).forEach { it.copyTo(File(attTarget, it.name), overwrite = true) }

            tempDir.deleteRecursively()
            return true
        } catch (t: Throwable) {
            return false
        }
    }

    fun restart(ctx: Context) {
        try {
            val i = Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            ctx.startActivity(i)
        } catch (t: Throwable) {
        }
        Runtime.getRuntime().exit(0)
    }
}
