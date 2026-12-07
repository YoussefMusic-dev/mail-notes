package com.registry.mail.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [Person::class, Notification::class, Attachment::class, FollowUp::class, AuditEntry::class, ListItem::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun personDao(): PersonDao
    abstract fun notificationDao(): NotificationDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun followUpDao(): FollowUpDao
    abstract fun auditDao(): AuditDao
    abstract fun listItemDao(): ListItemDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }
        }

        private fun build(context: Context): AppDatabase {
            val pass = DbKey.passphrase(context)
            try {
                System.loadLibrary("sqlcipher")
                val factory = SupportOpenHelperFactory(pass.toByteArray(Charsets.UTF_8))
                return Room.databaseBuilder(context, AppDatabase::class.java, "registry.db")
                    .openHelperFactory(factory)
                    .fallbackToDestructiveMigration()
                    .build()
            } catch (t: Throwable) {
                return Room.databaseBuilder(context, AppDatabase::class.java, "registry.db")
                    .fallbackToDestructiveMigration()
                    .build()
            }
        }

        fun close() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}

object DbKey {
    private const val PREF = "dbkey"
    private const val KEY = "k"

    fun passphrase(context: Context): String {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val existing = sp.getString(KEY, null)
        if (existing != null) return existing
        val bytes = ByteArray(32)
        java.security.SecureRandom().nextBytes(bytes)
        val value = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        sp.edit().putString(KEY, value).apply()
        return value
    }
}
