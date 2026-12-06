package com.african.security.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.core.Dates
import com.african.security.core.Permissions
import com.african.security.export.ShareUtil
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.ReportRunner
import com.african.security.ui.components.AddPersonButton
import com.african.security.ui.components.DropdownField
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.FileReadyDialog
import com.african.security.ui.components.GoldButton
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ReportsScreen(onOpenImport: () -> Unit = {}) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val arabic = session.arabicDigits
    val canExport = Permissions.canExport(session.role)

    val stats by container.repo.locationStats().collectAsStateWithLifecycle(initialValue = emptyList())
    var type by remember { mutableStateOf(ReportRunner.RecordType.PERSONS) }
    var busy by remember { mutableStateOf<String?>(null) }
    var exported by remember { mutableStateOf<File?>(null) }
    var exportedMime by remember { mutableStateOf(ShareUtil.MIME_PDF) }
    val logo = remember(session.logoVersion) { container.logo.load() }

    fun excel(locationId: Long?, locationName: String?) {
        scope.launch {
            busy = "excel-${locationId ?: 0}"
            val table = ReportRunner.tableFor(
                container.repo, type, locationId, arabic,
                detailed = true,
                includeLocation = locationId == null
            )
            busy = null
            if (table.rows.isEmpty()) {
                notify("لا توجد سجلات للتصدير")
                return@launch
            }
            val name = locationName ?: "كل_المواقع"
            exported = ReportRunner.exportExcel(context, table, name, "${type.fileBase}_$name")
            exportedMime = ShareUtil.MIME_XLSX
        }
    }

    fun pdf(locationId: Long?, locationName: String?) {
        scope.launch {
            busy = "pdf-${locationId ?: 0}"
            val specs = if (locationId == null) {
                ReportRunner.combinedSpecs(container.repo, type, arabic)
            } else {
                val table = ReportRunner.tableFor(
                    container.repo, type, locationId, arabic, detailed = false, includeLocation = false
                )
                if (table.rows.isEmpty()) {
                    busy = null
                    notify("لا توجد سجلات للتصدير")
                    return@launch
                }
                listOf(ReportRunner.singleSpec(table, type.labelAr, locationName, arabic))
            }
            busy = null
            exported = ReportRunner.exportPdf(
                context, specs, logo, "${type.fileBase}_${locationName ?: "كل_المواقع"}"
            )
            exportedMime = ShareUtil.MIME_PDF
        }
    }

    fun print(locationId: Long?, locationName: String?) {
        scope.launch {
            busy = "print-${locationId ?: 0}"
            val specs = if (locationId == null) {
                ReportRunner.combinedSpecs(container.repo, type, arabic)
            } else {
                val table = ReportRunner.tableFor(
                    container.repo, type, locationId, arabic, detailed = false, includeLocation = false
                )
                if (table.rows.isEmpty()) {
                    busy = null
                    notify("لا توجد سجلات للطباعة")
                    return@launch
                }
                listOf(ReportRunner.singleSpec(table, type.labelAr, locationName, arabic))
            }
            busy = null
            ReportRunner.print(context, specs, logo, "${type.labelAr} - ${locationName ?: "كل المواقع"}")
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!canExport) {
            item { EmptyState("تصدير التقارير متاح لمدير النظام ومشرف الأمن") }
        }

        item {
            SectionCard(title = "استيراد من Excel") {
                Text(
                    "استيراد سجلات الأشخاص من ملف xlsx مع معاينة كاملة قبل الحفظ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                Spacer(Modifier.height(10.dp))
                AddPersonButton(onClick = onOpenImport, text = "استيراد من Excel")
            }
        }

        item {
            SectionCard(title = "تصدير كل المواقع") {
                DropdownField(
                    label = "نوع السجل",
                    selected = type.labelAr,
                    options = ReportRunner.RecordType.entries.map { it.labelAr },
                    onSelect = { type = ReportRunner.RecordType.entries[it] }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldButton(text = "Excel", onClick = { excel(null, null) }, enabled = canExport)
                    SecondaryButton(text = "PDF", onClick = { pdf(null, null) }, enabled = canExport)
                    SecondaryButton(text = "طباعة", onClick = { print(null, null) }, enabled = canExport)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Excel: ورقة واحدة موحّدة بها عمود الموقع. PDF: صفحة ملخص ثم قسم لكل موقع بأرقام صفحات متصلة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                if (busy != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp), color = Navy, strokeWidth = 2.dp)
                        Spacer(Modifier.height(4.dp))
                        Text("  جارٍ التحضير...", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
            }
        }

        item {
            SectionCard(title = "تصدير موقع محدد") {
                Text(
                    "لكل موقع ملفاته المستقلة: Excel و PDF وطباعة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "نوع السجل الحالي: ${type.labelAr}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Navy
                )
            }
        }

        items(stats, key = { it.id }) { stat ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stat.name, style = MaterialTheme.typography.titleSmall, color = Navy, modifier = Modifier.weight(1f))
                    Text(
                        Dates.formatNumber(stat.total.toLong(), arabic) + " سجل",
                        style = MaterialTheme.typography.labelMedium,
                        color = Muted
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldButton(text = "Excel", onClick = { excel(stat.id, stat.name) }, enabled = canExport)
                    SecondaryButton(text = "PDF", onClick = { pdf(stat.id, stat.name) }, enabled = canExport)
                    SecondaryButton(text = "طباعة", onClick = { print(stat.id, stat.name) }, enabled = canExport)
                }
            }
        }

        item {
            SectionCard(title = "مكان الملفات") {
                Text(
                    "تُحفظ الملفات على الجهاز داخل مجلد التطبيق (Android/data/com.african.security/files/exports)، ويمكن مشاركتها من نافذة الملف مباشرة. لا يُرسل أي شيء إلى الإنترنت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }
    }

    FileReadyDialog(file = exported, mime = exportedMime, onDismiss = { exported = null })
}
