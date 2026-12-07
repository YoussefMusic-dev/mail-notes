package com.registry.mail.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.registry.mail.data.Attachment
import com.registry.mail.data.Cat
import com.registry.mail.data.FollowUp
import com.registry.mail.data.Kind
import com.registry.mail.data.Method
import com.registry.mail.data.Notification
import com.registry.mail.data.Person
import com.registry.mail.data.Status
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppDropdown
import com.registry.mail.ui.components.AppField
import com.registry.mail.ui.components.AppScaffold
import com.registry.mail.ui.components.CameraCaptureDialog
import com.registry.mail.ui.components.CardBox
import com.registry.mail.ui.components.DateField
import com.registry.mail.ui.components.PrimaryButton
import com.registry.mail.ui.components.SectionTitle
import com.registry.mail.ui.components.TimeField
import com.registry.mail.ui.components.ZoomableImage
import com.registry.mail.ui.components.toast
import com.registry.mail.ui.theme.LineColor
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Dates
import com.registry.mail.util.Files
import com.registry.mail.util.Labels
import kotlinx.coroutines.launch
import java.io.File

data class Draft(val id: Long, val path: String, val mime: String, val kind: String, val caption: String)

@Composable
fun NotificationFormScreen(nav: NavHostController, editId: Long?, presetPersonId: Long? = null) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val editing = editId != null && editId > 0

    var number by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(Dates.today()) }
    var timeMinutes by remember { mutableStateOf(Dates.nowMinutes()) }
    var personId by remember { mutableStateOf<Long?>(null) }
    var personName by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(Cat.OFFICER) }
    var rank by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(Method.VERBAL) }
    var handler by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var followUp by remember { mutableStateOf<Long?>(null) }
    var status by remember { mutableStateOf(Status.NEW) }
    var drafts by remember { mutableStateOf<List<Draft>>(emptyList()) }
    var oldStatus by remember { mutableStateOf(Status.NEW) }
    var showPersonPicker by remember { mutableStateOf(false) }
    var showCamera by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Draft?>(null) }
    var editingCaption by remember { mutableStateOf<Draft?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(editId) {
        if (editing) {
            repo.notifications.byId(editId!!)?.let { n ->
                number = n.number
                title = n.title
                subject = n.subject
                description = n.description
                dateMillis = n.dateMillis
                timeMinutes = n.timeMinutes
                personId = n.personId
                personName = n.personName
                cat = n.category
                rank = n.rankTitle
                department = n.department
                method = n.method
                handler = n.handlerName
                notes = n.notes
                followUp = n.followUpDate
                status = n.status
                oldStatus = n.status
            }
            drafts = repo.attachments.forNotificationOnce(editId!!).map {
                Draft(it.id, it.path, it.mime, it.kind, it.caption)
            }
        } else {
            number = repo.nextNumber()
            if (presetPersonId != null) {
                repo.persons.byId(presetPersonId)?.let { p ->
                    personId = p.id
                    personName = p.fullName
                    cat = p.category
                    rank = p.rankTitle
                    department = p.department
                }
            }
        }
    }

    fun addUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val added = mutableListOf<Draft>()
            uris.forEach { u ->
                val imp = Files.import(context, u)
                if (imp != null) added.add(Draft(0, imp.path, imp.mime, imp.kind, ""))
            }
            drafts = drafts + added
        }
    }

    val pickImages = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris -> addUris(uris) }
    val pickDocs = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> addUris(uris) }

    fun save() {
        if (saving) return
        if (title.isBlank()) {
            toast(context, "عنوان الإشعار مطلوب")
            return
        }
        if (personName.isBlank()) {
            toast(context, "يجب تحديد الشخص المُبلَّغ")
            return
        }
        saving = true
        scope.launch {
            try {
                val n = Notification(
                    id = if (editing) editId!! else 0L,
                    number = number,
                    title = title.trim(),
                    subject = subject.trim(),
                    description = description.trim(),
                    dateMillis = dateMillis,
                    timeMinutes = timeMinutes,
                    personId = personId,
                    personName = personName.trim(),
                    category = cat,
                    rankTitle = rank.trim(),
                    department = department.trim(),
                    method = method,
                    handlerName = handler.trim(),
                    notes = notes.trim(),
                    followUpDate = followUp,
                    status = status
                )
                val nid = repo.saveNotification(n, !editing)
                val existing = repo.attachments.forNotificationOnce(nid)
                val keep = drafts.map { it.id }.filter { it > 0 }.toSet()
                existing.filter { it.id !in keep }.forEach {
                    repo.attachments.delete(it)
                    Files.delete(it.path)
                }
                drafts.forEachIndexed { idx, d ->
                    if (d.id > 0) {
                        existing.firstOrNull { it.id == d.id }?.let {
                            repo.attachments.update(it.copy(caption = d.caption, sortOrder = idx))
                        }
                    } else {
                        repo.attachments.insert(
                            Attachment(
                                notificationId = nid,
                                kind = d.kind,
                                path = d.path,
                                mime = d.mime,
                                caption = d.caption,
                                sortOrder = idx,
                                sizeBytes = File(d.path).length()
                            )
                        )
                    }
                }
                if (editing && status != oldStatus) {
                    repo.followUps.insert(
                        FollowUp(
                            notificationId = nid,
                            note = "تغيير الحالة من «${Labels.status(oldStatus)}» إلى «${Labels.status(status)}»",
                            statusAfter = status
                        )
                    )
                }
                toast(context, if (editing) "تم حفظ التعديلات" else "تم تسجيل الإشعار بنجاح")
                nav.popBackStack()
            } catch (t: Throwable) {
                toast(context, "تعذر الحفظ: ${t.message}")
            } finally {
                saving = false
            }
        }
    }

    AppScaffold(
        title = if (editing) "تعديل الإشعار" else "إشعار جديد",
        subtitle = number.ifBlank { null },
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
                        Column(Modifier.weight(1f)) {
                            Text("رقم الإشعار", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                            Text(
                                number.ifBlank { "..." },
                                style = MaterialTheme.typography.titleMedium,
                                color = Navy
                            )
                        }
                        Box(
                            Modifier
                                .background(Navy.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                Labels.status(status),
                                style = MaterialTheme.typography.labelMedium,
                                color = Navy
                            )
                        }
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("الشخص المُبلَّغ")
                    if (personName.isBlank()) {
                        Text("لم يتم اختيار شخص", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = Navy)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(personName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    listOf(Labels.cat(cat), rank, department).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            IconButton(onClick = {
                                personId = null
                                personName = ""
                                rank = ""
                                department = ""
                            }) { Icon(Icons.Default.Close, contentDescription = "إزالة", tint = TextMuted) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showPersonPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("اختيار من القاعدة") }
                        Button(
                            onClick = { nav.navigate(R.PERSON_NEW) },
                            shape = RoundedCornerShape(12.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Navy.copy(alpha = 0.08f),
                                contentColor = Navy
                            ),
                            modifier = Modifier.weight(1f)
                        ) { Text("شخص جديد") }
                    }
                    Spacer(Modifier.height(10.dp))
                    AppDropdown("التصنيف", cat, Cat.all.map { it to Labels.cat(it) }, { cat = it })
                    Spacer(Modifier.height(10.dp))
                    AppField(rank, { rank = it }, "الرتبة / المسمى", "الرتبة أو المسمى الوظيفي")
                    Spacer(Modifier.height(10.dp))
                    AppField(department, { department = it }, "القسم / الشعبة", "القسم")
                }
            }
            item {
                CardBox {
                    SectionTitle("بيانات الإشعار")
                    AppField(title, { title = it }, "عنوان الإشعار *", "مثال: تكليف بمهمة أرشفة")
                    Spacer(Modifier.height(10.dp))
                    AppField(subject, { subject = it }, "الموضوع", "موضوع الإشعار")
                    Spacer(Modifier.height(10.dp))
                    AppField(
                        description, { description = it }, "الوصف التفصيلي", "نص الإشعار بالتفصيل",
                        singleLine = false, minLines = 4
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) {
                            DateField("تاريخ الإشعار", dateMillis, allowClear = false) { dateMillis = it ?: dateMillis }
                        }
                        Box(Modifier.weight(1f)) {
                            TimeField("الوقت", timeMinutes) { timeMinutes = it }
                        }
                    }
                }
            }
            item {
                CardBox {
                    SectionTitle("التفاصيل الإدارية")
                    AppDropdown("طريقة الإشعار", method, Method.all.map { it to Labels.method(it) }, { method = it })
                    Spacer(Modifier.height(10.dp))
                    AppField(handler, { handler = it }, "المسؤول عن الاستلام / المعالجة", "اسم المسؤول")
                    Spacer(Modifier.height(10.dp))
                    AppField(notes, { notes = it }, "ملاحظات الإشعار", "ملاحظات إضافية", singleLine = false, minLines = 2)
                }
            }
            item {
                CardBox {
                    SectionTitle("المتابعة")
                    AppDropdown("حالة الإشعار", status, Status.all.map { it to Labels.status(it) }, { status = it })
                    Spacer(Modifier.height(10.dp))
                    DateField("تاريخ المتابعة", followUp) { followUp = it }
                }
            }
            item {
                CardBox {
                    SectionTitle("المرفقات", "${drafts.size}")
                    Text(
                        "يمكن إضافة عدة صور ومستندات لكل إشعار.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AttachButton("صور", Icons.Default.Star) {
                            pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        AttachButton("كاميرا", Icons.Default.Add) { showCamera = true }
                        AttachButton("مستند", Icons.Default.List) {
                            pickDocs.launch(arrayOf("application/pdf", "image/*", "text/plain", "*/*"))
                        }
                    }
                    if (drafts.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(drafts.size) { i ->
                                val d = drafts[i]
                                Box {
                                    if (d.kind == Kind.IMAGE) {
                                        AsyncImage(
                                            model = File(d.path),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(96.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(1.dp, LineColor, RoundedCornerShape(12.dp))
                                                .clickable { viewing = d }
                                        )
                                    } else {
                                        Column(
                                            Modifier
                                                .size(96.dp)
                                                .background(Navy.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                                                .clickable { viewing = d }
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(Icons.Default.List, contentDescription = null, tint = Navy)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                File(d.path).name,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { drafts = drafts.filterIndexed { idx, _ -> idx != i } },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(26.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "حذف",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        "${i + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(4.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "اضغط على أي مرفق لعرضه أو تعديل وصفه أو ترتيبه.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                PrimaryButton(if (editing) "حفظ التعديلات" else "تسجيل الإشعار", Icons.Default.Check) { save() }
                Spacer(Modifier.height(30.dp))
            }
        }
    }

    if (showPersonPicker) {
        PersonPickerDialog(
            onDismiss = { showPersonPicker = false },
            onPick = { p ->
                personId = p.id
                personName = p.fullName
                cat = p.category
                rank = p.rankTitle
                department = p.department
                showPersonPicker = false
            }
        )
    }

    if (showCamera) {
        CameraCaptureDialog(
            onCaptured = { path ->
                drafts = drafts + Draft(0, path, "image/jpeg", Kind.IMAGE, "")
                showCamera = false
            },
            onDismiss = { showCamera = false }
        )
    }

    viewing?.let { d ->
        DraftViewerDialog(
            draft = d,
            index = drafts.indexOf(d),
            total = drafts.size,
            onDismiss = { viewing = null },
            onEditCaption = {
                editingCaption = d
                viewing = null
            },
            onMove = { delta ->
                val list = drafts.toMutableList()
                val i = list.indexOf(d)
                val j = i + delta
                if (i >= 0 && j in list.indices) {
                    val tmp = list[i]
                    list[i] = list[j]
                    list[j] = tmp
                    drafts = list
                    viewing = null
                }
            },
            onDelete = {
                drafts = drafts.filter { it !== d }
                viewing = null
            }
        )
    }

    editingCaption?.let { d ->
        var text by remember(d) { mutableStateOf(d.caption) }
        AlertDialog(
            onDismissRequest = { editingCaption = null },
            title = { Text("وصف المرفق") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("وصف اختياري") },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Navy, unfocusedBorderColor = LineColor),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    drafts = drafts.map { if (it === d) it.copy(caption = text) else it }
                    editingCaption = null
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { editingCaption = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun AttachButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .background(Navy.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Navy, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Navy)
    }
}

@Composable
private fun PersonPickerDialog(onDismiss: () -> Unit, onPick: (Person) -> Unit) {
    val repo = LocalRepo.current
    var q by remember { mutableStateOf("") }
    val people by remember(q) {
        repo.persons.list(false, q.trim().ifBlank { null }, null, null)
    }.collectAsState(initial = emptyList())

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(18.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("اختيار شخص", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "إغلاق") }
            }
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                placeholder = { Text("بحث بالاسم") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Navy, unfocusedBorderColor = LineColor),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items(people.size) { i ->
                    val p = people[i]
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(p) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = Navy)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(p.fullName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                listOf(Labels.cat(p.category), p.rankTitle, p.department).filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftViewerDialog(
    draft: Draft,
    index: Int,
    total: Int,
    onDismiss: () -> Unit,
    onEditCaption: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                Text("${index + 1} / $total", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
            Box(Modifier.weight(1f)) {
                if (draft.kind == Kind.IMAGE) {
                    ZoomableImage(draft.path)
                } else {
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.List,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(File(draft.path).name, color = Color.White)
                    }
                }
            }
            if (draft.caption.isNotBlank()) {
                Text(
                    draft.caption,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = onEditCaption) { Text("وصف", color = Color.White) }
                TextButton(onClick = { onMove(-1) }, enabled = index > 0) { Text("تحريك", color = Color.White) }
                TextButton(onClick = { onMove(1) }, enabled = index < total - 1) { Text("تحريك", color = Color.White) }
                TextButton(onClick = onDelete) { Text("حذف", color = Color(0xFFFFB4A9)) }
            }
        }
    }
}
