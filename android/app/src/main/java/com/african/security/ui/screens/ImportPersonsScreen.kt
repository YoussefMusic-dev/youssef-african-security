package com.african.security.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.african.security.core.ExistingPerson
import com.african.security.core.ImportPlan
import com.african.security.core.ImportStatus
import com.african.security.core.PersonImport
import com.african.security.core.XlsxReader
import com.african.security.ui.ImportRunner
import com.african.security.ui.LocalContainer
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.GoldButton
import com.african.security.ui.components.PrimaryButton
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.theme.GoldPale
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_FILE_BYTES = 25 * 1024 * 1024

/**
 * استيراد سجلات الأشخاص من ملف Excel: معاينة كاملة قبل أي كتابة،
 * ثم دمج مع البيانات الموجودة بدون حذف أي شيء.
 */
@Composable
fun ImportPersonsScreen(
    defaultLocation: String?,
    onClose: () -> Unit,
    onDone: (String) -> Unit
) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var stage by remember { mutableStateOf("picking") }
    var error by remember { mutableStateOf<String?>(null) }
    var plan by remember { mutableStateOf<ImportPlan?>(null) }
    var result by remember { mutableStateOf<ImportRunner.Result?>(null) }
    var fileName by remember { mutableStateOf("") }

    fun load(uri: android.net.Uri) {
        stage = "loading"
        scope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("تعذر قراءة الملف")
                    if (bytes.size > MAX_FILE_BYTES) throw IllegalStateException("حجم الملف أكبر من الحد المسموح")
                    val sheets = XlsxReader.read(bytes)
                    val sheet = sheets.firstOrNull { it.rows.isNotEmpty() }
                        ?: throw IllegalStateException("الملف لا يحتوي على بيانات")
                    val existing = container.repo.allPersons().map {
                        ExistingPerson(it.id, it.serial, it.duplicateKey)
                    }
                    val locations = container.repo.locationsOnce().map { it.name }
                    PersonImport.plan(sheet, existing, locations, defaultLocation)
                }
            }
            outcome.onSuccess {
                plan = it
                stage = "preview"
            }.onFailure {
                error = it.message ?: "تعذر قراءة الملف"
                stage = "error"
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            onClose()
        } else {
            fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "ملف Excel"
            load(uri)
        }
    }

    LaunchedEffect(Unit) {
        picker.launch(
            arrayOf(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.ms-excel",
                "application/octet-stream"
            )
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "استيراد من Excel",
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
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            when (stage) {
                "picking", "loading" -> {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Navy)
                            Spacer(Modifier.height(14.dp))
                            Text("جارٍ قراءة الملف وتحليل الصفوف...", color = Muted)
                        }
                    }
                }

                "error" -> {
                    SectionCard(title = "تعذر الاستيراد") {
                        Text(error ?: "حدث خطأ", color = WarnRed, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "لم يتم تعديل أي بيانات. تأكد أن الملف بصيغة xlsx وأنه يحتوي على عمود الاسم.",
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(text = "اختيار ملف آخر", onClick = {
                                stage = "picking"
                                picker.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/vnd.ms-excel",
                                        "application/octet-stream"
                                    )
                                )
                            })
                            SecondaryButton(text = "إغلاق", onClick = onClose)
                        }
                    }
                }

                "preview" -> {
                    val current = plan
                    if (current == null) {
                        EmptyState("لا توجد بيانات")
                    } else {
                        SectionCard(title = "معاينة الملف") {
                            Text(fileName, style = MaterialTheme.typography.bodySmall, color = Muted)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CountBox("صفوف", current.totalRows, Navy)
                                CountBox("جديد", current.added, OkGreen)
                                CountBox("تحديث", current.updated, Navy)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CountBox("مكرر", current.duplicates, Muted)
                                CountBox("مرفوض", current.invalid, WarnRed)
                            }
                            if (current.newLocationNames.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "مواقع جديدة ستُنشأ: " + current.newLocationNames.joinToString("، "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Navy
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "الاستيراد يدمج مع الموجود: السجل المطابق بالرقم التسلسلي يُحدَّث، وغير الموجود يُضاف برقم تسلسلي جديد. لا يتم حذف أي سجل.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton(
                                    text = "تأكيد الاستيراد",
                                    onClick = {
                                        stage = "importing"
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                ImportRunner.execute(container.repo, current)
                                            }
                                            result = res
                                            stage = "done"
                                            onDone(
                                                "تم استيراد ${res.added} سجل جديد وتحديث ${res.updated}" +
                                                    if (res.createdLocations.isNotEmpty()) {
                                                        " وإنشاء ${res.createdLocations.size} موقع"
                                                    } else ""
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SecondaryButton(text = "إلغاء", onClick = onClose)
                            }
                        }

                        if (current.issues.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            SectionCard(title = "الصفوف التي لن تُستورد (${current.issues.size})") {
                                current.issues.take(80).forEach { row ->
                                    val label = when (row.status) {
                                        ImportStatus.DUPLICATE -> "مكرر"
                                        ImportStatus.INVALID -> "مرفوض"
                                        else -> "—"
                                    }
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "صف ${row.rowNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Muted,
                                            modifier = Modifier.weight(0.3f)
                                        )
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (row.status == ImportStatus.INVALID) WarnRed else Muted,
                                            modifier = Modifier.weight(0.3f)
                                        )
                                        Text(
                                            row.reason + (if (row.draft.fullName.isNotBlank()) " — ${row.draft.fullName}" else ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Navy,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "importing" -> {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Navy)
                            Spacer(Modifier.height(14.dp))
                            Text("جارٍ الاستيراد...", color = Muted)
                        }
                    }
                }

                "done" -> {
                    val res = result
                    SectionCard(title = "نتيجة الاستيراد") {
                        if (res == null) {
                            Text("تم", color = Navy)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CountBox("أُضيف", res.added, OkGreen)
                                CountBox("حُدِّث", res.updated, Navy)
                                CountBox("تُخطي", res.skipped, Muted)
                                CountBox("مرفوض", res.rejected, WarnRed)
                            }
                            if (res.createdLocations.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "تم إنشاء مواقع: " + res.createdLocations.joinToString("، "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Navy
                                )
                            }
                            if (res.errors.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("أخطاء:", style = MaterialTheme.typography.labelMedium, color = WarnRed)
                                res.errors.take(40).forEach {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = WarnRed)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            PrimaryButton(text = "تم", onClick = onClose)
                        }
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun CountBox(label: String, value: Int, color: Color) {
    Column(
        Modifier
            .background(GoldPale, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}
