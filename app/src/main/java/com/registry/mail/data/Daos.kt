package com.registry.mail.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {
    @Insert
    suspend fun insert(p: Person): Long

    @Update
    suspend fun update(p: Person)

    @Delete
    suspend fun delete(p: Person)

    @Query("SELECT * FROM persons WHERE id = :id")
    suspend fun byId(id: Long): Person?

    @Query("SELECT * FROM persons WHERE id = :id")
    fun byIdFlow(id: Long): Flow<Person?>

    @Query(
        """SELECT * FROM persons
           WHERE (:includeArchived = 1 OR archived = 0)
             AND (:q IS NULL OR fullName LIKE '%' || :q || '%' OR rankTitle LIKE '%' || :q || '%'
                  OR department LIKE '%' || :q || '%' OR idReference LIKE '%' || :q || '%')
             AND (:cat IS NULL OR category = :cat)
             AND (:dept IS NULL OR department = :dept)
           ORDER BY archived ASC, fullName ASC"""
    )
    fun list(includeArchived: Boolean, q: String?, cat: String?, dept: String?): Flow<List<Person>>

    @Query("SELECT * FROM persons ORDER BY fullName ASC")
    fun allFlow(): Flow<List<Person>>

    @Query("SELECT COUNT(*) FROM persons WHERE archived = 0")
    fun countFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM persons WHERE archived = 0")
    suspend fun count(): Int

    @Query(
        """SELECT * FROM persons WHERE fullName = :name AND category = :cat
           AND department = :dept LIMIT 1"""
    )
    suspend fun findDuplicate(name: String, cat: String, dept: String): Person?

    @Query("SELECT DISTINCT department FROM persons WHERE department != '' ORDER BY department")
    suspend fun departments(): List<String>

    @Query("SELECT DISTINCT rankTitle FROM persons WHERE rankTitle != '' AND (:cat IS NULL OR category = :cat) ORDER BY rankTitle")
    suspend fun ranks(cat: String?): List<String>
}

@Dao
interface NotificationDao {
    @Insert
    suspend fun insert(n: Notification): Long

    @Update
    suspend fun update(n: Notification)

    @Delete
    suspend fun delete(n: Notification)

    @Query("SELECT * FROM notifications WHERE id = :id")
    suspend fun byId(id: Long): Notification?

    @Query("SELECT * FROM notifications WHERE id = :id")
    fun byIdFlow(id: Long): Flow<Notification?>

    @Query("SELECT COUNT(*) FROM notifications")
    suspend fun countAll(): Int

    @Query("SELECT COALESCE(MAX(id),0) FROM notifications")
    suspend fun maxId(): Long

    @Query("SELECT COUNT(*) FROM notifications WHERE number = :number")
    suspend fun countByNumber(number: String): Int

    @Query(
        """SELECT n.id, n.number, n.title, n.dateMillis, n.personName, n.category, n.department,
                  n.status, n.method,
                  (SELECT COUNT(*) FROM attachments a WHERE a.notificationId = n.id) AS attachCount
           FROM notifications n
           WHERE (:from IS NULL OR n.dateMillis >= :from)
             AND (:to IS NULL OR n.dateMillis <= :to)
             AND (:cat IS NULL OR n.category = :cat)
             AND (:status IS NULL OR n.status = :status)
             AND (:method IS NULL OR n.method = :method)
             AND (:dept IS NULL OR n.department = :dept)
             AND (:personId IS NULL OR n.personId = :personId)
             AND (:q IS NULL OR n.number LIKE '%' || :q || '%'
                  OR n.title LIKE '%' || :q || '%'
                  OR n.subject LIKE '%' || :q || '%'
                  OR n.description LIKE '%' || :q || '%'
                  OR n.personName LIKE '%' || :q || '%'
                  OR n.rankTitle LIKE '%' || :q || '%'
                  OR n.department LIKE '%' || :q || '%'
                  OR n.notes LIKE '%' || :q || '%'
                  OR EXISTS (SELECT 1 FROM followups f WHERE f.notificationId = n.id
                             AND (f.note LIKE '%' || :q || '%' OR f.response LIKE '%' || :q || '%')))
           ORDER BY n.dateMillis DESC, n.id DESC
           LIMIT :limit"""
    )
    fun list(
        from: Long?, to: Long?, cat: String?, status: String?, method: String?,
        dept: String?, personId: Long?, q: String?, limit: Int
    ): Flow<List<NotificationListItem>>

    @Query(
        """SELECT n.id, n.number, n.title, n.dateMillis, n.personName, n.category, n.department,
                  n.status, n.method,
                  (SELECT COUNT(*) FROM attachments a WHERE a.notificationId = n.id) AS attachCount
           FROM notifications n WHERE n.personId = :personId ORDER BY n.dateMillis DESC"""
    )
    fun forPerson(personId: Long): Flow<List<NotificationListItem>>

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<Notification>>

    @Query("SELECT COUNT(*) FROM notifications WHERE status = :status")
    fun countStatus(status: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM notifications WHERE status IN ('NEW','FOLLOWUP','IN_PROGRESS')")
    fun countActive(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notifications")
    fun countTotal(): Flow<Int>

    @Query("SELECT status AS status, COUNT(*) AS c FROM notifications GROUP BY status")
    suspend fun byStatus(): List<StatusCount>

    @Query("SELECT category AS keyName, COUNT(*) AS c FROM notifications WHERE (:from IS NULL OR dateMillis >= :from) AND (:to IS NULL OR dateMillis <= :to) GROUP BY category")
    suspend fun byCategory(from: Long?, to: Long?): List<KeyCount>

    @Query("SELECT department AS keyName, COUNT(*) AS c FROM notifications WHERE department != '' AND (:from IS NULL OR dateMillis >= :from) AND (:to IS NULL OR dateMillis <= :to) GROUP BY department ORDER BY c DESC")
    suspend fun byDepartment(from: Long?, to: Long?): List<KeyCount>

    @Query("SELECT method AS keyName, COUNT(*) AS c FROM notifications WHERE (:from IS NULL OR dateMillis >= :from) AND (:to IS NULL OR dateMillis <= :to) GROUP BY method")
    suspend fun byMethod(from: Long?, to: Long?): List<KeyCount>

    @Query("SELECT strftime('%Y-%m', dateMillis/1000, 'unixepoch', 'localtime') AS keyName, COUNT(*) AS c FROM notifications WHERE (:from IS NULL OR dateMillis >= :from) AND (:to IS NULL OR dateMillis <= :to) GROUP BY keyName ORDER BY keyName")
    suspend fun byMonth(from: Long?, to: Long?): List<KeyCount>

    @Query(
        """SELECT personId, personName AS name, COUNT(*) AS c FROM notifications
           WHERE personId IS NOT NULL AND (:from IS NULL OR dateMillis >= :from) AND (:to IS NULL OR dateMillis <= :to)
           GROUP BY personId ORDER BY c DESC LIMIT :limit"""
    )
    suspend fun topPersons(from: Long?, to: Long?, limit: Int): List<PersonCount>

    @Query("SELECT COUNT(*) FROM notifications WHERE (:from IS NULL OR dateMillis >= :from) AND (:to IS NULL OR dateMillis <= :to)")
    suspend fun countInRange(from: Long?, to: Long?): Int

    @Query("SELECT * FROM notifications WHERE followUpDate IS NOT NULL AND status NOT IN ('COMPLETED','ARCHIVED') ORDER BY followUpDate ASC")
    suspend fun pendingFollowUps(): List<Notification>

    @Query("SELECT * FROM notifications ORDER BY dateMillis DESC")
    suspend fun allOnce(): List<Notification>

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AttachmentDao {
    @Insert
    suspend fun insert(a: Attachment): Long

    @Insert
    suspend fun insertAll(items: List<Attachment>)

    @Update
    suspend fun update(a: Attachment)

    @Delete
    suspend fun delete(a: Attachment)

    @Query("SELECT * FROM attachments WHERE notificationId = :id ORDER BY sortOrder ASC, id ASC")
    fun forNotification(id: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachments WHERE notificationId = :id ORDER BY sortOrder ASC, id ASC")
    suspend fun forNotificationOnce(id: Long): List<Attachment>

    @Query("SELECT * FROM attachments ORDER BY notificationId, sortOrder")
    suspend fun allOnce(): List<Attachment>

    @Query("SELECT COUNT(*) FROM attachments WHERE notificationId = :id")
    suspend fun countFor(id: Long): Int

    @Query("DELETE FROM attachments WHERE notificationId = :id")
    suspend fun deleteFor(id: Long)
}

@Dao
interface FollowUpDao {
    @Insert
    suspend fun insert(f: FollowUp): Long

    @Delete
    suspend fun delete(f: FollowUp)

    @Query("SELECT * FROM followups WHERE notificationId = :id ORDER BY ts ASC, id ASC")
    fun forNotification(id: Long): Flow<List<FollowUp>>

    @Query("SELECT * FROM followups ORDER BY notificationId, ts")
    suspend fun allOnce(): List<FollowUp>

    @Query("DELETE FROM followups WHERE notificationId = :id")
    suspend fun deleteFor(id: Long)
}

@Dao
interface AuditDao {
    @Insert
    suspend fun insert(e: AuditEntry)

    @Query("SELECT * FROM audit ORDER BY ts DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<AuditEntry>>

    @Query("SELECT * FROM audit ORDER BY ts DESC")
    suspend fun allOnce(): List<AuditEntry>

    @Query("DELETE FROM audit")
    suspend fun clear()
}

@Dao
interface ListItemDao {
    @Insert
    suspend fun insert(i: ListItem): Long

    @Update
    suspend fun update(i: ListItem)

    @Delete
    suspend fun delete(i: ListItem)

    @Query("SELECT * FROM list_items WHERE type = :type ORDER BY sortOrder, name")
    fun byType(type: String): Flow<List<ListItem>>

    @Query("SELECT * FROM list_items WHERE type = :type ORDER BY sortOrder, name")
    suspend fun byTypeOnce(type: String): List<ListItem>

    @Query("SELECT COUNT(*) FROM list_items")
    suspend fun count(): Int
}
