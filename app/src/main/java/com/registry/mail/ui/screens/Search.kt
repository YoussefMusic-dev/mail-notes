package com.registry.mail.ui.screens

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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.EmptyState
import com.registry.mail.ui.components.NotificationRow
import com.registry.mail.ui.components.PersonRow
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.theme.LineColor
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextMuted

@Composable
fun SearchScreen(nav: NavHostController) {
    val repo = LocalRepo.current
    var q by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("all") }
    val query = q.trim()

    val notifications by remember(query) {
        repo.notifications.list(null, null, null, null, null, null, null, query.ifBlank { null }, 100)
    }.collectAsState(initial = emptyList())

    val people by remember(query) {
        repo.persons.list(true, query.ifBlank { null }, null, null)
    }.collectAsState(initial = emptyList())

    val showNotifs = scope == "all" || scope == "notif"
    val showPeople = scope == "all" || scope == "people"

    AppScaffold(title = "البحث", subtitle = "بحث متقدم في الإشعارات والأفراد") { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                placeholder = { Text("ابحث بالاسم، الرقم، العنوان، القسم، الملاحظات...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Navy, unfocusedBorderColor = LineColor),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("all" to "الكل", "notif" to "الإشعارات", "people" to "الأفراد").forEach { (key, label) ->
                    FilterChip(
                        selected = scope == key,
                        onClick = { scope = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Navy,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            if (query.isBlank()) {
                EmptyState(
                    Icons.Default.Search,
                    "ابدأ البحث",
                    "اكتب جزءًا من الاسم أو رقم الإشعار أو القسم أو نص الملاحظات."
                )
            } else {
                val total = (if (showNotifs) notifications.size else 0) + (if (showPeople) people.size else 0)
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            "$total نتيجة",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                    if (showNotifs && notifications.isNotEmpty()) {
                        item { SectionTitle("الإشعارات", "${notifications.size}") }
                        items(notifications.size) { i ->
                            NotificationRow(notifications[i]) { nav.navigate(R.notif(notifications[i].id)) }
                        }
                    }
                    if (showPeople && people.isNotEmpty()) {
                        item { SectionTitle("الأفراد", "${people.size}") }
                        items(people.size) { i ->
                            PersonRow(people[i]) { nav.navigate(R.person(people[i].id)) }
                        }
                    }
                    item {
                        if (total == 0) {
                            Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
                                Text("لا توجد نتائج مطابقة", color = TextMuted)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
