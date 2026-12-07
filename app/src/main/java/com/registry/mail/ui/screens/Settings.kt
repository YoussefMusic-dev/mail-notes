package com.registry.mail.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavHostController
import com.registry.mail.data.AuditEntry
import com.registry.mail.export.ExportManager
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.security.Biometrics
import com.registry.mail.security.Pin
import com.registry.mail.ui.components.AppField
import com.registry.mail.ui.components.AppLogo
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.GhostButton
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.toast
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextDark
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(nav: NavHostController, activity: FragmentActivity) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by repo.prefs.state.collectAsState()
    var showName by remember { mutableStateOf(false) }
    var showPin by remember { mutableStateOf(false) }
    var showAudit by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showFormats by remember { mutableStateOf(false) }
    var showAutoLock by remember { mutableStateOf(false) }
    var showBackupDays by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val target = File(context.filesDir, "app_logo.img")
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { input.copyTo(it) }
                        }
                    }
                    repo.prefs.setLogoPath(target.absolutePath)
                    toast(context, "تم تحديث الشعار")
                } catch (t: Throwable) {
                    toast(context, "تعذر تحديث الشعار")
                }
            }
        }
    }

    AppScaffold(title = "الإعدادات", subtitle = "تخصيص التطبيق والأمان") { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(6.dp))
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppLogo(64.dp, settings.logoPath)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(settings.appName, style = MaterialTheme.typography.titleMedium, color = TextDark)
                            Text("الإصدار 1.0.0", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        TextButton(onClick = { showName = true }) { Text("تعديل الاسم") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            GhostButton("تغيير الشعار", Icons.Default.Star) {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            GhostButton("الشعار الافتراضي", Icons.Default.Refresh) {
                                repo.prefs.setLogoPath("")
                                toast(context, "تمت استعادة الشعار الافتراضي")
                            }
                        }
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("الأمان")
                    SettingRow("رمز الدخول", "تغيير رمز الدخول المكوّن من ٤ أرقام", Icons.Default.Lock) {
                        showPin = true
                    }
                    SettingRow(
                        "الدخول بالبصمة",
                        if (Biometrics.available(activity)) "استخدام البصمة أو قفل الجهاز"
                        else "غير متاح على هذا الجهاز",
                        Icons.Default.Lock,
                        trailing = {
                            Switch(
                                checked = settings.biometric && Biometrics.available(activity),
                                enabled = Biometrics.available(activity),
                                onCheckedChange = { repo.prefs.setBiometric(it) }
                            )
                        }
                    )
                    SettingRow(
                        "القفل التلقائي",
                        when (settings.autoLockMinutes) {
                            0 -> "معطّل"
                            1 -> "بعد دقيقة"
                            2 -> "بعد دقيقتين"
                            5 -> "بعد ٥ دقائق"
                            10 -> "بعد ١٠ دقائق"
                            else -> "بعد ٣٠ دقيقة"
                        },
                        Icons.Default.Lock
                    ) { showAutoLock = true }
                }
            }
            item {
                CardBox {
                    SectionTitle("المظهر والتصدير")
                    SettingRow(
                        "الوضع الليلي",
                        "خلفية داكنة مناسبة للإضاءة المنخفضة",
                        Icons.Default.Settings,
                        trailing = {
                            Switch(checked = settings.darkTheme, onCheckedChange = { repo.prefs.setDarkTheme(it) })
                        }
                    )
                    SettingRow("صيغة التصدير الافتراضية", settings.defaultFormat, Icons.Default.Add) {
                        showFormats = true
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("القوائم والتذكيرات")
                    SettingRow("إدارة الأقسام والرتب", "إضافة وتعديل الأقسام والرتب الوظيفية", Icons.Default.Add) {
                        nav.navigate(R.LISTS)
                    }
                    SettingRow(
                        "تذكيرات المتابعة",
                        "تنبيه يومي بالمتابعات المستحقة",
                        Icons.Default.Refresh,
                        trailing = {
                            Switch(checked = settings.remindersEnabled, onCheckedChange = { repo.prefs.setReminders(it) })
                        }
                    )
                    SettingRow(
                        "تذكير النسخ الاحتياطي",
                        when (settings.backupReminderDays) {
                            0 -> "معطّل"
                            3 -> "كل ٣ أيام"
                            7 -> "كل أسبوع"
                            30 -> "كل شهر"
                            else -> "كل ${settings.backupReminderDays} يوم"
                        },
                        Icons.Default.Refresh
                    ) { showBackupDays = true }
                    SettingRow("النسخ الاحتياطي", "إنشاء واستعادة النسخ المشفّرة", Icons.Default.Refresh) {
                        nav.navigate(R.BACKUP)
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("سجل التغييرات")
                    SettingRow("سجل العمليات", "مراجعة آخر العمليات الإدارية على النظام", Icons.Default.Refresh) {
                        showAudit = true
                    }
                    SettingRow("بيانات تجريبية", "إضافة بيانات تجريبية للعرض فقط", Icons.Default.Add) {
                        scope.launch {
                            repo.addSampleData()
                            toast(context, "تمت إضافة بيانات تجريبية")
                        }
                    }
                    SettingRow("عن التطبيق", "المعلومات والإحصاءات", Icons.Default.KeyboardArrowLeft) { showAbout = true }
                }
            }
            item {
                GhostButton("قفل التطبيق الآن", Icons.Default.Lock) {
                    toast(context, "سيُطلب رمز الدخول عند العودة")
                    activity.recreate()
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showName) {
        var value by remember { mutableStateOf(settings.appName) }
        AlertDialog(
            onDismissRequest = { showName = false },
            title = { Text("اسم التطبيق") },
            text = {
                AppField(value, { value = it }, "الاسم المعروض داخل التطبيق", "Outlook mail")
            },
            confirmButton = {
                TextButton(onClick = {
                    if (value.isNotBlank()) repo.prefs.setAppName(value.trim())
                    showName = false
                    toast(context, "تم تحديث الاسم")
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showName = false }) { Text("إلغاء") } }
        )
    }

    if (showPin) {
        var p1 by remember { mutableStateOf("") }
        var p2 by remember { mutableStateOf("") }
        var error by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPin = false },
            title = { Text("تغيير رمز الدخول") },
            text = {
                Column {
                    AppField(
                        p1, { p1 = it; error = "" }, "الرمز الجديد", "٤ أرقام",
                        keyboardType = KeyboardType.NumberPassword
                    )
                    Spacer(Modifier.height(8.dp))
                    AppField(
                        p2, { p2 = it; error = "" }, "تأكيد الرمز", "أعد إدخال الرمز",
                        keyboardType = KeyboardType.NumberPassword
                    )
                    if (error.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(error, color = Color(0xFFB3261E), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        p1.length != 4 || !p1.all { it.isDigit() } -> error = "الرمز يجب أن يكون ٤ أرقام"
                        p1 != p2 -> error = "الرمزان غير متطابقين"
                        else -> {
                            val salt = Pin.newSalt()
                            repo.prefs.savePin(Pin.hash(p1, salt), salt)
                            showPin = false
                            toast(context, "تم تغيير رمز الدخول")
                        }
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showPin = false }) { Text("إلغاء") } }
        )
    }

    if (showFormats) {
        AlertDialog(
            onDismissRequest = { showFormats = false },
            title = { Text("صيغة التصدير الافتراضية") },
            text = {
                Column {
                    ExportManager.formats.forEach { f ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    repo.prefs.setDefaultFormat(f)
                                    showFormats = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                f,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (settings.defaultFormat == f) Navy else TextDark
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFormats = false }) { Text("تم") } }
        )
    }

    if (showAutoLock) {
        val options = listOf(0 to "معطّل", 1 to "دقيقة", 2 to "دقيقتان", 5 to "٥ دقائق", 10 to "١٠ دقائق", 30 to "٣٠ دقيقة")
        AlertDialog(
            onDismissRequest = { showAutoLock = false },
            title = { Text("القفل التلقائي") },
            text = {
                Column {
                    options.forEach { (v, label) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    repo.prefs.setAutoLock(v)
                                    showAutoLock = false
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAutoLock = false }) { Text("تم") } }
        )
    }

    if (showBackupDays) {
        val options = listOf(0 to "معطّل", 3 to "كل ٣ أيام", 7 to "كل أسبوع", 30 to "كل شهر")
        AlertDialog(
            onDismissRequest = { showBackupDays = false },
            title = { Text("تذكير النسخ الاحتياطي") },
            text = {
                Column {
                    options.forEach { (v, label) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    repo.prefs.setBackupDays(v)
                                    showBackupDays = false
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBackupDays = false }) { Text("تم") } }
        )
    }

    if (showAudit) {
        var entries by remember { mutableStateOf<List<AuditEntry>>(emptyList()) }
        LaunchedEffect(Unit) { entries = repo.audit.allOnce().take(100) }
        AlertDialog(
            onDismissRequest = { showAudit = false },
            title = { Text("سجل العمليات") },
            text = {
                Column(Modifier.height(380.dp).verticalScroll(rememberScrollState())) {
                    if (entries.isEmpty()) Text("لا توجد عمليات مسجلة", color = TextMuted)
                    entries.forEach { e ->
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Text(
                                "${e.action} · ${e.entity}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Navy
                            )
                            Text(e.details, style = MaterialTheme.typography.bodySmall, color = TextDark)
                            Text(
                                Dates.fmtDateTime(e.ts),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAudit = false }) { Text("تم") } }
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("عن التطبيق") },
            text = {
                Column {
                    Text(settings.appName, style = MaterialTheme.typography.titleMedium)
                    Text("الإصدار 1.0.0", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "تطبيق لإدارة وتوثيق الإشعارات والتكليفات الإدارية، يعمل بالكامل دون اتصال بالإنترنت، وتُخزَّن جميع البيانات محليًا على الجهاز.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "جميع البيانات مشفّرة على الجهاز، والنسخ الاحتياطي محمي بكلمة مرور.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("تم") } }
        )
    }
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Navy, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextDark)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null, tint = TextMuted)
        }
    }
}
