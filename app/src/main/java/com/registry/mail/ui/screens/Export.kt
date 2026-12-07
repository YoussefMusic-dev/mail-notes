package com.registry.mail.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.registry.mail.data.ListItem
import com.registry.mail.data.Status
import com.registry.mail.export.ExportManager
import com.registry.mail.nav.LocalRepo
import com.registry.mail.ui.components.AppDropdown
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.DateField
import com.registry.mail.ui.components.GhostButton
import com.registry.mail.ui.components.PrimaryButton
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.toast
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Dates
import com.registry.mail.util.Labels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FormatChips(selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExportManager.formats.forEach { f ->
            Box(
                Modifier
                    .weight(1f)
                    .background(
                        if (selected == f) Navy else MaterialTheme.colorScheme.surface,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(f) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    f,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected == f) Color.White else Navy
                )
            }
        }
    }
}

@Composable
fun ExportDialog(notificationId: Long, onDismiss: () -> Unit) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var format by remember { mutableStateOf(repo.prefs.current.defaultFormat) }
    var includeImages by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ExportManager.Out?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصدير الإشعار") },
        text = {
            Column {
                if (result == null) {
                    Text("اختر صيغة الملف", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    Spacer(Modifier.height(8.dp))
                    FormatChips(format) { format = it }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("تضمين الصور المرفقة", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = includeImages, onCheckedChange = { includeImages = it })
                    }
                    if (busy) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.height(18.dp), color = Navy)
                            Spacer(Modifier.height(8.dp))
                            Text(" جاري إنشاء الملف...", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                    }
                } else {
                    Text("تم إنشاء الملف بنجاح", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(result!!.file.name, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        },
        confirmButton = {
            if (result == null) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val n = repo.notifications.byId(notificationId)
                            if (n == null) {
                                busy = false
                                return@launch
                            }
                            val atts = repo.attachments.forNotificationOnce(notificationId)
                            val fups = repo.followUps.forNotification(notificationId).first()
                            val appName = repo.prefs.current.appName
                            val out = withContext(Dispatchers.IO) {
                                ExportManager.notificationExport(
                                    context, appName, n, atts, fups, format, includeImages
                                )
                            }
                            repo.log("تصدير", "إشعار", notificationId, "تصدير ${format}")
                            result = out
                            busy = false
                        }
                    }
                ) { Text("إنشاء الملف") }
            } else {
                Row {
                    TextButton(onClick = {
                        ExportManager.saveToDevice(context, result!!)
                        toast(context, "تم الحفظ على الجهاز")
                    }) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Text(" حفظ")
                    }
                    TextButton(onClick = {
                        ExportManager.share(context, result!!)
                    }) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Text(" مشاركة")
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (result == null) "إلغاء" else "تم") } }
    )
}

@Composable
fun ExportScreen(nav: NavHostController) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf("notifications") }
    var format by remember { mutableStateOf(repo.prefs.current.defaultFormat) }
    var includeImages by remember { mutableStateOf(true) }
    var from by remember { mutableStateOf<Long?>(null) }
    var to by remember { mutableStateOf<Long?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ExportManager.Out?>(null) }

    val appName = repo.prefs.current.appName

    AppScaffold(title = "التصدير والمشاركة", subtitle = "PDF · XLSX · PNG · JPG") { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(6.dp))
                CardBox {
                    SectionTitle("ماذا تريد تصديره؟")
                    AppDropdown(
                        "المحتوى",
                        source,
                        listOf(
                            "notifications" to "سجل الإشعارات",
                            "personnel" to "قاعدة بيانات الأفراد",
                            "stats" to "إحصائيات عامة"
                        ),
                        { source = it }
                    )
                    if (source == "notifications") {
                        Spacer(Modifier.height(8.dp))
                        AppDropdown(
                            "الحالة",
                            status ?: "",
                            listOf("" to "كل الحالات") + Status.all.map { it to Labels.status(it) },
                            { status = it.ifBlank { null } }
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { DateField("من تاريخ", from) { from = it } }
                            Box(Modifier.weight(1f)) { DateField("إلى تاريخ", to) { to = it } }
                        }
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("صيغة الملف")
                    FormatChips(format) { format = it }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        when (format) {
                            ExportManager.XLSX -> "ملف Excel يفتح في أي تطبيق جداول."
                            ExportManager.PNG, ExportManager.JPG -> "صورة عالية الدقة مناسبة للمشاركة السريعة."
                            else -> "ملف PDF منسق بالعربية، مناسب للطباعة والأرشفة."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
            item {
                CardBox {
                    SectionTitle("خيارات")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "تضمين الصور المرفقة (عند تصدير إشعار مفرد)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = includeImages, onCheckedChange = { includeImages = it })
                    }
                }
            }
            item {
                PrimaryButton("إنشاء الملف", Icons.Default.Check, enabled = !busy) {
                    busy = true
                    result = null
                    scope.launch {
                        try {
                            val out = withContext(Dispatchers.IO) {
                                when (source) {
                                    "personnel" -> {
                                        val all = repo.persons.list(true, null, null, null).first()
                                        ExportManager.personnelExport(context, appName, all, format)
                                    }
                                    "stats" -> {
                                        val pairs = mutableListOf<Pair<String, Int>>()
                                        repo.notifications.byStatus().forEach {
                                            pairs.add(Labels.status(it.status) to it.c)
                                        }
                                        ExportManager.statsExport(
                                            context, appName, "إحصائيات الإشعارات", pairs, format
                                        )
                                    }
                                    else -> {
                                        val items = repo.notifications.list(
                                            from, to?.let { it + 86_399_999L }, null, status, null, null, null, null, 1000
                                        ).first()
                                        ExportManager.listExport(
                                            context, appName, "سجل الإشعارات", items, format
                                        )
                                    }
                                }
                            }
                            repo.log("تصدير", "تقرير", 0, "تصدير ${format} - ${source}")
                            result = out
                        } catch (t: Throwable) {
                            toast(context, "تعذر إنشاء الملف: ${t.message}")
                        } finally {
                            busy = false
                        }
                    }
                }
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp), color = Navy)
                        Text("  جاري الإنشاء...", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
            item {
                result?.let { out ->
                    CardBox {
                        SectionTitle("الملف جاهز")
                        Text(out.file.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            com.registry.mail.util.Labels.fileSize(out.file.length()),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                GhostButton("حفظ على الجهاز", Icons.Default.Check) {
                                    val where = ExportManager.saveToDevice(context, out)
                                    toast(context, if (where != null) "تم الحفظ في $where" else "تعذر الحفظ")
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                GhostButton("مشاركة", Icons.Default.Share) {
                                    ExportManager.share(context, out)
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
