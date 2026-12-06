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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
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
import com.african.security.data.IncidentEntity
import com.african.security.data.IncidentStatus
import com.african.security.data.LocationEntity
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
import java.time.ZoneId

private val INCIDENT_TYPES = listOf("تسلل", "سرقة", "مشاجرة", "إصابة", "حريق", "إتلاف ممتلكات", "أخرى")

@Composable
fun IncidentsScreen(focusId: Long?) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val arabic = session.arabicDigits

    val locations by container.repo.allLocations().collectAsStateWithLifecycle(initialValue = emptyList())
    var locationId by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<IncidentStatus?>(null) }
    var editing by remember { mutableStateOf<IncidentEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(focusId) {
        val id = focusId ?: return@LaunchedEffect
        runCatching { container.repo.incident(id) }.getOrNull()?.let { editing = it }
    }

    val source = if (locationId != null) container.repo.incidentsIn(locationId!!) else container.repo.incidents()
    val all by source.collectAsStateWithLifecycle(initialValue = emptyList())
    val terms = remember(query) { ArabicText.terms(query) }
    val filtered = remember(all, terms, statusFilter) {
        all.filter { incident ->
            (statusFilter == null || incident.status == statusFilter) &&
                (terms.isEmpty() || terms.all { incident.searchBlob.contains(it) })
        }
    }

    if (editing != null || creating) {
        IncidentEditor(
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
            item { SearchBox(query, { query = it }, "بحث برقم البلاغ، النوع، الوصف...") }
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
                        options = listOf("الكل") + IncidentStatus.entries.map { it.labelAr },
                        onSelect = { index -> statusFilter = if (index == 0) null else IncidentStatus.entries[index - 1] },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (filtered.isEmpty()) item { EmptyState("لا توجد بلاغات مطابقة") }
            items(filtered, key = { it.id }) { incident ->
                Card(
                    onClick = { editing = incident },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                incident.status.labelAr,
                                when (incident.status) {
                                    IncidentStatus.OPEN -> WarnRed
                                    IncidentStatus.UNDER_REVIEW -> Gold
                                    IncidentStatus.CLOSED -> OkGreen
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            Text(incident.incidentNumber, style = MaterialTheme.typography.labelSmall, color = Muted)
                        }
                        Spacer(Modifier.height(6.dp))
                        HighlightedText(
                            incident.type,
                            terms,
                            MaterialTheme.typography.titleSmall.copy(color = Ink)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            buildList {
                                add(Dates.formatDateTime(incident.dateTime, arabic))
                                add(locations.firstOrNull { it.id == incident.locationId }?.name ?: "—")
                                if (incident.guardName.isNotBlank()) add(incident.guardName)
                            }.joinToString("  ·  "),
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                        if (incident.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                incident.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = Ink,
                                maxLines = 2
                            )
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
                    "إضافة بلاغ",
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
private fun IncidentEditor(
    initial: IncidentEntity?,
    locations: List<LocationEntity>,
    defaultLocationId: Long?,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var type by remember(initial?.id) { mutableStateOf(initial?.type ?: "") }
    var dateEpoch by remember(initial?.id) {
        mutableStateOf(initial?.let { Dates.epochDayToDate(it.dateTime).toEpochDay() } ?: Dates.todayEpochDay())
    }
    var timeText by remember(initial?.id) {
        mutableStateOf(initial?.let { Dates.formatTime(it.dateTime) } ?: Dates.nowTimeString())
    }
    var description by remember(initial?.id) { mutableStateOf(initial?.description ?: "") }
    var persons by remember(initial?.id) { mutableStateOf(initial?.personsInvolved ?: "") }
    var guardName by remember(initial?.id) { mutableStateOf(initial?.guardName ?: "") }
    var actions by remember(initial?.id) { mutableStateOf(initial?.actionsTaken ?: "") }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: IncidentStatus.OPEN) }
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
                if (initial == null) "بلاغ أمني جديد" else "تعديل البلاغ",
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
            SectionCard(title = "بيانات البلاغ") {
                if (initial != null) {
                    Text(
                        "رقم البلاغ: ${initial.incidentNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                    Spacer(Modifier.height(8.dp))
                }
                AsmsTextField(type, { type = it }, "نوع البلاغ")
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(INCIDENT_TYPES) { preset ->
                        AssistChip(onClick = { type = preset }, label = { Text(preset) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "الموقع",
                    selected = locations.firstOrNull { it.id == locationId }?.name ?: "اختر الموقع",
                    options = locations.map { it.name },
                    onSelect = { index -> locationId = locations[index].id }
                )
                Spacer(Modifier.height(8.dp))
                DateField(label = "التاريخ", epochDay = dateEpoch, onChange = { dateEpoch = it ?: Dates.todayEpochDay() }, allowClear = false)
                Spacer(Modifier.height(8.dp))
                TimeField("الوقت", timeText, { timeText = it })
                Spacer(Modifier.height(8.dp))
                AsmsTextField(description, { description = it }, "وصف البلاغ", singleLine = false, minLines = 3)
                Spacer(Modifier.height(8.dp))
                AsmsTextField(persons, { persons = it }, "الأشخاص المعنيون")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(guardName, { guardName = it }, "اسم الحارس")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(actions, { actions = it }, "الإجراءات المتخذة", singleLine = false, minLines = 2)
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "حالة البلاغ",
                    selected = status.labelAr,
                    options = IncidentStatus.entries.map { it.labelAr },
                    onSelect = { status = IncidentStatus.entries[it] }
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
                text = if (saving) "جارٍ الحفظ..." else "حفظ البلاغ",
                onClick = {
                    val location = locations.firstOrNull { it.id == locationId }
                    if (type.isBlank()) {
                        error = "نوع البلاغ مطلوب"
                        return@PrimaryButton
                    }
                    if (location == null) {
                        error = "اختر الموقع"
                        return@PrimaryButton
                    }
                    saving = true
                    scope.launch {
                        val parts = timeText.split(':', ' ', '.').mapNotNull { it.trim().toIntOrNull() }
                        val hour = parts.getOrElse(0) { 0 }.coerceIn(0, 23)
                        val minute = parts.getOrElse(1) { 0 }.coerceIn(0, 59)
                        val millis = Dates.epochDayToDate(dateEpoch)
                            .atTime(hour, minute)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                        val entity = (initial ?: IncidentEntity(type = type, locationId = locationId)).copy(
                            type = type.trim(),
                            locationId = locationId,
                            dateTime = millis,
                            description = description.trim(),
                            personsInvolved = persons.trim(),
                            guardName = guardName.trim(),
                            actionsTaken = actions.trim(),
                            status = status,
                            notes = notes.trim()
                        )
                        val result = runCatching { container.repo.saveIncident(entity, location.name) }
                        saving = false
                        result.onSuccess { onSaved("تم حفظ البلاغ") }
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
                label = "البلاغ " + initial.incidentNumber + " - " + initial.type,
                note = "هذا البلاغ فقط.",
                onDelete = { container.repo.deleteIncident(initial.id) },
                onDone = onClose
            )
        }
    }
}
