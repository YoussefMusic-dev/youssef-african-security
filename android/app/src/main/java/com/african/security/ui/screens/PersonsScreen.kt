package com.african.security.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding

import androidx.compose.ui.text.font.FontWeight
import com.african.security.ui.components.AddPersonButton
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.foundation.lazy.rememberLazyListState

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
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.core.ArabicText
import com.african.security.core.Dates
import com.african.security.core.Permissions
import com.african.security.data.LocationEntity
import com.african.security.data.PersonEntity
import com.african.security.data.PersonType
import com.african.security.data.RecordStatus
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.ReportRunner
import com.african.security.export.ShareUtil
import com.african.security.ui.components.AsmsTextField
import com.african.security.ui.components.ConfirmDialog
import com.african.security.ui.components.DateField
import com.african.security.ui.components.DropdownField
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.GoldButton
import com.african.security.ui.components.HighlightedText
import com.african.security.ui.components.PrimaryButton
import com.african.security.ui.components.SearchBox
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.components.StatusPill
import com.african.security.ui.theme.CardWhite
import com.african.security.ui.theme.Ink
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

@Composable
fun PersonsScreen(
    focusId: Long?,
    onOpenPerson: (Long) -> Unit,
    initialLocation: Long?,
    startCreating: Boolean = false,
    onStartCreatingHandled: () -> Unit = {}
) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val arabic = session.arabicDigits
    val canEdit = Permissions.canEditPersons(session.role)

    val locations by container.repo.allLocations().collectAsStateWithLifecycle(initialValue = emptyList())
    var locationId by remember { mutableStateOf<Long?>(initialLocation) }
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<PersonType?>(null) }
    var statusFilter by remember { mutableStateOf<RecordStatus?>(null) }
    var editing by remember { mutableStateOf<PersonEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(startCreating) {
        if (startCreating) {
            creating = true
            onStartCreatingHandled()
        }
    }

    LaunchedEffect(initialLocation) {
        if (initialLocation != null) locationId = initialLocation
    }
    LaunchedEffect(focusId) {
        val id = focusId ?: return@LaunchedEffect
        runCatching { container.repo.person(id) }.getOrNull()?.let { editing = it }
    }

    val source = if (locationId != null) container.repo.personsIn(locationId!!) else container.repo.persons()
    val all by source.collectAsStateWithLifecycle(initialValue = emptyList())
    val terms = remember(query) { ArabicText.terms(query) }
    val filtered = remember(all, terms, typeFilter, statusFilter) {
        all.filter { person ->
            (typeFilter == null || person.personType == typeFilter) &&
                (statusFilter == null || person.status == statusFilter) &&
                (terms.isEmpty() || terms.all { person.searchBlob.contains(it) })
        }.sortedWith(
            compareByDescending<PersonEntity> { p ->
                if (terms.isEmpty()) 0 else terms.count { ArabicText.normalize(p.fullName).contains(it) }
            }.thenByDescending { it.updatedAt }
        )
    }

    if (editing != null || creating) {
        PersonEditor(
            initial = editing,
            locations = locations,
            defaultLocationId = locationId ?: locations.firstOrNull()?.id,
            onClose = { editing = null; creating = false },
            onSaved = { message ->
                editing = null
                creating = false
                query = ""
                typeFilter = null
                statusFilter = null
                locationId = null
                notify(message)
                scope.launch { runCatching { listState.animateScrollToItem(0) } }
            }
        )
        return
    }

    if (importing) {
        ImportPersonsScreen(
            defaultLocation = locations.firstOrNull { it.id == locationId }?.name,
            onClose = { importing = false },
            onDone = {
                importing = false
                notify(it)
            }
        )
        return
    }

    fun exportExcel() {
        scope.launch {
            val table = ReportRunner.tableFor(
                container.repo,
                ReportRunner.RecordType.PERSONS,
                locationId,
                arabic,
                detailed = true,
                includeLocation = locationId == null
            )
            if (table.rows.isEmpty()) {
                notify("لا توجد سجلات للتصدير")
                return@launch
            }
            val name = locations.firstOrNull { it.id == locationId }?.name ?: "كل_المواقع"
            val file = ReportRunner.exportExcel(context, table, name, "سجلات_الأشخاص_$name")
            notify("تم إنشاء الملف: ${file.name}")
            ShareUtil.share(context, file, ShareUtil.MIME_XLSX, "مشاركة ملف Excel")
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                AddPersonButton(onClick = { creating = true })
            }
            item {
                SearchBox(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "بحث سريع: اسم، هاتف، لوحة، فيلا، رقم تسلسلي"
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(text = "استيراد من Excel", onClick = { importing = true })
                    if (Permissions.canExport(session.role)) {
                        SecondaryButton(text = "تصدير Excel", onClick = { exportExcel() })
                    }
                }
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
                        label = "النوع",
                        selected = typeFilter?.labelAr ?: "الكل",
                        options = listOf("الكل") + PersonType.entries.map { it.labelAr },
                        onSelect = { index -> typeFilter = if (index == 0) null else PersonType.entries[index - 1] },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownField(
                        label = "الحالة",
                        selected = statusFilter?.labelAr ?: "الكل",
                        options = listOf("الكل") + RecordStatus.entries.map { it.labelAr },
                        onSelect = { index -> statusFilter = if (index == 0) null else RecordStatus.entries[index - 1] },
                        modifier = Modifier.weight(1f)
                    )
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        Text(
                            "النتائج: " + Dates.formatNumber(filtered.size.toLong(), arabic),
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (all.isEmpty()) "لا توجد سجلات بعد. ابدأ بإضافة أول شخص."
                            else "لا توجد سجلات مطابقة للبحث أو الفلتر الحالي.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        AddPersonButton(onClick = { creating = true }, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
            }

            items(filtered, key = { it.id }) { person ->
                PersonRow(
                    person = person,
                    terms = terms,
                    arabic = arabic,
                    locationName = locations.firstOrNull { it.id == person.locationId }?.name ?: "—",
                    onClick = { onOpenPerson(person.id) }
                )
            }
        }

        ExtendedFloatingActionButton(
            onClick = { creating = true },
            containerColor = Navy,
            contentColor = Color.White,
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = {
                Text(
                    "إضافة شخص",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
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
private fun PersonRow(
    person: PersonEntity,
    terms: List<String>,
    arabic: Boolean,
    locationName: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(person.personType.labelAr, Navy)
                Spacer(Modifier.width(6.dp))
                StatusPill(
                    person.status.labelAr,
                    when (person.status) {
                        RecordStatus.ACTIVE -> OkGreen
                        RecordStatus.EXPIRED -> WarnRed
                        RecordStatus.INACTIVE -> Muted
                    }
                )
                Spacer(Modifier.weight(1f))
                Text(person.serial, style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Spacer(Modifier.height(6.dp))
            HighlightedText(
                text = person.fullName,
                terms = terms,
                style = MaterialTheme.typography.titleSmall.copy(color = Ink),
                maxLines = 2
            )
            Spacer(Modifier.height(4.dp))
            Text(
                buildList {
                    add(locationName)
                    if (person.villaNumber.isNotBlank()) add("فيلا ${person.villaNumber}")
                    if (person.phone.isNotBlank()) add(person.phone)
                    if (person.plateFull.isNotBlank()) add("لوحة ${person.plateFull}")
                    add("تسجيل " + Dates.formatDate(person.registrationDate, arabic))
                }.joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun PersonEditor(
    initial: PersonEntity?,
    locations: List<LocationEntity>,
    defaultLocationId: Long?,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    val arabic = container.session.arabicDigits

    var fullName by remember(initial?.id) { mutableStateOf(initial?.fullName ?: "") }
    var personType by remember(initial?.id) { mutableStateOf(initial?.personType ?: PersonType.OWNER) }
    var villa by remember(initial?.id) { mutableStateOf(initial?.villaNumber ?: "") }
    var plateLetters by remember(initial?.id) { mutableStateOf(initial?.plateLetters ?: "") }
    var plateNumbers by remember(initial?.id) { mutableStateOf(initial?.plateNumbers ?: "") }
    var plateFull by remember(initial?.id) { mutableStateOf(initial?.plateFull ?: "") }
    var phone by remember(initial?.id) { mutableStateOf(initial?.phone ?: "") }
    var phoneAlt by remember(initial?.id) { mutableStateOf(initial?.phoneAlt ?: "") }
    var nationalId by remember(initial?.id) { mutableStateOf(initial?.nationalId ?: "") }
    var registrationDate by remember(initial?.id) {
        mutableStateOf(initial?.registrationDate ?: Dates.todayEpochDay())
    }
    var expirationDate by remember(initial?.id) { mutableStateOf(initial?.expirationDate) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes ?: "") }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: RecordStatus.ACTIVE) }
    var locationId by remember(initial?.id) {
        mutableStateOf(initial?.locationId ?: defaultLocationId ?: locations.firstOrNull()?.id ?: 0L)
    }
    var error by remember { mutableStateOf<String?>(null) }
    var duplicate by remember { mutableStateOf<PersonEntity?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun persist() {
        val location = locations.firstOrNull { it.id == locationId }
        if (location == null) {
            error = "اختر الموقع أولًا"
            return
        }
        saving = true
        scope.launch {
            val entity = (initial ?: PersonEntity(fullName = fullName, locationId = locationId)).copy(
                fullName = fullName.trim(),
                personType = personType,
                villaNumber = villa.trim(),
                plateLetters = plateLetters.trim(),
                plateNumbers = plateNumbers.trim(),
                plateFull = plateFull.ifBlank { (plateLetters.trim() + " " + plateNumbers.trim()).trim() },
                phone = phone.trim(),
                phoneAlt = phoneAlt.trim(),
                nationalId = nationalId.trim(),
                registrationDate = registrationDate,
                expirationDate = expirationDate,
                notes = notes.trim(),
                status = status,
                locationId = locationId
            )
            val result = runCatching { container.repo.savePerson(entity, location.name) }
            saving = false
            result.onSuccess { onSaved("تم حفظ سجل ${entity.fullName}") }
                .onFailure { error = it.message ?: "تعذر الحفظ" }
        }
    }

    fun attemptSave() {
        if (fullName.isBlank()) {
            error = "الاسم الكامل مطلوب"
            return
        }
        if (locations.isEmpty()) {
            error = "أضف موقعًا أولًا من قسم المواقع"
            return
        }
        error = null
        scope.launch {
            val found = runCatching { container.repo.findDuplicate(fullName, phone, villa) }.getOrNull()
            if (found != null && found.id != (initial?.id ?: 0L)) {
                duplicate = found
            } else {
                persist()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (initial == null) "إضافة شخص جديد" else "تعديل بيانات الشخص",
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
            SectionCard(title = "البيانات الأساسية") {
                Text(
                    if (initial == null) "الرقم التسلسلي: يُولَّد تلقائيًا عند الحفظ"
                    else "الرقم التسلسلي: ${initial.serial}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                Spacer(Modifier.height(8.dp))
                AsmsTextField(fullName, { fullName = it }, "الاسم الكامل (عربي أو إنجليزي)")
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "نوع الشخص",
                    selected = personType.labelAr,
                    options = PersonType.entries.map { it.labelAr },
                    onSelect = { personType = PersonType.entries[it] }
                )
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "الموقع",
                    selected = locations.firstOrNull { it.id == locationId }?.name ?: "اختر الموقع",
                    options = locations.map { it.name },
                    onSelect = { index -> locationId = locations[index].id }
                )
                Spacer(Modifier.height(8.dp))
                AsmsTextField(villa, { villa = it }, "رقم الفيلا / الوحدة")
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "حالة السجل",
                    selected = status.labelAr,
                    options = RecordStatus.entries.map { it.labelAr },
                    onSelect = { status = RecordStatus.entries[it] }
                )
            }

            Spacer(Modifier.height(10.dp))

            SectionCard(title = "المركبة والأرقام") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsmsTextField(
                        plateLetters,
                        { plateLetters = it },
                        "حروف اللوحة",
                        modifier = Modifier.weight(1f)
                    )
                    AsmsTextField(
                        plateNumbers,
                        { plateNumbers = it },
                        "أرقام اللوحة",
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Text
                    )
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
                AsmsTextField(phone, { phone = it }, "رقم الهاتف", keyboardType = KeyboardType.Phone)
                Spacer(Modifier.height(8.dp))
                AsmsTextField(phoneAlt, { phoneAlt = it }, "رقم هاتف بديل", keyboardType = KeyboardType.Phone)
                Spacer(Modifier.height(8.dp))
                AsmsTextField(nationalId, { nationalId = it }, "الرقم القومي (اختياري)", keyboardType = KeyboardType.Number)
            }

            Spacer(Modifier.height(10.dp))

            SectionCard(title = "التواريخ والملاحظات") {
                DateField(
                    label = "تاريخ التسجيل",
                    epochDay = registrationDate,
                    onChange = { registrationDate = it ?: Dates.todayEpochDay() },
                    allowClear = false
                )
                Spacer(Modifier.height(8.dp))
                DateField(
                    label = "تاريخ الانتهاء (اختياري)",
                    epochDay = expirationDate,
                    onChange = { expirationDate = it }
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
                text = if (saving) "جارٍ الحفظ..." else "حفظ السجل",
                onClick = { attemptSave() },
                enabled = !saving,
                modifier = Modifier.weight(1f)
            )
            SecondaryButton(text = "إلغاء", onClick = onClose)
        }
    }

    val dup = duplicate
    if (dup != null) {
        ConfirmDialog(
            title = "سجل مشابه موجود",
            message = "يوجد سجل بالاسم والهاتف والوحدة نفسها: ${dup.fullName} (${dup.serial}). هل تريد الحفظ على أي حال؟",
            confirmText = "حفظ على أي حال",
            onConfirm = {
                duplicate = null
                persist()
            },
            onDismiss = { duplicate = null }
        )
    }
}
