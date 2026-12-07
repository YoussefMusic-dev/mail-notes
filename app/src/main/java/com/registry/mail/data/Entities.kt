package com.registry.mail.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object Cat {
    const val OFFICER = "OFFICER"
    const val POLICE = "POLICE"
    const val CONSCRIPT = "CONSCRIPT"
    val all = listOf(OFFICER, POLICE, CONSCRIPT)
}

object Method {
    const val VERBAL = "VERBAL"
    const val WRITTEN = "WRITTEN"
    const val OFFICIAL = "OFFICIAL"
    const val OTHER = "OTHER"
    val all = listOf(VERBAL, WRITTEN, OFFICIAL, OTHER)
}

object Status {
    const val NEW = "NEW"
    const val FOLLOWUP = "FOLLOWUP"
    const val IN_PROGRESS = "IN_PROGRESS"
    const val COMPLETED = "COMPLETED"
    const val ARCHIVED = "ARCHIVED"
    val all = listOf(NEW, FOLLOWUP, IN_PROGRESS, COMPLETED, ARCHIVED)
    val active = listOf(NEW, FOLLOWUP, IN_PROGRESS)
}

object Kind {
    const val IMAGE = "IMAGE"
    const val DOCUMENT = "DOCUMENT"
}

@Entity(tableName = "persons", indices = [Index("fullName"), Index("archived"), Index("category")])
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val category: String = Cat.OFFICER,
    val rankTitle: String = "",
    val department: String = "",
    val idReference: String = "",
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notifications",
    indices = [Index("dateMillis"), Index("status"), Index("personId"), Index("category"), Index("number")]
)
data class Notification(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String = "",
    val title: String = "",
    val subject: String = "",
    val description: String = "",
    val dateMillis: Long = System.currentTimeMillis(),
    val timeMinutes: Int = 0,
    val personId: Long? = null,
    val personName: String = "",
    val category: String = Cat.OFFICER,
    val rankTitle: String = "",
    val department: String = "",
    val method: String = Method.VERBAL,
    val handlerName: String = "",
    val notes: String = "",
    val followUpDate: Long? = null,
    val status: String = Status.NEW,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "attachments", indices = [Index("notificationId")])
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notificationId: Long,
    val kind: String = Kind.IMAGE,
    val path: String,
    val mime: String = "image/jpeg",
    val caption: String = "",
    val sortOrder: Int = 0,
    val sizeBytes: Long = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "followups", indices = [Index("notificationId")])
data class FollowUp(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notificationId: Long,
    val ts: Long = System.currentTimeMillis(),
    val note: String = "",
    val response: String = "",
    val statusAfter: String = "",
    val followUpDate: Long? = null
)

@Entity(tableName = "audit", indices = [Index("ts")])
data class AuditEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long = System.currentTimeMillis(),
    val action: String = "",
    val entity: String = "",
    val entityId: Long = 0,
    val details: String = ""
)

@Entity(tableName = "list_items", indices = [Index("type")])
data class ListItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = TYPE_DEPARTMENT,
    val name: String = "",
    val cat: String = "",
    val sortOrder: Int = 0
) {
    companion object {
        const val TYPE_DEPARTMENT = "DEPARTMENT"
        const val TYPE_RANK = "RANK"
    }
}

data class NotificationListItem(
    val id: Long,
    val number: String,
    val title: String,
    val dateMillis: Long,
    val personName: String,
    val category: String,
    val department: String,
    val status: String,
    val method: String,
    val attachCount: Int
)

data class StatusCount(val status: String, val c: Int)
data class KeyCount(val keyName: String, val c: Int)
data class PersonCount(val personId: Long, val name: String, val c: Int)
