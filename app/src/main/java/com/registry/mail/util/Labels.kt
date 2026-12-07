package com.registry.mail.util

import androidx.compose.ui.graphics.Color
import com.registry.mail.data.Cat
import com.registry.mail.data.Method
import com.registry.mail.data.Status
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.Navy

object Labels {
    fun cat(c: String): String = when (c) {
        Cat.OFFICER -> "ضابط"
        Cat.POLICE -> "فرد شرطة"
        Cat.CONSCRIPT -> "مجند"
        else -> c
    }

    fun catListLabel(c: String): String = when (c) {
        Cat.OFFICER -> "الضباط"
        Cat.POLICE -> "أفراد الشرطة"
        Cat.CONSCRIPT -> "المجندون"
        else -> c
    }

    fun method(m: String): String = when (m) {
        Method.VERBAL -> "شفوي"
        Method.WRITTEN -> "مكتوب"
        Method.OFFICIAL -> "مستند رسمي"
        Method.OTHER -> "أخرى"
        else -> m
    }

    fun status(s: String): String = when (s) {
        Status.NEW -> "جديد"
        Status.FOLLOWUP -> "تحت المتابعة"
        Status.IN_PROGRESS -> "قيد التنفيذ"
        Status.COMPLETED -> "مكتمل"
        Status.ARCHIVED -> "مؤرشف"
        else -> s
    }

    fun statusColor(s: String): Color = when (s) {
        Status.NEW -> Color(0xFF1E6FD9)
        Status.FOLLOWUP -> Color(0xFFB8860B)
        Status.IN_PROGRESS -> Color(0xFF7A4FBF)
        Status.COMPLETED -> Color(0xFF1E7B4F)
        Status.ARCHIVED -> Color(0xFF6B7A90)
        else -> Navy
    }

    fun catColor(c: String): Color = when (c) {
        Cat.OFFICER -> Color(0xFF14315A)
        Cat.POLICE -> Color(0xFF0F6B5C)
        Cat.CONSCRIPT -> Color(0xFF8A5A12)
        else -> Gold
    }

    fun initials(name: String): String {
        val clean = name.trim()
        if (clean.isEmpty()) return "؟"
        val parts = clean.split(" ").filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
            else -> clean.take(2)
        }
    }

    fun fileSize(bytes: Long): String = when {
        bytes >= 1_048_576 -> String.format("%.1f م.ب", bytes / 1_048_576.0)
        bytes >= 1024 -> "${bytes / 1024} ك.ب"
        else -> "$bytes بايت"
    }
}
