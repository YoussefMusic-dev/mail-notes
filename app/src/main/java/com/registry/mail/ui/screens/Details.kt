package com.registry.mail.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.registry.mail.data.Attachment
import com.registry.mail.data.Kind
import com.registry.mail.data.Status
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppDropdown
import com.registry.mail.ui.components.AppField
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.Chip
import com.registry.mail.ui.components.ConfirmDialog
import com.registry.mail.ui.components.DateField
import com.registry.mail.ui.components.GhostButton
import com.registry.mail.ui.components.InfoRow
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.toast
import com.registry.mail.ui.theme.LineColor
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextDark
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Dates
import com.registry.mail.util.Labels
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun NotificationDetailsScreen(nav: NavHostController, id: Long) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val n by remember(id) { repo.notifications.byIdFlow(id) }.collectAsState(initial = null)
    val attachments by remember(id) { repo.attachments.forNotification(id) }.collectAsState(initial = emptyList())
    val followUps by remember(id) { repo.followUps.forNotification(id) }.collectAsState(initial = emptyList())
    var showFollowUp by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }

    AppScaffold(
        title = "تفاصيل الإشعار",
        subtitle = n?.number ?: "",
        onBack = { nav.popBackStack() },
        actions = {
            IconButton(onClick = { nav.navigate(R.edit(id)) }) {
                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = Color.White)
            }
            IconButton(onClick = { showExport = true }) {
                Icon(Icons.Default.Share, contentDescription = "تصدير", tint = Color.White)
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color.White)
            }
        }
    ) { pad ->
        val item = n
        if (item == null) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text("جاري التحميل...", color = TextMuted)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Spacer(Modifier.height(6.dp))
                    CardBox {
                        Text(item.title, style = MaterialTheme.typography.titleLarge, color = TextDark)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip(Labels.status(item.status), Labels.statusColor(item.status))
                            Chip(Labels.cat(item.category), Labels.catColor(item.category))
                        }
                        Spacer(Modifier.height(10.dp))
                        InfoRow("رقم الإشعار", item.number)
                        InfoRow("التاريخ", Dates.fmtDate(item.dateMillis))
                        InfoRow("الوقت", Dates.fmtTime(item.timeMinutes))
                        InfoRow("التاريخ الهجري", Dates.fmtHijri(item.dateMillis))
                    }
                }
                item {
                    CardBox {
                        SectionTitle("بيانات الشخص")
                        InfoRow("الاسم", item.personName)
                        InfoRow("التصنيف", Labels.cat(item.category))
                        InfoRow("الرتبة", item.rankTitle)
                        InfoRow("القسم", item.department)
                    }
                }
                item {
                    CardBox {
                        SectionTitle("تفاصيل الإشعار")
                        InfoRow("الموضوع", item.subject)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            item.description.ifBlank { "لا يوجد وصف" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (item.description.isBlank()) TextMuted else TextDark
                        )
                        Spacer(Modifier.height(10.dp))
                        InfoRow("طريقة الإشعار", Labels.method(item.method))
                        InfoRow("المسؤول", item.handlerName)
                        InfoRow("ملاحظات", item.notes)
                        InfoRow("تاريخ المتابعة", item.followUpDate?.let { Dates.fmtDate(it) } ?: "")
                    }
                }
                item {
                    CardBox {
                        SectionTitle("المرفقات", "${attachments.size}")
                        if (attachments.isEmpty()) {
                            Text("لا توجد مرفقات", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        } else {
                            AttachmentGrid(attachments) { index -> nav.navigate(R.gallery(id, index)) }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            GhostButton("إضافة متابعة", Icons.Default.Add) { showFollowUp = true }
                        }
                        Column(Modifier.weight(1f)) {
                            GhostButton("تصدير ومشاركة", Icons.Default.Share) { showExport = true }
                        }
                    }
                }
                item {
                    CardBox {
                        SectionTitle("سجل المتابعة", "${followUps.size}")
                        if (followUps.isEmpty()) {
                            Text("لم تُسجل متابعات بعد.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        } else {
                            Column {
                                followUps.sortedByDescending { it.ts }.forEach { f ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                        Box(
                                            Modifier
                                                .padding(top = 4.dp)
                                                .size(10.dp)
                                                .background(
                                                    Labels.statusColor(f.statusAfter.ifBlank { item.status }),
                                                    CircleShape
                                                )
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                Dates.fmtDateTime(f.ts),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                            if (f.note.isNotBlank()) {
                                                Text(f.note, style = MaterialTheme.typography.bodyMedium, color = TextDark)
                                            }
                                            if (f.response.isNotBlank()) {
                                                Text(
                                                    "الرد: ${f.response}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextMuted
                                                )
                                            }
                                            if (f.statusAfter.isNotBlank()) {
                                                Spacer(Modifier.height(3.dp))
                                                Chip(Labels.status(f.statusAfter), Labels.statusColor(f.statusAfter))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showFollowUp) {
        FollowUpDialog(
            currentStatus = n?.status ?: Status.NEW,
            onDismiss = { showFollowUp = false },
            onSave = { note, response, st, date ->
                scope.launch {
                    repo.addFollowUp(id, note, response, st, date)
                    toast(context, "تمت إضافة المتابعة")
                }
                showFollowUp = false
            }
        )
    }

    if (showExport) {
        ExportDialog(notificationId = id, onDismiss = { showExport = false })
    }

    if (confirmDelete) {
        ConfirmDialog(
            "حذف الإشعار",
            "سيتم حذف الإشعار وكل مرفقاته نهائيًا. لا يمكن التراجع.",
            confirmText = "حذف",
            destructive = true,
            onConfirm = {
                scope.launch {
                    repo.deleteNotification(id)
                    toast(context, "تم حذف الإشعار")
                    nav.popBackStack()
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
fun AttachmentGrid(attachments: List<Attachment>, onClick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        attachments.chunked(3).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { colIndex, a ->
                    val index = rowIndex * 3 + colIndex
                    Box(Modifier.weight(1f)) {
                        if (a.kind == Kind.IMAGE) {
                            AsyncImage(
                                model = File(a.path),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, LineColor, RoundedCornerShape(12.dp))
                                    .clickable { onClick(index) }
                            )
                        } else {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .background(Navy.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                                    .clickable { onClick(index) }
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.List, contentDescription = null, tint = Navy)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    File(a.path).name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (a.caption.isNotBlank()) {
                            Text(
                                a.caption,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun FollowUpDialog(
    currentStatus: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long?) -> Unit
) {
    var note by remember { mutableStateOf("") }
    var response by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(currentStatus) }
    var date by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة متابعة") },
        text = {
            Column {
                AppField(note, { note = it }, "ملاحظة المتابعة", "ما تم إجراؤه", singleLine = false, minLines = 2)
                Spacer(Modifier.height(8.dp))
                AppField(response, { response = it }, "الرد / النتيجة", "رد الجهة أو الشخص", singleLine = false, minLines = 2)
                Spacer(Modifier.height(8.dp))
                AppDropdown("الحالة بعد المتابعة", status, Status.all.map { it to Labels.status(it) }, { status = it })
                Spacer(Modifier.height(8.dp))
                DateField("تاريخ المتابعة القادمة", date) { date = it }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(note, response, status, date) }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
