package com.african.security.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.core.ArabicText
import com.african.security.core.Dates
import com.african.security.data.LocationEntity
import com.african.security.data.VisitStatus
import com.african.security.data.VisitorEntity
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.components.DeleteRecordSection
import com.african.security.ui.components.AsmsTextField
import com.african.security.ui.components.DateField
import com.african.security.ui.components.DropdownField
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.HighlightedText
import com.african.security.ui.components.PrimaryButton
import com.african.security.ui.components.SearchBox
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.components.StatusPill
import com.african.security.ui.components.TimeField
import com.african.security.ui.theme.CardWhite
import com.african.security.ui.theme.Gold
import com.african.security.ui.theme.Ink
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

@Composable
fun VisitorsScreen(
    focusId: Long?,
    startCreating: Boolean = false,
    onStartCreatingHandled: () -> Unit = {}
) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val arabic = session.arabicDigits
    val scope = rememberCoroutineScope()

    val locations by container.repo.allLocations().collectAsStateWithLifecycle(initialValue = emptyList())
    var locationId by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<VisitStatus?>(null) }
    var editing by remember { mutableStateOf<VisitorEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(startCreating) {
        if (startCreating) {
            creating = true
            onStartCreatingHandled()
        }
    }

    LaunchedEffect(focusId) {
        val id = focusId ?: return@LaunchedEffect
        runCatching { container.repo.visitor(id) }.getOrNull()?.let { editing = it }
    }

    val source = if (locationId != null) container.repo.visitorsIn(locationId!!) else container.repo.visitors()
    val all by source.collectAsStateWithLifecycle(initialValue = emptyList())
    val terms = remember(query) { ArabicText.terms(query) }
    val filtered = remember(all, terms, statusFilter) {
        all.filter { visitor ->
            (statusFilter == null || visitor.status == statusFilter) &&
                (terms.isEmpty() || terms.all { visitor.searchBlob.contains(it) })
        }
    }

    if (editing != null || creating) {
        VisitorEditor(
            initial = editing,
            locations = locations,
            defaultLocationId = locationId ?: locations.firstOrNull()?.id,
            onClose = { editing = null; creating = false },
            onSaved = {
                editing = null
                creating = false
                notify(it)
            }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SearchBox(query, { query = it }, "بحث باسم الزائر، الهاتف، اللوحة، الفيلا...") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownField(
                        label = "الموقع",
                        selected = locations.firstOrNull { it.id == locationId }?.name ?: "كل المواقع",
                        options = listOf("كل المواقع") + locations.map { it.name },
                        onSelect = { index -> locationId = if (index == 0) null else locations[index - 1].id },
                        modifier = Modifier.weight(1f)
                    )
                    DropdownField(
                        label = "الحالة",
                        selected = statusFilter?.labelAr ?: "الكل",
                        options = listOf("الكل") + VisitStatus.entries.map { it.labelAr },
                        onSelect = { index -> statusFilter = if (index == 0) null else VisitStatus.entries[index - 1] },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (filtered.isEmpty()) item { EmptyState("لا توجد زيارات مطابقة") }
            items(filtered, key = { it.id }) { visitor ->
                Card(
                    onClick = { editing = visitor },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                visitor.status.labelAr,
                                when (visitor.status) {
                                    VisitStatus.INSIDE -> OkGreen
                                    VisitStatus.EXITED -> Muted
                                    VisitStatus.CANCELLED -> WarnRed
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                locations.firstOrNull { it.id == visitor.locationId }?.name ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = Muted
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        HighlightedText(
                            visitor.fullName,
                            terms,
                            MaterialTheme.typography.titleSmall.copy(color = Ink)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            buildList {
                                add(Dates.formatDate(visitor.visitDate, arabic))
                                if (visitor.entryTime.isNotBlank()) add("دخول ${visitor.entryTime}")
                                if (visitor.exitTime.isNotBlank()) add("خروج ${visitor.exitTime}")
                                if (visitor.destinationVilla.isNotBlank()) add("فيلا ${visitor.destinationVilla}")
                                if (visitor.hostName.isNotBlank()) add("يزور ${visitor.hostName}")
                                if (visitor.phone.isNotBlank()) add(visitor.phone)
                            }.joinToString("  ·  "),
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            maxLines = 2
                        )
                        if (visitor.status == VisitStatus.INSIDE) {
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton(text = "تسجيل خروج", onClick = {
                                scope.launch {
                                    val locationName = locations.firstOrNull { it.id == visitor.locationId }?.name ?: "—"
                                    runCatching {
                                        container.repo.saveVisitor(
                                            visitor.copy(
                                                exitTime = Dates.nowTimeString(),
                                                status = VisitStatus.EXITED
                                            ),
                                            locationName
                                        )
                                    }
                                    notify("تم تسجيل خروج ${visitor.fullName}")
                                }
                            })
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { creating = true },
            containerColor = Gold,
            contentColor = Navy,
            icon = { Icon(Icons.Default.Add, contentDescription = null, tint = Navy) },
            text = {
                Text(
                    "إضافة زائر",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Navy
                )
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(18.dp)
        )
    }
}

@Composable
private fun VisitorEditor(
    initial: VisitorEntity?,
    locations: List<LocationEntity>,
    defaultLocationId: Long?,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var fullName by remember(initial?.id) { mutableStateOf(initial?.fullName ?: "") }
    var phone by remember(initial?.id) { mutableStateOf(initial?.phone ?: "") }
    var nationalId by remember(initial?.id) { mutableStateOf(initial?.nationalId ?: "") }
    var plateFull by remember(initial?.id) { mutableStateOf(initial?.plateFull ?: "") }
    var destinationVilla by remember(initial?.id) { mutableStateOf(initial?.destinationVilla ?: "") }
    var hostName by remember(initial?.id) { mutableStateOf(initial?.hostName ?: "") }
    var visitDate by remember(initial?.id) { mutableStateOf(initial?.visitDate ?: Dates.todayEpochDay()) }
    var entryTime by remember(initial?.id) { mutableStateOf(initial?.entryTime ?: Dates.nowTimeString()) }
    var exitTime by remember(initial?.id) { mutableStateOf(initial?.exitTime ?: "") }
    var guardName by remember(initial?.id) { mutableStateOf(initial?.guardName ?: "") }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: VisitStatus.INSIDE) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes ?: "") }
    var locationId by remember(initial?.id) {
        mutableStateOf(initial?.locationId ?: defaultLocationId ?: locations.firstOrNull()?.id ?: 0L)
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (initial == null) "تسجيل زائر" else "تعديل زيارة",
                style = MaterialTheme.typography.titleMedium,
                color = Navy,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Muted)
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            SectionCard(title = "بيانات الزائر") {
                AsmsTextField(fullName, { fullName = it }, "اسم الزائر الكامل")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(phone, { phone = it }, "الهاتف", keyboardType = KeyboardType.Phone)
                Spacer(Modifier.height(8.dp))
                AsmsTextField(nationalId, { nationalId = it }, "الرقم القومي (اختياري)", keyboardType = KeyboardType.Number)
                Spacer(Modifier.height(8.dp))
                AsmsTextField(plateFull, { plateFull = it }, "رقم لوحة المركبة")
            }
            Spacer(Modifier.height(10.dp))
            SectionCard(title = "الزيارة") {
                AsmsTextField(destinationVilla, { destinationVilla = it }, "رقم فيلا المقصد")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(hostName, { hostName = it }, "الشخص المزار")
                Spacer(Modifier.height(8.dp))
                DateField(label = "تاريخ الزيارة", epochDay = visitDate, onChange = { visitDate = it ?: Dates.todayEpochDay() }, allowClear = false)
                Spacer(Modifier.height(8.dp))
                TimeField("وقت الدخول", entryTime, { entryTime = it })
                Spacer(Modifier.height(8.dp))
                TimeField("وقت الخروج", exitTime, { exitTime = it })
                Spacer(Modifier.height(8.dp))
                AsmsTextField(guardName, { guardName = it }, "اسم الحارس")
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "الحالة",
                    selected = status.labelAr,
                    options = VisitStatus.entries.map { it.labelAr },
                    onSelect = { status = VisitStatus.entries[it] }
                )
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "الموقع",
                    selected = locations.firstOrNull { it.id == locationId }?.name ?: "اختر الموقع",
                    options = locations.map { it.name },
                    onSelect = { index -> locationId = locations[index].id }
                )
                Spacer(Modifier.height(8.dp))
                AsmsTextField(notes, { notes = it }, "ملاحظات", singleLine = false, minLines = 2)
            }
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, color = WarnRed, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(90.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryButton(
                text = if (saving) "جارٍ الحفظ..." else "حفظ",
                onClick = {
                    val location = locations.firstOrNull { it.id == locationId }
                    if (fullName.isBlank()) {
                        error = "اسم الزائر مطلوب"
                        return@PrimaryButton
                    }
                    if (location == null) {
                        error = "اختر الموقع"
                        return@PrimaryButton
                    }
                    saving = true
                    scope.launch {
                        val entity = (initial ?: VisitorEntity(fullName = fullName, locationId = locationId)).copy(
                            fullName = fullName.trim(),
                            phone = phone.trim(),
                            nationalId = nationalId.trim(),
                            plateFull = plateFull.trim(),
                            destinationVilla = destinationVilla.trim(),
                            hostName = hostName.trim(),
                            visitDate = visitDate,
                            entryTime = entryTime.trim(),
                            exitTime = exitTime.trim(),
                            guardName = guardName.trim(),
                            status = status,
                            notes = notes.trim(),
                            locationId = locationId
                        )
                        val result = runCatching { container.repo.saveVisitor(entity, location.name) }
                        saving = false
                        result.onSuccess { onSaved("تم حفظ زيارة ${entity.fullName}") }
                            .onFailure { error = it.message ?: "تعذر الحفظ" }
                    }
                },
                enabled = !saving,
                modifier = Modifier.weight(1f)
            )
            SecondaryButton(text = "إلغاء", onClick = onClose)
        }
        if (initial != null) {
            DeleteRecordSection(
                label = "سجل الزائر " + initial.fullName,
                note = "سجلات الدخول المرتبطة تبقى محفوظة كما هي.",
                onDelete = { container.repo.deleteVisitor(initial.id) },
                onDone = onClose
            )
        }
    }
}
