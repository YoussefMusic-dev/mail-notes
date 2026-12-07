package com.registry.mail.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.registry.mail.data.Status
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.EmptyState
import com.registry.mail.ui.components.RecentRow
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.StatTile
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.NavyMid
import com.registry.mail.ui.theme.Ok
import com.registry.mail.ui.theme.TextDark
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Dates

@Composable
fun DashboardScreen(nav: NavHostController) {
    val repo = LocalRepo.current
    val total by remember { repo.notifications.countTotal() }.collectAsState(initial = 0)
    val persons by remember { repo.persons.countFlow() }.collectAsState(initial = 0)
    val active by remember { repo.notifications.countActive() }.collectAsState(initial = 0)
    val completed by remember { repo.notifications.countStatus(Status.COMPLETED) }.collectAsState(initial = 0)
    val newCount by remember { repo.notifications.countStatus(Status.NEW) }.collectAsState(initial = 0)
    val recent by remember { repo.notifications.recent(5) }.collectAsState(initial = emptyList())

    AppScaffold(title = "الرئيسية", subtitle = "لوحة المتابعة العامة") { pad ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Navy, NavyMid)), RoundedCornerShape(20.dp))
                        .padding(18.dp)
                ) {
                    Column {
                        Text(
                            "سجل الإشعارات والتكليفات",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            Dates.fmtDate(System.currentTimeMillis()) + "  ·  " + Dates.fmtHijri(System.currentTimeMillis()),
                            style = MaterialTheme.typography.bodySmall,
                            color = Gold
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniStat("$total", "إجمالي الإشعارات")
                            MiniStat("$active", "تحت المتابعة")
                            MiniStat("$completed", "مكتملة")
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        "إجمالي الإشعارات", "$total", Icons.Default.List, Navy,
                        Modifier.weight(1f)
                    ) { nav.navigate(R.REGISTRY) }
                    StatTile(
                        "الأفراد المسجلون", "$persons", Icons.Default.Person, Color(0xFF0F6B5C),
                        Modifier.weight(1f)
                    ) { nav.navigate(R.PERSONNEL) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        "تحت المتابعة", "$active", Icons.Default.Notifications, Color(0xFFB8860B),
                        Modifier.weight(1f)
                    ) { nav.navigate(R.REGISTRY) }
                    StatTile(
                        "إشعارات جديدة", "$newCount", Icons.Default.Star, Color(0xFF1E6FD9),
                        Modifier.weight(1f)
                    ) { nav.navigate(R.REGISTRY) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        "المكتملة", "$completed", Icons.Default.CheckCircle, Ok,
                        Modifier.weight(1f)
                    ) { nav.navigate(R.REGISTRY) }
                    StatTile(
                        "التقارير", "إحصائيات", Icons.Default.DateRange, Color(0xFF7A4FBF),
                        Modifier.weight(1f)
                    ) { nav.navigate(R.REPORTS) }
                }
            }
            item {
                SectionTitle("إجراءات سريعة")
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("تسجيل إشعار", Icons.Default.Add) { nav.navigate(R.ADD) }
                    QuickAction("قاعدة البيانات", Icons.Default.Person) { nav.navigate(R.PERSONNEL) }
                    QuickAction("بحث", Icons.Default.Search) { nav.navigate(R.SEARCH) }
                    QuickAction("نسخ احتياطي", Icons.Default.Refresh) { nav.navigate(R.BACKUP) }
                }
            }
            item {
                SectionTitle("أحدث الإشعارات", "عرض الكل") { nav.navigate(R.REGISTRY) }
            }
            if (recent.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Default.List,
                        "لا توجد إشعارات بعد",
                        "ابدأ بتسجيل أول إشعار من زر تسجيل إشعار"
                    )
                }
            } else {
                items(recent.size) { i ->
                    val n = recent[i]
                    RecentRow(n) { nav.navigate(R.notif(n.id)) }
                }
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
    }
}

@Composable
private fun MiniStat(value: String, label: String) {
    Column(
        Modifier
            .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFC9D3E0))
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.QuickAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Column(
        Modifier
            .weight(1f)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(38.dp)
                .background(Navy.copy(alpha = 0.08f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = Navy, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextDark, textAlign = TextAlign.Center)
    }
}
