package com.registry.mail.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.registry.mail.data.KeyCount
import com.registry.mail.data.PersonCount
import com.registry.mail.data.StatusCount
import com.registry.mail.export.ExportManager
import com.registry.mail.nav.LocalRepo
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.BarRow
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.ColumnChart
import com.registry.mail.ui.components.GhostButton
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.StatTile
import com.registry.mail.ui.components.toast
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.Ok
import com.registry.mail.ui.theme.TextDark
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Dates
import com.registry.mail.util.Labels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReportsScreen(nav: NavHostController) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var period by remember { mutableStateOf("all") }
    var total by remember { mutableStateOf(0) }
    var byStatus by remember { mutableStateOf<List<StatusCount>>(emptyList()) }
    var byCategory by remember { mutableStateOf<List<KeyCount>>(emptyList()) }
    var byDept by remember { mutableStateOf<List<KeyCount>>(emptyList()) }
    var byMethod by remember { mutableStateOf<List<KeyCount>>(emptyList()) }
    var byMonth by remember { mutableStateOf<List<KeyCount>>(emptyList()) }
    var topPersons by remember { mutableStateOf<List<PersonCount>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    val from: Long? = when (period) {
        "month" -> Dates.monthStart(0)
        "30" -> Dates.today() - 30L * 86_400_000L
        "year" -> Dates.monthStart(11)
        else -> null
    }
    val to: Long? = null

    LaunchedEffect(period) {
        total = repo.notifications.countInRange(from, to)
        byStatus = repo.notifications.byStatus()
        byCategory = repo.notifications.byCategory(from, to)
        byDept = repo.notifications.byDepartment(from, to)
        byMethod = repo.notifications.byMethod(from, to)
        byMonth = repo.notifications.byMonth(from, to)
        topPersons = repo.notifications.topPersons(from, to, 5)
    }

    AppScaffold(title = "التقارير والإحصائيات", subtitle = "نظرة تحليلية على السجل") { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val periods = listOf(
                        "all" to "الكل",
                        "month" to "هذا الشهر",
                        "30" to "آخر ٣٠ يومًا",
                        "year" to "هذا العام"
                    )
                    items(periods.size) { i ->
                        val (key, label) = periods[i]
                        FilterChip(
                            selected = period == key,
                            onClick = { period = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Navy,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("إجمالي الإشعارات", "$total", Icons.Default.List, Navy, Modifier.weight(1f))
                    StatTile(
                        "المكتملة",
                        "${byStatus.firstOrNull { it.status == com.registry.mail.data.Status.COMPLETED }?.c ?: 0}",
                        Icons.Default.CheckCircle, Ok, Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val pending = byStatus.filter {
                        it.status in com.registry.mail.data.Status.active
                    }.sumOf { it.c }
                    StatTile("قيد المتابعة", "$pending", Icons.Default.Info, Color(0xFFB8860B), Modifier.weight(1f))
                    StatTile(
                        "أفراد مسجلون",
                        "${byDept.sumOf { it.c }}",
                        Icons.Default.List, Color(0xFF7A4FBF), Modifier.weight(1f)
                    )
                }
            }
            item {
                CardBox {
                    SectionTitle("الإشعارات حسب الحالة")
                    val max = (byStatus.maxOfOrNull { it.c } ?: 1).coerceAtLeast(1)
                    byStatus.forEach {
                        BarRow(Labels.status(it.status), it.c, max, Labels.statusColor(it.status))
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("حسب تصنيف الأفراد")
                    val max = (byCategory.maxOfOrNull { it.c } ?: 1).coerceAtLeast(1)
                    byCategory.forEach { BarRow(Labels.cat(it.keyName), it.c, max, Labels.catColor(it.keyName)) }
                    if (byCategory.isEmpty()) Text("لا توجد بيانات", color = TextMuted)
                }
            }
            item {
                CardBox {
                    SectionTitle("حسب طريقة الإشعار")
                    val max = (byMethod.maxOfOrNull { it.c } ?: 1).coerceAtLeast(1)
                    byMethod.forEach { BarRow(Labels.method(it.keyName), it.c, max, Navy) }
                    if (byMethod.isEmpty()) Text("لا توجد بيانات", color = TextMuted)
                }
            }
            item {
                CardBox {
                    SectionTitle("حسب القسم")
                    val max = (byDept.maxOfOrNull { it.c } ?: 1).coerceAtLeast(1)
                    byDept.take(6).forEach { BarRow(it.keyName, it.c, max, Gold) }
                    if (byDept.isEmpty()) Text("لا توجد بيانات", color = TextMuted)
                }
            }
            item {
                CardBox {
                    SectionTitle("التوزيع الشهري")
                    ColumnChart(byMonth.takeLast(6).map { Dates.monthLabel(it.keyName) to it.c })
                    if (byMonth.isEmpty()) Text("لا توجد بيانات", color = TextMuted)
                }
            }
            item {
                CardBox {
                    SectionTitle("الأكثر تكليفًا")
                    if (topPersons.isEmpty()) {
                        Text("لا توجد بيانات", color = TextMuted)
                    } else {
                        val max = (topPersons.maxOfOrNull { it.c } ?: 1).coerceAtLeast(1)
                        topPersons.forEach { BarRow(it.name, it.c, max, Color(0xFF0F6B5C)) }
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("تصدير التقرير")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            GhostButton("PDF", Icons.Default.Check, enabled = !busy) {
                                busy = true
                                scope.launch {
                                    val pairs = byStatus.map { Labels.status(it.status) to it.c }
                                    val out = withContext(Dispatchers.IO) {
                                        ExportManager.statsExport(
                                            context, repo.prefs.current.appName,
                                            "تقرير الإشعارات", pairs, ExportManager.PDF
                                        )
                                    }
                                    repo.log("تصدير", "تقرير", 0, "تقرير إحصائي PDF")
                                    ExportManager.share(context, out)
                                    busy = false
                                }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            GhostButton("Excel", Icons.Default.Check, enabled = !busy) {
                                busy = true
                                scope.launch {
                                    val pairs = byStatus.map { Labels.status(it.status) to it.c }
                                    val out = withContext(Dispatchers.IO) {
                                        ExportManager.statsExport(
                                            context, repo.prefs.current.appName,
                                            "تقرير الإشعارات", pairs, ExportManager.XLSX
                                        )
                                    }
                                    repo.log("تصدير", "تقرير", 0, "تقرير إحصائي XLSX")
                                    ExportManager.share(context, out)
                                    busy = false
                                }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            GhostButton("صورة", Icons.Default.Check, enabled = !busy) {
                                busy = true
                                scope.launch {
                                    val pairs = byStatus.map { Labels.status(it.status) to it.c }
                                    val out = withContext(Dispatchers.IO) {
                                        ExportManager.statsExport(
                                            context, repo.prefs.current.appName,
                                            "تقرير الإشعارات", pairs, ExportManager.PNG
                                        )
                                    }
                                    repo.log("تصدير", "تقرير", 0, "تقرير إحصائي PNG")
                                    ExportManager.share(context, out)
                                    busy = false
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
