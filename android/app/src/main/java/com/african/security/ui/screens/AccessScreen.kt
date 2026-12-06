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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.core.ArabicText
import com.african.security.core.Dates
import com.african.security.data.AccessEntity
import com.african.security.data.AccessStatus
import com.african.security.data.LocationEntity
import com.african.security.data.PersonType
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
import com.african.security.ui.theme.Ink
import com.african.security.ui.theme.Gold
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

@Composable
fun AccessScreen(focusId: Long?) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()

    val locations by container.repo.allLocations().collectAsStateWithLifecycle(initialValue = emptyList())
    var locationId by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<AccessStatus?>(null) }
    var editing by remember { mutableStateOf<AccessEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(focusId) {
        val id = focusId ?: return@LaunchedEffect
        runCatching { container.repo.accessRecord(id) }.getOrNull()?.let { editing = it }
    }

    val source = if (locationId != null) container.repo.accessIn(locationId!!) else container.repo.accessRecords()
    val all by source.collectAsStateWithLifecycle(initialValue = emptyList())
    val terms = remember(query) { ArabicText.terms(query) }
    val filtered = remember(all, terms, statusFilter) {
        all.filter { record ->
            (statusFilter == null || record.accessStatus == statusFilter) &&
                (terms.isEmpty() || terms.all { record.searchBlob.contains(it) })
        }
    }

    if (editing != null || creating) {
        AccessEditor(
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
            item { SearchBox(query, { query = it }, "بحث بالاسم، الرقم التسلسلي، اللوحة، الفيلا...") }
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
                        options = listOf("الكل") + AccessStatus.entries.map { it.labelAr },
                        onSelect = { index -> statusFilter = if (index == 0) null else AccessStatus.entries[index - 1] },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (filtered.isEmpty()) item { EmptyState("لا توجد سجلات دخول مطابقة") }
            items(filtered, key = { it.id }) { record ->
                Card(
                    onClick = { editing = record },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                record.accessStatus.labelAr,
                                when (record.accessStatus) {
                                    AccessStatus.ENTERED -> OkGreen
                                    AccessStatus.DENIED -> WarnRed
                                    AccessStatus.EXITED -> Muted
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                locations.firstOrNull { it.id == record.locationId }?.name ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = Muted
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        HighlightedText(
                            record.personName,
                            terms,
                            MaterialTheme.typography.titleSmall.copy(color = Ink)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            buildList {
                                add(Dates.formatDate(record.entryDate, session.arabicDigits))
                                if (record.entryTime.isNotBlank()) add("دخول ${record.entryTime}")
                                if (record.exitTime.isNotBlank()) add("خروج ${record.exitTime}")
                                if (record.plateFull.isNotBlank()) add("لوحة ${record.plateFull}")
                                if (record.villaNumber.isNotBlank()) add("فيلا ${record.villaNumber}")
                                if (record.guardName.isNotBlank()) add(record.guardName)
                            }.joinToString("  ·  "),
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            maxLines = 2
                        )
                        if (record.accessStatus == AccessStatus.ENTERED) {
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton(text = "تسجيل خروج", onClick = {
                                scope.launch {
                                    val locationName = locations.firstOrNull { it.id == record.locationId }?.name ?: "—"
                                    runCatching {
                                        container.repo.saveAccess(
                                            record.copy(
                                                exitDate = Dates.todayEpochDay(),
                                                exitTime = Dates.nowTimeString(),
                                                accessStatus = AccessStatus.EXITED
                                            ),
                                            locationName
                                        )
                                    }
                                    notify("تم تسجيل الخروج")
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
                    "إضافة سجل دخول",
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
private fun AccessEditor(
    initial: AccessEntity?,
    locations: List<LocationEntity>,
    defaultLocationId: Long?,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var personName by remember(initial?.id) { mutableStateOf(initial?.personName ?: "") }
    var serial by remember(initial?.id) { mutableStateOf(initial?.serial ?: "") }
    var personType by remember(initial?.id) { mutableStateOf(initial?.personType ?: PersonType.VISITOR) }
    var plateFull by remember(initial?.id) { mutableStateOf(initial?.plateFull ?: "") }
    var villa by remember(initial?.id) { mutableStateOf(initial?.villaNumber ?: "") }
    var entryDate by remember(initial?.id) { mutableStateOf(initial?.entryDate ?: Dates.todayEpochDay()) }
    var entryTime by remember(initial?.id) { mutableStateOf(initial?.entryTime ?: Dates.nowTimeString()) }
    var exitDate by remember(initial?.id) { mutableStateOf(initial?.exitDate) }
    var exitTime by remember(initial?.id) { mutableStateOf(initial?.exitTime ?: "") }
    var guardName by remember(initial?.id) { mutableStateOf(initial?.guardName ?: "") }
    var status by remember(initial?.id) { mutableStateOf(initial?.accessStatus ?: AccessStatus.ENTERED) }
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
                if (initial == null) "تسجيل دخول" else "تعديل سجل الدخول",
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
            SectionCard(title = "بيانات الدخول") {
                AsmsTextField(personName, { personName = it }, "اسم الشخص")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(serial, { serial = it }, "الرقم التسلسلي (اختياري)")
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "نوع الشخص",
                    selected = personType.labelAr,
                    options = PersonType.entries.map { it.labelAr },
                    onSelect = { personType = PersonType.entries[it] }
                )
                Spacer(Modifier.height(8.dp))
                AsmsTextField(plateFull, { plateFull = it }, "رقم اللوحة")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(villa, { villa = it }, "رقم الفيلا")
                Spacer(Modifier.height(8.dp))
                DateField(label = "تاريخ الدخول", epochDay = entryDate, onChange = { entryDate = it ?: Dates.todayEpochDay() }, allowClear = false)
                Spacer(Modifier.height(8.dp))
                TimeField("وقت الدخول", entryTime, { entryTime = it })
                Spacer(Modifier.height(8.dp))
                DateField(label = "تاريخ الخروج", epochDay = exitDate, onChange = { exitDate = it })
                Spacer(Modifier.height(8.dp))
                TimeField("وقت الخروج", exitTime, { exitTime = it })
                Spacer(Modifier.height(8.dp))
                AsmsTextField(guardName, { guardName = it }, "اسم الحارس")
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "الحالة",
                    selected = status.labelAr,
                    options = AccessStatus.entries.map { it.labelAr },
                    onSelect = { status = AccessStatus.entries[it] }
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
                    if (personName.isBlank()) {
                        error = "اسم الشخص مطلوب"
                        return@PrimaryButton
                    }
                    if (location == null) {
                        error = "اختر الموقع"
                        return@PrimaryButton
                    }
                    saving = true
                    scope.launch {
                        val entity = (initial ?: AccessEntity(personName = personName, locationId = locationId)).copy(
                            personName = personName.trim(),
                            serial = serial.trim(),
                            personType = personType,
                            plateFull = plateFull.trim(),
                            villaNumber = villa.trim(),
                            entryDate = entryDate,
                            entryTime = entryTime.trim(),
                            exitDate = exitDate,
                            exitTime = exitTime.trim(),
                            guardName = guardName.trim(),
                            accessStatus = status,
                            notes = notes.trim(),
                            locationId = locationId
                        )
                        val result = runCatching { container.repo.saveAccess(entity, location.name) }
                        saving = false
                        result.onSuccess { onSaved("تم حفظ سجل الدخول") }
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
                label = "سجل الدخول " + initial.personName,
                note = "هذا السجل فقط. سجل الشخص نفسه لا يُحذف.",
                onDelete = { container.repo.deleteAccess(initial.id) },
                onDone = onClose
            )
        }
    }
}
