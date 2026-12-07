package com.registry.mail.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.Avatar
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.Chip
import com.registry.mail.ui.components.ConfirmDialog
import com.registry.mail.ui.components.EmptyState
import com.registry.mail.ui.components.GhostButton
import com.registry.mail.ui.components.InfoRow
import com.registry.mail.ui.components.NotificationRow
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.toast
import com.registry.mail.ui.theme.TextDark
import com.registry.mail.util.Dates
import com.registry.mail.util.Labels
import kotlinx.coroutines.launch

@Composable
fun PersonProfileScreen(nav: NavHostController, personId: Long) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val person by remember(personId) { repo.persons.byIdFlow(personId) }.collectAsState(initial = null)
    val notifications by remember(personId) { repo.personNotifications(personId) }.collectAsState(initial = emptyList())
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }

    AppScaffold(
        title = person?.fullName ?: "ملف الفرد",
        subtitle = "بيانات الفرد والإشعارات المرتبطة",
        onBack = { nav.popBackStack() },
        actions = {
            IconButton(onClick = { nav.navigate(R.personEdit(personId)) }) {
                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = Color.White)
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(6.dp))
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(Labels.initials(person?.fullName ?: ""), Labels.catColor(person?.category ?: ""), 56)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                person?.fullName ?: "",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextDark
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val p = person
                                if (p != null) {
                                    Chip(Labels.cat(p.category), Labels.catColor(p.category))
                                    if (p.archived) Chip("مؤرشف", Color(0xFF6B7A90))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    InfoRow("الرتبة", person?.rankTitle ?: "")
                    InfoRow("القسم", person?.department ?: "")
                    InfoRow("الرقم التعريفي", person?.idReference ?: "")
                    InfoRow("تاريخ التسجيل", person?.let { Dates.fmtDate(it.createdAt) } ?: "")
                    InfoRow("عدد الإشعارات", "${notifications.size}")
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        GhostButton("إشعار جديد", Icons.Default.Add) { nav.navigate(R.add(personId)) }
                    }
                    Column(Modifier.weight(1f)) {
                        GhostButton(if (person?.archived == true) "استرجاع" else "أرشفة", Icons.Default.Star) {
                            confirmArchive = true
                        }
                    }
                }
            }
            item { SectionTitle("الإشعارات المرتبطة", "${notifications.size}") }
            if (notifications.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Default.Person,
                        "لا توجد إشعارات",
                        "لم يتم تسجيل أي إشعار مرتبط بهذا الفرد بعد."
                    )
                }
            } else {
                items(notifications.size) { i ->
                    NotificationRow(notifications[i]) { nav.navigate(R.notif(notifications[i].id)) }
                }
            }
            item {
                Spacer(Modifier.height(10.dp))
                GhostButton("حذف السجل نهائيًا", Icons.Default.Delete) { confirmDelete = true }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (confirmArchive) {
        ConfirmDialog(
            "تغيير حالة السجل",
            if (person?.archived == true) "سيتم إرجاع السجل إلى القائمة النشطة."
            else "سيتم نقل السجل إلى الأرشيف مع الاحتفاظ بالإشعارات.",
            confirmText = "تأكيد",
            onConfirm = {
                scope.launch {
                    val p = person
                    if (p != null) {
                        repo.archivePerson(p, !p.archived)
                        toast(context, "تم تحديث حالة السجل")
                    }
                }
            },
            onDismiss = { confirmArchive = false }
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            "حذف السجل",
            if (notifications.isNotEmpty()) "لا يمكن حذف فرد مرتبط به إشعارات. يمكنك أرشفة السجل بدلًا من حذفه."
            else "سيتم حذف السجل نهائيًا. لا يمكن التراجع عن هذه العملية.",
            confirmText = if (notifications.isNotEmpty()) "حسنًا" else "حذف",
            destructive = notifications.isEmpty(),
            onConfirm = {
                if (notifications.isEmpty()) {
                    scope.launch {
                        val p = person
                        if (p != null) {
                            repo.persons.delete(p)
                            repo.log("حذف", "شخص", p.id, p.fullName)
                        }
                        toast(context, "تم حذف السجل")
                        nav.popBackStack()
                    }
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
