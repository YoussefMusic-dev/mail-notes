package com.registry.mail.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.registry.mail.backup.BackupManager
import com.registry.mail.export.ExportManager
import com.registry.mail.nav.LocalRepo
import com.registry.mail.ui.components.AppField
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.ConfirmDialog
import com.registry.mail.ui.components.EmptyState
import com.registry.mail.ui.components.GhostButton
import com.registry.mail.ui.components.PrimaryButton
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.toast
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.Ok
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Dates
import com.registry.mail.util.Labels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun BackupScreen(nav: NavHostController) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backups by remember { mutableStateOf(BackupManager.list(context)) }
    var showCreate by remember { mutableStateOf(false) }
    var restoreTarget by remember { mutableStateOf<BackupManager.Info?>(null) }
    var deleteTarget by remember { mutableStateOf<BackupManager.Info?>(null) }
    var busy by remember { mutableStateOf(false) }
    val lastBackup = repo.prefs.current.lastBackupAt

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val name = "imported_${System.currentTimeMillis()}.rgr"
                    val target = File(com.registry.mail.util.Files.backupDir(context), name)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { input.copyTo(it) }
                        }
                    }
                    backups = BackupManager.list(context)
                    restoreTarget = BackupManager.Info(target, target.length(), target.lastModified(), target.name)
                } catch (t: Throwable) {
                    toast(context, "تعذر استيراد الملف")
                }
            }
        }
    }

    AppScaffold(
        title = "النسخ الاحتياطي",
        subtitle = "نسخ مشفّرة محليًا",
        onBack = { nav.popBackStack() }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(6.dp))
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Ok)
                        Spacer(Modifier.size(10.dp))
                        Column {
                            Text("نسخة مشفّرة بالكامل", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "تُشفَّر قاعدة البيانات والمرفقات بكلمة مرور تختارها أنت، ولا تُرسل إلى أي خدمة خارجية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (lastBackup > 0) "آخر نسخة: ${Dates.fmtDateTime(lastBackup)}"
                        else "لم يتم إنشاء نسخة احتياطية بعد",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lastBackup > 0) Ok else Gold
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        PrimaryButton("نسخة جديدة", Icons.Default.Refresh, enabled = !busy) { showCreate = true }
                    }
                    Column(Modifier.weight(1f)) {
                        GhostButton("استيراد ملف", Icons.Default.Add) {
                            importLauncher.launch(arrayOf("*/*"))
                        }
                    }
                }
            }
            if (busy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Navy)
                        Text("  جاري تنفيذ العملية...", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
            item { SectionTitle("النسخ المحفوظة", "${backups.size}") }
            if (backups.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Default.Refresh,
                        "لا توجد نسخ احتياطية",
                        "أنشئ نسخة مشفّرة للاحتفاظ ببياناتك واستعادتها عند الحاجة."
                    )
                }
            } else {
                items(backups.size) { i ->
                    val b = backups[i]
                    CardBox {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Navy)
                            Spacer(Modifier.size(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    Dates.fmtDateTime(b.date),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    Labels.fileSize(b.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            IconButton(onClick = { restoreTarget = b }) {
                                Icon(Icons.Default.Refresh, contentDescription = "استعادة", tint = Navy)
                            }
                            IconButton(onClick = {
                                ExportManager.share(
                                    context,
                                    ExportManager.Out(File(b.file.absolutePath), "application/octet-stream")
                                )
                            }) {
                                Icon(Icons.Default.Share, contentDescription = "مشاركة", tint = Navy)
                            }
                            IconButton(onClick = { deleteTarget = b }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color(0xFFB3261E))
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "ملاحظة: احتفظ بكلمة مرور النسخة في مكان آمن. لا يمكن استعادة النسخة بدونها، ولا يمكن استرجاع الكلمة إذا فُقدت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showCreate) {
        PassphraseDialog(
            title = "إنشاء نسخة احتياطية",
            confirmLabel = "إنشاء النسخة",
            requireConfirm = true,
            onDismiss = { showCreate = false },
            onConfirm = { pass ->
                showCreate = false
                busy = true
                scope.launch {
                    try {
                        val file = withContext(Dispatchers.IO) {
                            BackupManager.create(context, repo, pass)
                        }
                        repo.prefs.setLastBackup(System.currentTimeMillis())
                        repo.log("نسخ احتياطي", "النظام", 0, "إنشاء نسخة: ${file.name}")
                        backups = BackupManager.list(context)
                        toast(context, "تم إنشاء النسخة: ${file.name}")
                    } catch (t: Throwable) {
                        toast(context, "تعذر إنشاء النسخة: ${t.message}")
                    } finally {
                        busy = false
                    }
                }
            }
        )
    }

    restoreTarget?.let { target ->
        PassphraseDialog(
            title = "استعادة النسخة",
            confirmLabel = "استعادة",
            requireConfirm = false,
            warning = "سيتم استبدال البيانات الحالية ببيانات النسخة. تأكد من وجود نسخة حديثة قبل المتابعة.",
            onDismiss = { restoreTarget = null },
            onConfirm = { pass ->
                restoreTarget = null
                busy = true
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        val valid = BackupManager.verify(target.file, pass)
                        if (!valid) false else BackupManager.restore(context, target.file, pass)
                    }
                    busy = false
                    if (ok) {
                        toast(context, "تمت الاستعادة، سيتم إعادة تشغيل التطبيق")
                        BackupManager.restart(context)
                    } else {
                        toast(context, "كلمة المرور غير صحيحة أو الملف تالف")
                    }
                }
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            "حذف النسخة",
            "سيتم حذف ملف النسخة الاحتياطية نهائيًا.",
            confirmText = "حذف",
            destructive = true,
            onConfirm = {
                target.file.delete()
                backups = BackupManager.list(context)
                toast(context, "تم حذف النسخة")
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun PassphraseDialog(
    title: String,
    confirmLabel: String,
    requireConfirm: Boolean,
    warning: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (warning.isNotBlank()) {
                    Text(warning, style = MaterialTheme.typography.bodySmall, color = Gold)
                    Spacer(Modifier.height(8.dp))
                }
                AppField(
                    pass, { pass = it; error = "" },
                    "كلمة مرور النسخة",
                    "٦ أحرف على الأقل",
                    keyboardType = KeyboardType.Password
                )
                if (requireConfirm) {
                    Spacer(Modifier.height(8.dp))
                    AppField(
                        confirm, { confirm = it; error = "" },
                        "تأكيد كلمة المرور",
                        "أعد إدخال كلمة المرور",
                        keyboardType = KeyboardType.Password
                    )
                }
                if (error.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB3261E))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    pass.length < 6 -> error = "كلمة المرور قصيرة جدًا"
                    requireConfirm && pass != confirm -> error = "الكلمتان غير متطابقتين"
                    else -> onConfirm(pass)
                }
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
