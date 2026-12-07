package com.registry.mail.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.registry.mail.data.Cat
import com.registry.mail.data.ListItem
import com.registry.mail.data.Person
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppDropdown
import com.registry.mail.ui.components.AppField
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.ConfirmDialog
import com.registry.mail.ui.components.GhostButton
import com.registry.mail.ui.components.PrimaryButton
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.toast
import com.registry.mail.util.Labels
import kotlinx.coroutines.launch

@Composable
fun AddPersonScreen(nav: NavHostController, personId: Long?) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val editing = personId != null && personId > 0

    var name by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(Cat.OFFICER) }
    var rank by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("") }
    var ref by remember { mutableStateOf("") }
    var archived by remember { mutableStateOf(false) }
    var ranks by remember { mutableStateOf<List<String>>(emptyList()) }
    var departments by remember { mutableStateOf<List<String>>(emptyList()) }
    var duplicateOf by remember { mutableStateOf<Person?>(null) }
    var confirmArchive by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(personId) {
        departments = repo.lists.byTypeOnce(ListItem.TYPE_DEPARTMENT).map { it.name }
        ranks = repo.lists.byTypeOnce(ListItem.TYPE_RANK).filter { it.cat == cat || it.cat.isBlank() }.map { it.name }
        if (editing && !loaded) {
            repo.persons.byId(personId!!)?.let {
                name = it.fullName
                cat = it.category
                rank = it.rankTitle
                dept = it.department
                ref = it.idReference
                archived = it.archived
            }
            loaded = true
        }
    }

    LaunchedEffect(cat) {
        ranks = repo.lists.byTypeOnce(ListItem.TYPE_RANK).filter { it.cat == cat || it.cat.isBlank() }.map { it.name }
    }

    fun doSave() {
        scope.launch {
            val p = Person(
                id = if (editing) personId!! else 0L,
                fullName = name.trim(),
                category = cat,
                rankTitle = rank.trim(),
                department = dept.trim(),
                idReference = ref.trim(),
                archived = archived
            )
            repo.savePerson(p, !editing)
            toast(context, if (editing) "تم تحديث البيانات" else "تم إضافة الفرد")
            nav.popBackStack()
        }
    }

    AppScaffold(
        title = if (editing) "تعديل بيانات فرد" else "إضافة فرد جديد",
        onBack = { nav.popBackStack() }
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            CardBox {
                SectionTitle("البيانات الأساسية")
                AppField(name, { name = it }, "الاسم الكامل *", "الاسم الثلاثي")
                Spacer(Modifier.height(10.dp))
                AppDropdown("التصنيف *", cat, Cat.all.map { it to Labels.cat(it) }, { cat = it })
                Spacer(Modifier.height(10.dp))
                AppField(rank, { rank = it }, "الرتبة / المسمى الوظيفي", "مثال: نقيب")
                if (ranks.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ranks.take(3).forEach { r ->
                            AssistChip(onClick = { rank = r }, label = { Text(r, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                AppField(dept, { dept = it }, "القسم / الشعبة", "مثال: قسم المتابعة")
                if (departments.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        departments.take(2).forEach { d ->
                            AssistChip(onClick = { dept = d }, label = { Text(d, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                AppField(ref, { ref = it }, "الرقم التعريفي (اختياري)", "مثال: 000-000")
            }
            Spacer(Modifier.height(14.dp))
            PrimaryButton(if (editing) "حفظ التعديلات" else "إضافة الفرد", Icons.Default.Check) {
                if (name.isBlank()) {
                    toast(context, "الاسم مطلوب")
                } else {
                    scope.launch {
                        val dup = repo.persons.findDuplicate(name.trim(), cat, dept.trim())
                        if (dup != null && (!editing || dup.id != personId)) duplicateOf = dup else doSave()
                    }
                }
            }
            if (editing) {
                Spacer(Modifier.height(10.dp))
                GhostButton(if (archived) "استرجاع من الأرشيف" else "أرشفة السجل", Icons.Default.Star) {
                    confirmArchive = true
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    duplicateOf?.let { dup ->
        ConfirmDialog(
            "سجل مكرر",
            "يوجد بالفعل سجل بالاسم «${dup.fullName}» في نفس القسم والتصنيف. هل تريد فتح السجل الموجود؟",
            confirmText = "فتح السجل",
            dismissText = "إلغاء",
            onConfirm = {
                duplicateOf = null
                nav.navigate(R.person(dup.id))
            },
            onDismiss = { duplicateOf = null }
        )
    }

    if (confirmArchive) {
        ConfirmDialog(
            if (archived) "استرجاع السجل" else "أرشفة السجل",
            if (archived) "سيتم إرجاع السجل إلى القائمة النشطة."
            else "سيتم نقل السجل إلى الأرشيف مع الاحتفاظ بكل الإشعارات المرتبطة به.",
            confirmText = if (archived) "استرجاع" else "أرشفة",
            onConfirm = {
                scope.launch {
                    repo.persons.byId(personId!!)?.let { repo.archivePerson(it, !archived) }
                    toast(context, if (archived) "تم الاسترجاع" else "تمت الأرشفة")
                    nav.popBackStack()
                }
            },
            onDismiss = { confirmArchive = false }
        )
    }
}
