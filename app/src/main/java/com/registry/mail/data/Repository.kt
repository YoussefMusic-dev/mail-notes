package com.registry.mail.data

import android.content.Context
import android.net.Uri
import com.registry.mail.util.Files
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class Repository(val context: Context) {
    val db: AppDatabase = AppDatabase.get(context)
    val prefs = Prefs(context)

    val persons = db.personDao()
    val notifications = db.notificationDao()
    val attachments = db.attachmentDao()
    val followUps = db.followUpDao()
    val audit = db.auditDao()
    val lists = db.listItemDao()

    suspend fun log(action: String, entity: String, entityId: Long, details: String) {
        try {
            audit.insert(AuditEntry(action = action, entity = entity, entityId = entityId, details = details))
        } catch (_: Throwable) {
        }
    }

    suspend fun nextNumber(): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        var seq = (notifications.maxId() + 1)
        var candidate = "N-$year-" + seq.toString().padStart(4, '0')
        var guard = 0
        while (notifications.countByNumber(candidate) > 0 && guard < 5000) {
            seq++
            candidate = "N-$year-" + seq.toString().padStart(4, '0')
            guard++
        }
        return candidate
    }

    suspend fun saveNotification(n: Notification, isNew: Boolean): Long {
        val now = System.currentTimeMillis()
        return if (isNew) {
            val withNumber = if (n.number.isBlank()) n.copy(number = nextNumber()) else n
            val id = notifications.insert(withNumber.copy(createdAt = now, updatedAt = now))
            log("إنشاء", "إشعار", id, "إضافة إشعار: ${withNumber.title}")
            id
        } else {
            notifications.update(n.copy(updatedAt = now))
            log("تعديل", "إشعار", n.id, "تعديل إشعار: ${n.title}")
            n.id
        }
    }

    suspend fun deleteNotification(id: Long) {
        val n = notifications.byId(id) ?: return
        attachments.forNotificationOnce(id).forEach { Files.delete(it.path) }
        attachments.deleteFor(id)
        followUps.deleteFor(id)
        notifications.deleteById(id)
        log("حذف", "إشعار", id, "حذف إشعار: ${n.title} (${n.number})")
    }

    suspend fun addAttachment(notificationId: Long, uri: Uri): Attachment? {
        val imported = Files.import(context, uri) ?: return null
        val order = attachments.forNotificationOnce(notificationId).size
        val a = Attachment(
            notificationId = notificationId,
            kind = imported.kind,
            path = imported.path,
            mime = imported.mime,
            caption = "",
            sortOrder = order,
            sizeBytes = imported.size
        )
        val id = attachments.insert(a)
        return a.copy(id = id)
    }

    suspend fun savePerson(p: Person, isNew: Boolean): Long {
        return if (isNew) {
            val id = persons.insert(p)
            log("إنشاء", "شخص", id, "إضافة شخص: ${p.fullName}")
            id
        } else {
            persons.update(p)
            log("تعديل", "شخص", p.id, "تعديل بيانات: ${p.fullName}")
            p.id
        }
    }

    suspend fun archivePerson(p: Person, archived: Boolean) {
        persons.update(p.copy(archived = archived))
        log(if (archived) "أرشفة" else "استرجاع", "شخص", p.id, p.fullName)
    }

    suspend fun addFollowUp(notificationId: Long, note: String, response: String, statusAfter: String, followUpDate: Long?) {
        followUps.insert(
            FollowUp(
                notificationId = notificationId,
                note = note,
                response = response,
                statusAfter = statusAfter,
                followUpDate = followUpDate
            )
        )
        val n = notifications.byId(notificationId)
        if (n != null) {
            notifications.update(
                n.copy(
                    status = if (statusAfter.isNotBlank()) statusAfter else n.status,
                    followUpDate = followUpDate ?: n.followUpDate,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        log("متابعة", "إشعار", notificationId, note.take(120))
    }

    suspend fun reorder(list: List<Attachment>) {
        list.forEachIndexed { index, a ->
            if (a.sortOrder != index) attachments.update(a.copy(sortOrder = index))
        }
    }

    suspend fun checkpoint() {
        try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            }
        } catch (t: Throwable) {
        }
    }

    suspend fun seedIfNeeded() {
        if (prefs.current.seeded) return
        // reference lists only: sample people and notifications stay behind the Settings button
        Seed.run(this, demo = false)
        prefs.setSeeded(true)
    }

    suspend fun addSampleData() = Seed.run(this)

    fun personNotifications(personId: Long): Flow<List<NotificationListItem>> = notifications.forPerson(personId)
}

object Graph {
    @Volatile
    private var repo: Repository? = null

    fun repo(context: Context): Repository {
        return repo ?: synchronized(this) {
            repo ?: Repository(context.applicationContext).also { repo = it }
        }
    }
}
