package com.african.security.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.core.ArabicText
import com.african.security.core.Dates
import com.african.security.core.Permissions
import com.african.security.core.SearchKind
import com.african.security.core.SearchRowData
import com.african.security.data.LocationStats
import com.african.security.export.ShareUtil
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.ReportRunner
import com.african.security.ui.components.AddPersonButton
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.FileReadyDialog
import com.african.security.ui.components.GoldButton
import com.african.security.ui.components.HighlightedText
import com.african.security.ui.components.LogoMark
import com.african.security.ui.components.SearchBox
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.components.StatCard
import com.african.security.ui.components.StatusPill
import com.african.security.ui.theme.Border
import com.african.security.ui.theme.CardWhite
import com.african.security.ui.theme.Gold
import com.african.security.ui.theme.GoldSoft
import com.african.security.ui.theme.Ink
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.NavyDark
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DashboardScreen(
    onOpenPerson: (Long) -> Unit,
    onOpenKind: (SearchKind, Long) -> Unit,
    onOpenLocation: (Long) -> Unit,
    onAddPerson: () -> Unit,
    onOpenPersons: () -> Unit,
    onAddLocation: () -> Unit,
    onAddVehicle: () -> Unit,
    onAddVisitor: () -> Unit
) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val arabic = session.arabicDigits

    val totals by container.repo.totals().collectAsStateWithLifecycle(initialValue = null)
    val stats by container.repo.locationStats().collectAsStateWithLifecycle(initialValue = emptyList())
    val allowed = session.allowedLocationIds()
    val visibleStats = remember(stats, allowed) {
        if (allowed == null) stats else stats.filter { allowed.contains(it.id) }
    }

    var query by remember { mutableStateOf("") }
    var terms by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<SearchRowData>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var locationFilter by remember { mutableStateOf<Long?>(null) }
    var exported by remember { mutableStateOf<File?>(null) }
    var exportedMime by remember { mutableStateOf(ShareUtil.MIME_PDF) }
    val logo = remember(session.logoVersion) { container.logo.load() }

    // بحث تلقائي أثناء الكتابة: بدون زر وبدون Enter
    LaunchedEffect(query, locationFilter) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            results = emptyList()
            terms = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(160)
        val ids = if (locationFilter != null) listOf(locationFilter!!) else session.allowedLocationIds()
        val found = runCatching { container.repo.search(trimmed, ids) }.getOrDefault(emptyList())
        results = found
        terms = ArabicText.terms(trimmed)
        searching = false
    }

    fun exportAll() {
        scope.launch {
            val table = ReportRunner.tableFor(
                container.repo, ReportRunner.RecordType.PERSONS, null, arabic, true, true
            )
            if (table.rows.isEmpty()) {
                notify("لا توجد سجلات للتصدير")
                return@launch
            }
            exported = ReportRunner.exportExcel(context, table, "كل المواقع", "سجلات_الأشخاص_كل_المواقع")
            exportedMime = ShareUtil.MIME_XLSX
        }
    }

    fun exportExcel(location: LocationStats) {
        scope.launch {
            val table = ReportRunner.tableFor(
                container.repo, ReportRunner.RecordType.PERSONS, location.id, arabic, true, false
            )
            if (table.rows.isEmpty()) {
                notify("لا توجد سجلات في ${location.name}")
                return@launch
            }
            exported = ReportRunner.exportExcel(context, table, location.name, "سجلات_${location.name}")
            exportedMime = ShareUtil.MIME_XLSX
        }
    }

    fun exportPdf(location: LocationStats) {
        scope.launch {
            val table = ReportRunner.tableFor(
                container.repo, ReportRunner.RecordType.PERSONS, location.id, arabic, false, false
            )
            if (table.rows.isEmpty()) {
                notify("لا توجد سجلات في ${location.name}")
                return@launch
            }
            val spec = ReportRunner.singleSpec(table, "سجلات الأشخاص", location.name, arabic)
            exported = ReportRunner.exportPdf(context, listOf(spec), logo, "سجلات_${location.name}")
            exportedMime = ShareUtil.MIME_PDF
        }
    }

    fun printLocation(location: LocationStats) {
        scope.launch {
            val table = ReportRunner.tableFor(
                container.repo, ReportRunner.RecordType.PERSONS, location.id, arabic, false, false
            )
            if (table.rows.isEmpty()) {
                notify("لا توجد سجلات في ${location.name}")
                return@launch
            }
            val spec = ReportRunner.singleSpec(table, "سجلات الأشخاص", location.name, arabic)
            ReportRunner.print(context, listOf(spec), logo, "سجلات ${location.name}")
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeaderCard(
                logoSize = 56,
                companyName = "شركة الأمن والحراسة الأفريقية",
                appName = "نظام إدارة الأمن",
                dateText = Dates.formatDate(Dates.todayEpochDay(), arabic),
                userName = session.displayName,
                roleName = session.role.labelAr
            )
        }

        if (stats.isEmpty()) {
            item {
                SectionCard(title = "ابدأ من هنا") {
                    Text(
                        "لا يوجد أي موقع بعد. أضف أول موقع ثم أول شخص، وستظهر كل الأعداد في هذه الصفحة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Navy
                    )
                    Spacer(Modifier.height(12.dp))
                    AddPersonButton(onClick = onAddLocation, text = "إضافة أول موقع")
                    Spacer(Modifier.height(10.dp))
                    AddPersonButton(onClick = onAddPerson, text = "إضافة أول شخص")
                }
            }
        }

        item {
            SectionCard(title = "إضافة سريعة") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AddPersonButton(onClick = onAddPerson, text = "شخص", modifier = Modifier.weight(1f))
                    AddPersonButton(onClick = onAddVehicle, text = "مركبة", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AddPersonButton(onClick = onAddVisitor, text = "زائر", modifier = Modifier.weight(1f))
                    AddPersonButton(onClick = onAddLocation, text = "موقع", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                SecondaryButton(text = "تصدير Excel لكل السجلات", onClick = { exportAll() })
            }
        }

        item {
            SectionCard(title = "البحث الموحّد") {
                SearchBox(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "ابحث بالاسم أو الهاتف أو اللوحة أو الفيلا"
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = locationFilter == null,
                            onClick = { locationFilter = null },
                            label = { Text("كل المواقع") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Navy,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    items(visibleStats, key = { it.id }) { stat ->
                        FilterChip(
                            selected = locationFilter == stat.id,
                            onClick = { locationFilter = if (locationFilter == stat.id) null else stat.id },
                            label = { Text(stat.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Navy,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                if (query.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            searching -> "جارٍ البحث..."
                            results.isEmpty() -> "لا توجد نتائج مطابقة لـ \"$query\""
                            else -> "عدد النتائج: " + Dates.formatNumber(results.size.toLong(), arabic)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (results.isEmpty() && !searching) WarnRed else Muted
                    )
                }
            }
        }

        if (query.isNotBlank()) {
            if (results.isEmpty() && !searching) {
                item { EmptyState("لا توجد نتائج. جرّب جزءًا من الاسم أو رقم الهاتف أو اللوحة.") }
            }
            items(results, key = { it.kind.name + "-" + it.id }) { row ->
                SearchResultCard(
                    row = row,
                    terms = terms,
                    arabic = arabic,
                    onClick = {
                        when (row.kind) {
                            SearchKind.PERSON -> onOpenPerson(row.id)
                            else -> onOpenKind(row.kind, row.id)
                        }
                    }
                )
            }
        } else {
            item {
                SectionCard(title = "الإحصائيات العامة") {
                    val t = totals
                    if (t == null) {
                        Text("جارٍ التحميل...", style = MaterialTheme.typography.bodySmall, color = Muted)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard("كل السجلات", (t.persons + t.vehicles + t.visitors).toLong(), Navy, Modifier.weight(1f))
                            StatCard("الأشخاص", t.persons.toLong(), Navy, Modifier.weight(1f))
                            StatCard("المركبات", t.vehicles.toLong(), Navy, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard("الملاك", t.owners.toLong(), Gold, Modifier.weight(1f))
                            StatCard("المستأجرون", t.tenants.toLong(), Gold, Modifier.weight(1f))
                            StatCard("السائقون", t.drivers.toLong(), Gold, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard("الزوار", t.visitors.toLong(), Navy, Modifier.weight(1f))
                            StatCard("نشط", t.active.toLong(), OkGreen, Modifier.weight(1f))
                            StatCard("غير نشط", t.inactive.toLong(), WarnRed, Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                Text(
                    "المواقع وعدد السجلات",
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (visibleStats.isEmpty()) {
                item { EmptyState("لا توجد مواقع بعد. أضف أول موقع من قسم المواقع.") }
            }

            items(visibleStats, key = { it.id }) { stat ->
                LocationCard(
                    stat = stat,
                    arabic = arabic,
                    canExport = Permissions.canExport(session.role),
                    onOpen = { onOpenLocation(stat.id) },
                    onExcel = { exportExcel(stat) },
                    onPdf = { exportPdf(stat) },
                    onPrint = { printLocation(stat) }
                )
            }
        }
    }

    FileReadyDialog(file = exported, mime = exportedMime, onDismiss = { exported = null })
}

@Composable
private fun HeaderCard(
    logoSize: Int,
    companyName: String,
    appName: String,
    dateText: String,
    userName: String,
    roleName: String
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = NavyDark),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LogoMark(logoSize.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(companyName, color = Color.White, style = MaterialTheme.typography.titleSmall)
                Text(appName, color = GoldSoft, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                val who = if (roleName.isBlank() || roleName == userName) userName else "$userName · $roleName"
                Text("$dateText   ·   $who", color = Color(0xFFB9C6D6), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    row: SearchRowData,
    terms: List<String>,
    arabic: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(row.kind.labelAr, Navy)
                Spacer(Modifier.width(8.dp))
                if (row.serial.isNotBlank()) {
                    Text(row.serial, style = MaterialTheme.typography.labelSmall, color = Muted)
                }
                Spacer(Modifier.weight(1f))
                if (row.status.isNotBlank()) {
                    StatusPill(statusLabel(row.status), statusColor(row.status))
                }
            }
            Spacer(Modifier.height(6.dp))
            HighlightedText(
                text = row.title.ifBlank { "بدون اسم" },
                terms = terms,
                style = MaterialTheme.typography.titleSmall.copy(color = Ink),
                maxLines = 2
            )
            Spacer(Modifier.height(4.dp))
            val details = buildList {
                if (row.locationName.isNotBlank()) add("الموقع: ${row.locationName}")
                if (row.villa.isNotBlank()) add("فيلا ${row.villa}")
                if (row.phone.isNotBlank()) add("هاتف ${row.phone}")
                if (row.plate.isNotBlank()) add("لوحة ${row.plate}")
            }
            Text(
                details.joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun LocationCard(
    stat: LocationStats,
    arabic: Boolean,
    canExport: Boolean,
    onOpen: () -> Unit,
    onExcel: () -> Unit,
    onPdf: () -> Unit,
    onPrint: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (stat.archived) Muted else Gold)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stat.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    Dates.formatNumber(stat.total.toLong(), arabic) + " سجل",
                    style = MaterialTheme.typography.titleSmall,
                    color = Navy,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "أشخاص " + Dates.formatNumber(stat.persons.toLong(), arabic) +
                    "  ·  مركبات " + Dates.formatNumber(stat.vehicles.toLong(), arabic) +
                    "  ·  زوار " + Dates.formatNumber(stat.visitors.toLong(), arabic) +
                    "  ·  بلاغات " + Dates.formatNumber(stat.incidents.toLong(), arabic),
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GoldButton(text = "عرض", onClick = onOpen)
                if (canExport) {
                    SecondaryButton(text = "Excel", onClick = onExcel)
                    SecondaryButton(text = "PDF", onClick = onPdf)
                    SecondaryButton(text = "طباعة", onClick = onPrint)
                }
            }
        }
    }
}

fun statusLabel(raw: String): String = when (raw) {
    "ACTIVE" -> "نشط"
    "INACTIVE" -> "غير نشط"
    "EXPIRED" -> "منتهي"
    "AUTHORIZED" -> "مصرّح"
    "PENDING" -> "قيد المراجعة"
    "SUSPENDED" -> "موقوف"
    "INSIDE" -> "بالداخل"
    "EXITED" -> "خرج"
    "CANCELLED" -> "ملغي"
    "ENTERED" -> "دخول"
    "DENIED" -> "مرفوض"
    "OPEN" -> "مفتوح"
    "UNDER_REVIEW" -> "قيد المراجعة"
    "CLOSED" -> "مغلق"
    else -> raw
}

fun statusColor(raw: String): Color = when (raw) {
    "ACTIVE", "AUTHORIZED", "INSIDE", "ENTERED" -> OkGreen
    "EXPIRED", "SUSPENDED", "DENIED", "CANCELLED" -> WarnRed
    else -> Gold
}
