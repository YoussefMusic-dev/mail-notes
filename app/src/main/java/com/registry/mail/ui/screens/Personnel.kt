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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.registry.mail.data.Cat
import com.registry.mail.data.ListItem
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppDropdown
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.EmptyState
import com.registry.mail.ui.components.PersonRow
import com.registry.mail.ui.theme.LineColor
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Labels

@Composable
fun PersonnelScreen(nav: NavHostController) {
    val repo = LocalRepo.current
    var q by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf<String?>(null) }
    var dept by remember { mutableStateOf<String?>(null) }
    var includeArchived by remember { mutableStateOf(false) }
    var departments by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        departments = repo.lists.byTypeOnce(ListItem.TYPE_DEPARTMENT).map { it.name }
    }

    val flow = remember(q, cat, dept, includeArchived) {
        repo.persons.list(includeArchived, q.trim().ifBlank { null }, cat, dept)
    }
    val people by flow.collectAsState(initial = emptyList())

    AppScaffold(
        title = "قاعدة البيانات",
        subtitle = "${people.size} فرد",
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(R.PERSON_NEW) },
                containerColor = Navy,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إضافة فرد") }
            )
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                placeholder = { Text("بحث بالاسم أو الرقم أو القسم") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Navy, unfocusedBorderColor = LineColor),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
            )
            LazyRow(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = cat == null,
                        onClick = { cat = null },
                        label = { Text("الكل") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy, selectedLabelColor = Color.White)
                    )
                }
                items(Cat.all.size) { i ->
                    val c = Cat.all[i]
                    FilterChip(
                        selected = cat == c,
                        onClick = { cat = if (cat == c) null else c },
                        label = { Text(Labels.catListLabel(c)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy, selectedLabelColor = Color.White)
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                    AppDropdown(
                        "القسم",
                        dept ?: "",
                        listOf("" to "كل الأقسام") + departments.map { it to it },
                        { dept = it.ifBlank { null } }
                    )
                }
                Spacer(Modifier.size(8.dp))
                IconButton(onClick = { includeArchived = !includeArchived }) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = "المؤرشف",
                        tint = if (includeArchived) Navy else TextMuted
                    )
                }
            }
            if (people.isEmpty()) {
                EmptyState(
                    Icons.Default.Person,
                    "لا يوجد أفراد",
                    "أضف أول فرد إلى قاعدة البيانات، أو غيّر عوامل التصفية."
                )
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(people.size) { i ->
                        PersonRow(people[i]) { nav.navigate(R.person(people[i].id)) }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}
