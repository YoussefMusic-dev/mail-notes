package com.registry.mail.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.registry.mail.util.Dates
import java.io.File

object Seed {

    private val departments = listOf("قسم الأرشيف", "قسم المتابعة", "قسم الشؤون الإدارية", "قسم التدريب")
    private val officerRanks = listOf("ملازم أول", "نقيب", "رائد", "مقدم")
    private val policeRanks = listOf("أمين شرطة", "رقيب", "عريف")

    suspend fun run(repo: Repository, demo: Boolean = true) {
        if (repo.lists.count() == 0) {
            departments.forEachIndexed { i, d ->
                repo.lists.insert(ListItem(type = ListItem.TYPE_DEPARTMENT, name = d, sortOrder = i))
            }
            officerRanks.forEachIndexed { i, r ->
                repo.lists.insert(ListItem(type = ListItem.TYPE_RANK, name = r, cat = Cat.OFFICER, sortOrder = i))
            }
            policeRanks.forEachIndexed { i, r ->
                repo.lists.insert(ListItem(type = ListItem.TYPE_RANK, name = r, cat = Cat.POLICE, sortOrder = i))
            }
        }
        if (!demo) return
        if (repo.persons.count() > 0) return

        val people = listOf(
            Person(fullName = "اسم تجريبي واحد", category = Cat.OFFICER, rankTitle = "نقيب", department = "قسم المتابعة", idReference = "000-000"),
            Person(fullName = "اسم تجريبي اثنان", category = Cat.OFFICER, rankTitle = "ملازم أول", department = "قسم الأرشيف", idReference = "000-001"),
            Person(fullName = "اسم تجريبي ثلاثة", category = Cat.POLICE, rankTitle = "أمين شرطة", department = "قسم الشؤون الإدارية", idReference = "000-002"),
            Person(fullName = "اسم تجريبي أربعة", category = Cat.POLICE, rankTitle = "رقيب", department = "قسم المتابعة", idReference = ""),
            Person(fullName = "اسم تجريبي خمسة", category = Cat.CONSCRIPT, rankTitle = "", department = "قسم التدريب", idReference = "000-003"),
            Person(fullName = "اسم تجريبي ستة", category = Cat.CONSCRIPT, rankTitle = "", department = "قسم الأرشيف", idReference = "")
        )
        val ids = people.map { repo.persons.insert(it) }

        val today = Dates.today()
        val day = 86_400_000L
        val samples = listOf(
            Triple("تكليف بمهمة أرشفة ملفات", "متابعة أعمال الأرشفة الإدارية", Status.FOLLOWUP),
            Triple("إخطار بموعد اجتماع إداري", "حضور الاجتماع الدوري", Status.NEW),
            Triple("تسليم مستندات رسمية", "تسليم المستندات إلى القسم المختص", Status.COMPLETED),
            Triple("تكليف بمناوبة تدريبية", "جدول المناوبات للأسبوع القادم", Status.IN_PROGRESS),
            Triple("طلب بيانات إحصائية", "إعداد بيان بعدد الملفات", Status.NEW),
            Triple("ملاحظة على إجراء إداري", "مراجعة الإجراء وتصحيحه", Status.FOLLOWUP),
            Triple("إخطار بنقل داخلي", "نقل إلى قسم آخر", Status.ARCHIVED)
        )
        samples.forEachIndexed { i, (title, subject, status) ->
            val pid = ids[i % ids.size]
            val person = people[i % people.size]
            val n = Notification(
                number = repo.nextNumber(),
                title = title,
                subject = subject,
                description = "هذا نص تجريبي للوصف التفصيلي، يُستخدم لعرض شكل السجل داخل التطبيق فقط، ولا يمثل أي بيانات حقيقية.",
                dateMillis = today - i * day,
                timeMinutes = 9 * 60 + (i * 25) % 480,
                personId = pid,
                personName = person.fullName,
                category = person.category,
                rankTitle = person.rankTitle,
                department = person.department,
                method = Method.all[i % Method.all.size],
                handlerName = "مسؤول المتابعة التجريبي",
                notes = "ملاحظات تجريبية.",
                followUpDate = if (status == Status.FOLLOWUP || status == Status.IN_PROGRESS) today + (i + 1) * day else null,
                status = status
            )
            val nid = repo.notifications.insert(n)
            if (i == 0) {
                repeat(3) { k ->
                    val path = makeSampleImage(repo, k)
                    if (path != null) {
                        repo.attachments.insert(
                            Attachment(
                                notificationId = nid,
                                kind = Kind.IMAGE,
                                path = path,
                                mime = "image/jpeg",
                                caption = "صورة تجريبية رقم ${k + 1}",
                                sortOrder = k
                            )
                        )
                    }
                }
            }
            if (i < 2) {
                repo.followUps.insert(
                    FollowUp(
                        notificationId = nid,
                        note = "متابعة تجريبية أولى.",
                        response = "تم الاطلاع، وجارٍ التنفيذ.",
                        statusAfter = status,
                        followUpDate = today + day
                    )
                )
            }
        }
        repo.log("تهيئة", "النظام", 0, "إضافة بيانات تجريبية")
    }

    fun makeSampleImage(repo: Repository, index: Int): String? {
        return try {
            val w = 1200
            val h = 800
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.parseColor("#F2F4F7"))
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = Color.parseColor("#0B1F3A")
            c.drawRect(0f, 0f, w.toFloat(), 150f, p)
            p.color = Color.parseColor("#C9A227")
            c.drawRect(0f, 150f, w.toFloat(), 160f, p)
            val text = Paint(Paint.ANTI_ALIAS_FLAG)
            text.color = Color.WHITE
            text.textSize = 54f
            text.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            text.textAlign = Paint.Align.CENTER
            c.drawText("صورة تجريبية", w / 2f, 100f, text)
            text.color = Color.parseColor("#12203A")
            text.textSize = 40f
            c.drawText("نموذج مرفق رقم ${index + 1}", w / 2f, 420f, text)
            text.textSize = 30f
            text.color = Color.parseColor("#6B7A90")
            c.drawText("هذه صورة مولّدة للعرض فقط", w / 2f, 490f, text)
            val f = File(com.registry.mail.util.Files.attachDir(repo.context), "sample_${index + 1}.jpg")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            bmp.recycle()
            f.absolutePath
        } catch (t: Throwable) {
            null
        }
    }
}
