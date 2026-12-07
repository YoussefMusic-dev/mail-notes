package com.registry.mail.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.registry.mail.data.Cat
import com.registry.mail.data.ListItem
import com.registry.mail.data.Method
import com.registry.mail.data.Status
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppDropdown
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.DateField
import com.registry.mail.ui.components.EmptyState
import com.registry.mail.ui.components.NotificationRow
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.LineColor
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Labels

data class Filters(
    val from: Long? = null,
    val to: Long? = null,
    val cat: String? = null,
    val status: String? = null,
    val method: String? = null,
    val dept: String? = null
) {
    fun count(): Int = listOf(from, to, cat, status, method, dept).count { it != null }
}

@Composable
fun RegistryScreen(nav: NavHostController) {
    val repo = LocalRepo.current
    var q by remember { mutableStateOf("") }
    var filters by remember { mutableStateOf(Filters()) }
    var showFilters by remember { mutableStateOf(false) }
    var departments by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        departments = repo.lists.byTypeOnce(ListItem.TYPE_DEPARTMENT).map { it.name }
    }

    val flow = remember(filters, q) {
        repo.notifications.list(
            filters.from, filters.to?.let { it + 86_399_999L }, filters.cat, filters.status,
            filters.method, filters.dept, null, q.trim().ifBlank { null }, 500
        )
    }
    val items by flow.collectAsState(initial = emptyList())

    AppScaffold(
        title = "سجل الإشعارات",
        subtitle = "${items.size} نتيجة",
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(R.ADD) },
                containerColor = Navy,
                contentColor = androidx.compose.ui.graphics.Color.White,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إشعار جديد") }
            )
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("بحث في السجل") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Navy,
                        unfocusedBorderColor = LineColor
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(8.dp))
                IconButton(onClick = { showFilters = true }) {
                    androidx.compose.foundation.layout.Box {
                        Icon(Icons.Default.Settings, contentDescription = "تصفية", tint = Navy)
                        if (filters.count() > 0) {
                            androidx.compose.foundation.layout.Box(
                                Modifier
                                    .size(8.dp)
                                    .padding(0.dp)
                                    .then(Modifier)
                            )
                        }
                    }
                }
            }
            if (filters.count() > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "عوامل التصفية المطبقة: ${filters.count()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { filters = Filters() }) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" مسح", style = MaterialTheme.typography.labelMedium, color = Gold)
                    }
                }
            }
            if (items.isEmpty()) {
                EmptyState(
                    Icons.Default.List,
                    "لا توجد نتائج",
                    "لم يتم العثور على إشعارات مطابقة. جرّب تغيير البحث أو عوامل التصفية."
                )
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items.size) { i ->
                        NotificationRow(items[i]) { nav.navigate(R.notif(items[i].id)) }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    if (showFilters) {
        FiltersDialog(
            filters = filters,
            departments = departments,
            onApply = {
                filters = it
                showFilters = false
            },
            onDismiss = { showFilters = false }
        )
    }
}

@Composable
fun FiltersDialog(
    filters: Filters,
    departments: List<String>,
    onApply: (Filters) -> Unit,
    onDismiss: () -> Unit
) {
    var f by remember { mutableStateOf(filters) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصفية النتائج", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                AppDropdown(
                    "التصنيف",
                    f.cat ?: "",
                    listOf("" to "الكل") + Cat.all.map { it to Labels.cat(it) },
                    { f = f.copy(cat = it.ifBlank { null }) }
                )
                Spacer(Modifier.height(8.dp))
                AppDropdown(
                    "الحالة",
                    f.status ?: "",
                    listOf("" to "الكل") + Status.all.map { it to Labels.status(it) },
                    { f = f.copy(status = it.ifBlank { null }) }
                )
                Spacer(Modifier.height(8.dp))
                AppDropdown(
                    "طريقة الإشعار",
                    f.method ?: "",
                    listOf("" to "الكل") + Method.all.map { it to Labels.method(it) },
                    { f = f.copy(method = it.ifBlank { null }) }
                )
                Spacer(Modifier.height(8.dp))
                AppDropdown(
                    "القسم",
                    f.dept ?: "",
                    listOf("" to "الكل") + departments.map { it to it },
                    { f = f.copy(dept = it.ifBlank { null }) }
                )
                Spacer(Modifier.height(8.dp))
                DateField("من تاريخ", f.from) { f = f.copy(from = it) }
                Spacer(Modifier.height(8.dp))
                DateField("إلى تاريخ", f.to) { f = f.copy(to = it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(f) }) { Text("تطبيق") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { f = Filters() }) { Text("مسح") }
                TextButton(onClick = onDismiss) { Text("إلغاء") }
            }
        }
    )
}
