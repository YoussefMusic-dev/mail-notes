package com.registry.mail.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.registry.mail.data.Cat
import com.registry.mail.data.ListItem
import com.registry.mail.nav.LocalRepo
import com.registry.mail.ui.components.AppDropdown
import com.registry.mail.ui.components.AppField
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.GhostButton
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.toast
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Labels
import kotlinx.coroutines.launch

@Composable
fun ListsScreen(nav: NavHostController) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val departments by remember { repo.lists.byType(ListItem.TYPE_DEPARTMENT) }.collectAsState(initial = emptyList())
    val ranks by remember { repo.lists.byType(ListItem.TYPE_RANK) }.collectAsState(initial = emptyList())
    var addType by remember { mutableStateOf<String?>(null) }
    var rankCat by remember { mutableStateOf(Cat.OFFICER) }
    var name by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ListItem?>(null) }

    AppScaffold(title = "القوائم", subtitle = "الأقسام والرتب الوظيفية", onBack = { nav.popBackStack() }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(6.dp))
                CardBox {
                    SectionTitle("الأقسام والشعب", "${departments.size}")
                    departments.forEach { d ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(d.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { deleteTarget = d }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (departments.isEmpty()) Text("لا توجد أقسام", color = TextMuted)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("إضافة قسم", Icons.Default.Add) {
                        name = ""
                        addType = ListItem.TYPE_DEPARTMENT
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("الرتب والمسميات", "${ranks.size}")
                    ranks.forEach { r ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(r.name, style = MaterialTheme.typography.bodyLarge)
                                if (r.cat.isNotBlank()) {
                                    Text(
                                        Labels.cat(r.cat),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                            IconButton(onClick = { deleteTarget = r }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (ranks.isEmpty()) Text("لا توجد رتب", color = TextMuted)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("إضافة رتبة", Icons.Default.Add) {
                        name = ""
                        rankCat = Cat.OFFICER
                        addType = ListItem.TYPE_RANK
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("تصنيفات الأفراد")
                    Text(
                        "التصنيفات الأساسية ثلاثة: الضباط، أفراد الشرطة، المجندون، وهي ثابتة في النظام لضمان اتساق التقارير.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cat.all.forEach { c ->
                            Text(
                                Labels.cat(c),
                                style = MaterialTheme.typography.labelMedium,
                                color = Navy
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    addType?.let { type ->
        AlertDialog(
            onDismissRequest = { addType = null },
            title = { Text(if (type == ListItem.TYPE_DEPARTMENT) "إضافة قسم" else "إضافة رتبة") },
            text = {
                Column {
                    AppField(name, { name = it }, "الاسم", "اكتب الاسم")
                    if (type == ListItem.TYPE_RANK) {
                        Spacer(Modifier.height(8.dp))
                        AppDropdown("التصنيف", rankCat, Cat.all.map { it to Labels.cat(it) }, { rankCat = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isBlank()) {
                        toast(context, "الاسم مطلوب")
                    } else {
                        scope.launch {
                            repo.lists.insert(
                                ListItem(
                                    type = type,
                                    name = name.trim(),
                                    cat = if (type == ListItem.TYPE_RANK) rankCat else ""
                                )
                            )
                            toast(context, "تمت الإضافة")
                        }
                        addType = null
                    }
                }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { addType = null }) { Text("إلغاء") } }
        )
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف العنصر") },
            text = { Text("سيتم حذف «${item.name}» من القائمة. لن تتأثر السجلات الموجودة.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repo.lists.delete(item)
                        toast(context, "تم الحذف")
                    }
                    deleteTarget = null
                }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("إلغاء") } }
        )
    }
}
