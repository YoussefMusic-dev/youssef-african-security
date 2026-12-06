package com.african.security.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.african.security.core.Dates
import com.african.security.core.Permissions
import com.african.security.core.QrEncoder
import com.african.security.core.Serials
import com.african.security.data.PersonEntity
import com.african.security.data.RecordStatus
import com.african.security.export.ExportColumn
import com.african.security.export.ExportTable
import com.african.security.export.ShareUtil
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.ReportRunner
import com.african.security.ui.components.ConfirmDialog
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.GoldButton
import com.african.security.ui.components.InfoRow
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.components.StatusPill
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

/** صورة QR محلية من مصفوفة البتات، بدون أي إنترنت. */
fun qrBitmap(content: String, size: Int = 720): Bitmap {
    val matrix = QrEncoder.encode(content, size)
    val pixels = IntArray(matrix.width * matrix.height)
    for (y in 0 until matrix.height) {
        for (x in 0 until matrix.width) {
            pixels[y * matrix.width + x] =
                if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
    return bitmap
}

@Composable
fun PersonDetailScreen(
    personId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val arabic = session.arabicDigits
    val canEdit = Permissions.canEditPersons(session.role)
    val canDelete = Permissions.canDeleteRecords(session.role)
    val canExport = Permissions.canExport(session.role)

    var person by remember(personId) { mutableStateOf<PersonEntity?>(null) }
    var locationName by remember(personId) { mutableStateOf("—") }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
    val logo = remember(session.logoVersion) { container.logo.load() }

    LaunchedEffect(personId) {
        val loaded = runCatching { container.repo.person(personId) }.getOrNull()
        person = loaded
        if (loaded != null) {
            locationName = runCatching { container.repo.location(loaded.locationId)?.name }.getOrNull() ?: "—"
        }
    }

    val current = person
    if (current == null) {
        EmptyState("جارٍ تحميل السجل...")
        return
    }

    val qr = remember(current.serial) {
        runCatching { qrBitmap(Serials.qrPayload(current.serial)) }.getOrNull()
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(current.fullName, style = MaterialTheme.typography.titleLarge, color = Navy)
                        Text(current.serial, style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    StatusPill(
                        current.status.labelAr,
                        when (current.status) {
                            RecordStatus.ACTIVE -> OkGreen
                            RecordStatus.EXPIRED -> WarnRed
                            else -> Muted
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                InfoRow("نوع الشخص", current.personType.labelAr)
                InfoRow("الموقع", locationName)
                InfoRow("رقم الفيلا", current.villaNumber)
                InfoRow("اللوحة", current.plateFull)
                InfoRow("حروف اللوحة", current.plateLetters)
                InfoRow("أرقام اللوحة", current.plateNumbers)
                InfoRow("الهاتف", current.phone)
                InfoRow("هاتف بديل", current.phoneAlt)
                InfoRow("الرقم القومي", if (canEdit) current.nationalId else mask(current.nationalId))
                InfoRow("تاريخ التسجيل", Dates.formatDate(current.registrationDate, arabic))
                InfoRow("تاريخ الانتهاء", Dates.formatDate(current.expirationDate, arabic))
                InfoRow("ملاحظات", current.notes)
            }
        }

        item {
            SectionCard(title = "رمز QR") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (qr != null) {
                        Image(
                            bitmap = qr.asImageBitmap(),
                            contentDescription = "رمز QR للسجل",
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    } else {
                        Text("تعذر توليد الرمز", color = WarnRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(
                    "الرمز يحتوي على الرقم التسلسلي فقط، ولا يحتوي على أي بيانات شخصية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canEdit) {
                        GoldButton(text = "تعديل", onClick = { onEdit(current.id) })
                    }
                    if (canExport) {
                        SecondaryButton(text = "طباعة السجل", onClick = {
                            scope.launch {
                                val table = personTable(current, locationName, arabic)
                                val spec = ReportRunner.singleSpec(table, "بطاقة سجل شخصي", locationName, arabic)
                                ReportRunner.print(context, listOf(spec), logo, "سجل ${current.fullName}")
                            }
                        })
                        SecondaryButton(text = "PDF", onClick = {
                            scope.launch {
                                val table = personTable(current, locationName, arabic)
                                val spec = ReportRunner.singleSpec(table, "بطاقة سجل شخصي", locationName, arabic)
                                val file = ReportRunner.exportPdf(
                                    context, listOf(spec), logo, "سجل_${current.fullName}"
                                )
                                notify("تم إنشاء الملف: ${file.name}")
                                ShareUtil.share(context, file, ShareUtil.MIME_PDF, "مشاركة الملف")
                            }
                        })
                    }
                    if (canDelete) {
                        SecondaryButton(text = "أرشفة", onClick = { confirmArchive = true })
                        SecondaryButton(text = "حذف", onClick = { confirmDelete = true })
                    }
                }
            }
        }
    }

    if (confirmArchive) {
        ConfirmDialog(
            title = "أرشفة السجل",
            message = "سيتم تحويل سجل ${current.fullName} (${current.serial}) إلى غير نشط.\n" +
                "يبقى السجل وكل بياناته محفوظة ويمكن البحث عنه، لكنه يخرج من قائمة النشطين.",
            confirmText = "أرشفة",
            destructive = false,
            onConfirm = {
                confirmArchive = false
                scope.launch {
                    runCatching {
                        container.repo.savePerson(current.copy(status = RecordStatus.INACTIVE), locationName)
                    }.onSuccess { notify("تمت أرشفة السجل") }
                        .onFailure { notify("تعذر الأرشفة") }
                }
            },
            onDismiss = { confirmArchive = false }
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "حذف السجل",
            message = "سيتم حذف سجل ${current.fullName} (${current.serial}) نهائيًا من هذا الجهاز.\n" +
                "سجلات الدخول والبلاغات المرتبطة تبقى محفوظة كما هي، لكنها لن تكون مرتبطة بالسجل.\n" +
                "لا يمكن التراجع عن هذا الإجراء.",
            confirmText = "حذف نهائي",
            acknowledge = "أفهم أن هذا الإجراء لا يمكن التراجع عنه",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    runCatching { container.repo.deletePerson(current.id) }
                    notify("تم حذف السجل")
                    onBack()
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

private fun mask(value: String): String =
    if (value.length <= 4) "" else "•".repeat(value.length - 4) + value.takeLast(4)

/** جدول من صف واحد لطباعة بطاقة شخص. */
private fun personTable(person: PersonEntity, locationName: String, arabic: Boolean): ExportTable {
    val columns = listOf(
        ExportColumn("الرقم التسلسلي", 1.0f, 16.0),
        ExportColumn("الاسم الكامل", 2.0f, 26.0),
        ExportColumn("النوع", 1.0f, 14.0),
        ExportColumn("الموقع", 1.4f, 18.0),
        ExportColumn("الفيلا", 0.8f, 10.0),
        ExportColumn("اللوحة", 1.2f, 16.0),
        ExportColumn("الهاتف", 1.2f, 16.0),
        ExportColumn("تاريخ التسجيل", 1.0f, 14.0),
        ExportColumn("الحالة", 0.9f, 12.0)
    )
    val row = listOf(
        person.serial,
        person.fullName,
        person.personType.labelAr,
        locationName,
        person.villaNumber,
        person.plateFull,
        person.phone,
        Dates.formatDate(person.registrationDate, arabic),
        person.status.labelAr
    )
    return ExportTable("بطاقة سجل شخصي", locationName, columns, listOf(row))
}
