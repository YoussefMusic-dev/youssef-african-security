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
import com.african.security.core.Permissions
import com.african.security.data.AuthStatus
import com.african.security.data.LocationEntity
import com.african.security.data.VehicleEntity
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.components.DeleteRecordSection
import com.african.security.ui.components.AsmsTextField
import com.african.security.ui.components.DropdownField
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.HighlightedText
import com.african.security.ui.components.PrimaryButton
import com.african.security.ui.components.SearchBox
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.components.StatusPill
import com.african.security.ui.theme.CardWhite
import com.african.security.ui.theme.Ink
import com.african.security.ui.theme.Gold
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

@Composable
fun VehiclesScreen(
    focusId: Long?,
    startCreating: Boolean = false,
    onStartCreatingHandled: () -> Unit = {}
) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val arabic = session.arabicDigits
    val canEdit = Permissions.canEditPersons(session.role)

    val locations by container.repo.allLocations().collectAsStateWithLifecycle(initialValue = emptyList())
    var locationId by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    var authFilter by remember { mutableStateOf<AuthStatus?>(null) }
    var editing by remember { mutableStateOf<VehicleEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(startCreating) {
        if (startCreating) {
            creating = true
            onStartCreatingHandled()
        }
    }

    LaunchedEffect(focusId) {
        val id = focusId ?: return@LaunchedEffect
        runCatching { container.repo.vehicle(id) }.getOrNull()?.let { editing = it }
    }

    val source = if (locationId != null) container.repo.vehiclesIn(locationId!!) else container.repo.vehicles()
    val all by source.collectAsStateWithLifecycle(initialValue = emptyList())
    val terms = remember(query) { ArabicText.terms(query) }
    val filtered = remember(all, terms, authFilter) {
        all.filter { vehicle ->
            (authFilter == null || vehicle.authorization == authFilter) &&
                (terms.isEmpty() || terms.all { vehicle.searchBlob.contains(it) })
        }
    }

    if (editing != null || creating) {
        VehicleEditor(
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
            item {
                SearchBox(query, { query = it }, "بحث باللوحة، المالك، الماركة، الفيلا...")
            }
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
                        label = "التصريح",
                        selected = authFilter?.labelAr ?: "الكل",
                        options = listOf("الكل") + AuthStatus.entries.map { it.labelAr },
                        onSelect = { index -> authFilter = if (index == 0) null else AuthStatus.entries[index - 1] },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Text(
                    "النتائج: " + Dates.formatNumber(filtered.size.toLong(), arabic),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
            if (filtered.isEmpty()) {
                item { EmptyState("لا توجد مركبات مطابقة") }
            }
            items(filtered, key = { it.id }) { vehicle ->
                Card(
                    onClick = { if (canEdit) editing = vehicle },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                vehicle.authorization.labelAr,
                                when (vehicle.authorization) {
                                    AuthStatus.AUTHORIZED -> OkGreen
                                    AuthStatus.SUSPENDED -> WarnRed
                                    AuthStatus.PENDING -> com.african.security.ui.theme.Gold
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                locations.firstOrNull { it.id == vehicle.locationId }?.name ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = Muted
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        HighlightedText(
                            text = vehicle.plateFull.ifBlank { "بدون لوحة" },
                            terms = terms,
                            style = MaterialTheme.typography.titleSmall.copy(color = Ink)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            buildList {
                                if (vehicle.make.isNotBlank() || vehicle.model.isNotBlank()) {
                                    add((vehicle.make + " " + vehicle.model).trim())
                                }
                                if (vehicle.color.isNotBlank()) add(vehicle.color)
                                if (vehicle.ownerName.isNotBlank()) add(vehicle.ownerName)
                                if (vehicle.phone.isNotBlank()) add(vehicle.phone)
                                if (vehicle.villaNumber.isNotBlank()) add("فيلا ${vehicle.villaNumber}")
                            }.joinToString("  ·  "),
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            maxLines = 2
                        )
                    }
                }
            }
        }
        if (canEdit) {
            ExtendedFloatingActionButton(
            onClick = { creating = true },
            containerColor = Gold,
            contentColor = Navy,
            icon = { Icon(Icons.Default.Add, contentDescription = null, tint = Navy) },
            text = {
                Text(
                    "إضافة مركبة",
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
}

@Composable
private fun VehicleEditor(
    initial: VehicleEntity?,
    locations: List<LocationEntity>,
    defaultLocationId: Long?,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var plateLetters by remember(initial?.id) { mutableStateOf(initial?.plateLetters ?: "") }
    var plateNumbers by remember(initial?.id) { mutableStateOf(initial?.plateNumbers ?: "") }
    var plateFull by remember(initial?.id) { mutableStateOf(initial?.plateFull ?: "") }
    var make by remember(initial?.id) { mutableStateOf(initial?.make ?: "") }
    var model by remember(initial?.id) { mutableStateOf(initial?.model ?: "") }
    var color by remember(initial?.id) { mutableStateOf(initial?.color ?: "") }
    var ownerName by remember(initial?.id) { mutableStateOf(initial?.ownerName ?: "") }
    var personSerial by remember(initial?.id) { mutableStateOf(initial?.personSerial ?: "") }
    var villa by remember(initial?.id) { mutableStateOf(initial?.villaNumber ?: "") }
    var phone by remember(initial?.id) { mutableStateOf(initial?.phone ?: "") }
    var authorization by remember(initial?.id) {
        mutableStateOf(initial?.authorization ?: AuthStatus.AUTHORIZED)
    }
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
                if (initial == null) "إضافة مركبة" else "تعديل المركبة",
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
            SectionCard(title = "بيانات المركبة") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsmsTextField(plateLetters, { plateLetters = it }, "حروف اللوحة", modifier = Modifier.weight(1f))
                    AsmsTextField(plateNumbers, { plateNumbers = it }, "أرقام اللوحة", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "رقم اللوحة الكامل: " +
                        (listOf(plateLetters.trim(), plateNumbers.trim()).filter { it.isNotBlank() }
                            .joinToString(" ").ifBlank { "—" }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Navy
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsmsTextField(make, { make = it }, "الماركة", modifier = Modifier.weight(1f))
                    AsmsTextField(model, { model = it }, "الطراز", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                AsmsTextField(color, { color = it }, "اللون")
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "حالة التصريح",
                    selected = authorization.labelAr,
                    options = AuthStatus.entries.map { it.labelAr },
                    onSelect = { authorization = AuthStatus.entries[it] }
                )
            }
            Spacer(Modifier.height(10.dp))
            SectionCard(title = "المالك والموقع") {
                AsmsTextField(ownerName, { ownerName = it }, "اسم المالك")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(personSerial, { personSerial = it }, "الرقم التسلسلي للشخص")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(villa, { villa = it }, "رقم الفيلا")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(phone, { phone = it }, "الهاتف", keyboardType = KeyboardType.Phone)
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "الموقع",
                    selected = locations.firstOrNull { it.id == locationId }?.name ?: "اختر الموقع",
                    options = locations.map { it.name },
                    onSelect = { index -> locationId = locations[index].id }
                )
                Spacer(Modifier.height(8.dp))
                AsmsTextField(notes, { notes = it }, "ملاحظات", singleLine = false, minLines = 3)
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
                    if (location == null) {
                        error = "اختر الموقع"
                        return@PrimaryButton
                    }
                    if (plateFull.isBlank() && plateLetters.isBlank() && plateNumbers.isBlank()) {
                        error = "أدخل بيانات اللوحة"
                        return@PrimaryButton
                    }
                    saving = true
                    scope.launch {
                        val entity = (initial ?: VehicleEntity(
                            plateFull = plateFull,
                            locationId = locationId
                        )).copy(
                            plateLetters = plateLetters.trim(),
                            plateNumbers = plateNumbers.trim(),
                            plateFull = plateFull.trim(),
                            make = make.trim(),
                            model = model.trim(),
                            color = color.trim(),
                            ownerName = ownerName.trim(),
                            personSerial = personSerial.trim(),
                            villaNumber = villa.trim(),
                            phone = phone.trim(),
                            authorization = authorization,
                            notes = notes.trim(),
                            locationId = locationId
                        )
                        val result = runCatching { container.repo.saveVehicle(entity, location.name) }
                        saving = false
                        result.onSuccess { onSaved("تم حفظ المركبة ${entity.plateFull}") }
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
                label = "المركبة " + initial.plateFull,
                note = "سجلات الدخول والبلاغات المرتبطة تبقى محفوظة كما هي.",
                onDelete = { container.repo.deleteVehicle(initial.id) },
                onDone = onClose
            )
        }
    }
}
