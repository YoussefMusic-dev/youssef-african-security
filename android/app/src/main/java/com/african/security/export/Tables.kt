package com.african.security.export

import com.african.security.core.Align2
import com.african.security.core.Dates
import com.african.security.core.ReportColumn
import com.african.security.core.ReportSpec
import com.african.security.core.XlsxAlign
import com.african.security.data.AccessEntity
import com.african.security.data.IncidentEntity
import com.african.security.data.PersonEntity
import com.african.security.data.VehicleEntity
import com.african.security.data.VisitorEntity

data class ExportColumn(
    val header: String,
    val weight: Float,
    val width: Double,
    val align: XlsxAlign = XlsxAlign.START
)

data class ExportTable(
    val title: String,
    val subtitle: String?,
    val columns: List<ExportColumn>,
    val rows: List<List<String>>
) {
    val isEmpty: Boolean get() = rows.isEmpty()
}

/** بناء جداول التصدير من بيانات قاعدة البيانات. لا شيء هنا يخرج من الجهاز. */
object Tables {

    const val COMPANY = "شركة الأمن والحراسة الأفريقية"
    const val OWNER = "Youssef abd alkarim Nasr"

    // ------------------------------------------------------------ الأشخاص

    /** نفس ترتيب ونصوص أعمدة قالب Excel الذي يستخدمه العميل، حتى يعيد استيراد ما يصدّره. */
    val PERSON_HEADERS = listOf(
        "رقم التسلسل", "الاسم", "نوع الشخص", "رقم الفيلا", "حروف اللوحة", "أرقام اللوحة",
        "الهاتف", "هاتف بديل", "الرقم القومي", "تاريخ التسجيل", "تاريخ الانتهاء",
        "الحالة", "الموقع", "ملاحظات"
    )

    private val personDetailed = listOf(
        ExportColumn("رقم التسلسل", 0.9f, 14.0),
        ExportColumn("الاسم", 1.9f, 26.0),
        ExportColumn("نوع الشخص", 0.8f, 12.0),
        ExportColumn("رقم الفيلا", 0.6f, 9.0, XlsxAlign.CENTER),
        ExportColumn("حروف اللوحة", 0.7f, 11.0, XlsxAlign.CENTER),
        ExportColumn("أرقام اللوحة", 0.7f, 11.0, XlsxAlign.CENTER),
        ExportColumn("الهاتف", 0.9f, 14.0),
        ExportColumn("هاتف بديل", 0.9f, 14.0),
        ExportColumn("الرقم القومي", 1.1f, 18.0),
        ExportColumn("تاريخ التسجيل", 0.8f, 12.0, XlsxAlign.CENTER),
        ExportColumn("تاريخ الانتهاء", 0.8f, 12.0, XlsxAlign.CENTER),
        ExportColumn("الحالة", 0.7f, 10.0, XlsxAlign.CENTER),
        ExportColumn("الموقع", 1.0f, 16.0),
        ExportColumn("ملاحظات", 1.4f, 24.0)
    )

    private val personSummary = listOf(
        ExportColumn("الرقم التسلسلي", 0.9f, 14.0),
        ExportColumn("الاسم الكامل", 2.0f, 26.0),
        ExportColumn("النوع", 0.9f, 12.0),
        ExportColumn("الفيلا", 0.7f, 9.0, XlsxAlign.CENTER),
        ExportColumn("اللوحة", 1.2f, 14.0, XlsxAlign.CENTER),
        ExportColumn("الهاتف", 1.0f, 14.0),
        ExportColumn("تاريخ التسجيل", 0.9f, 12.0, XlsxAlign.CENTER),
        ExportColumn("الحالة", 0.8f, 10.0, XlsxAlign.CENTER)
    )

    fun persons(
        rows: List<PersonEntity>,
        locations: Map<Long, String>,
        arabicDigits: Boolean,
        includeLocation: Boolean,
        detailed: Boolean
    ): ExportTable {
        val base = if (detailed) personDetailed else personSummary
        val columns = if (detailed) personDetailed
        else if (includeLocation) personSummary + ExportColumn("الموقع", 1.0f, 16.0) else personSummary
        val data = rows.map { p ->
            if (detailed) mutableListOf(
                p.serial, p.fullName, p.personType.labelAr, p.villaNumber,
                p.plateLetters, p.plateNumbers, p.phone, p.phoneAlt, p.nationalId,
                Dates.isoDate(p.registrationDate),
                Dates.isoDate(p.expirationDate),
                p.status.labelAr, locations[p.locationId] ?: "", p.notes
            ) else mutableListOf(
                p.serial, p.fullName, p.personType.labelAr, p.villaNumber, p.plateFull,
                p.phone, Dates.formatDate(p.registrationDate, arabicDigits), p.status.labelAr
            ).also { if (includeLocation) it.add(locations[p.locationId] ?: "—") }
        }
        return ExportTable("سجلات الأشخاص", null, columns, data)
    }

    // ------------------------------------------------------------ المركبات

    private val vehicleDetailed = listOf(
        ExportColumn("اللوحة كاملة", 1.0f, 16.0, XlsxAlign.CENTER),
        ExportColumn("حروف اللوحة", 0.7f, 11.0, XlsxAlign.CENTER),
        ExportColumn("أرقام اللوحة", 0.7f, 11.0, XlsxAlign.CENTER),
        ExportColumn("الماركة", 0.9f, 14.0),
        ExportColumn("الطراز", 0.9f, 14.0),
        ExportColumn("اللون", 0.7f, 11.0),
        ExportColumn("اسم المالك", 1.6f, 24.0),
        ExportColumn("الرقم التسلسلي", 0.9f, 14.0),
        ExportColumn("الفيلا", 0.6f, 9.0, XlsxAlign.CENTER),
        ExportColumn("الهاتف", 0.9f, 14.0),
        ExportColumn("حالة التصريح", 0.8f, 12.0, XlsxAlign.CENTER),
        ExportColumn("ملاحظات", 1.2f, 22.0)
    )

    private val vehicleSummary = listOf(
        ExportColumn("اللوحة", 1.1f, 16.0, XlsxAlign.CENTER),
        ExportColumn("الماركة", 1.0f, 14.0),
        ExportColumn("الطراز", 1.0f, 14.0),
        ExportColumn("اسم المالك", 1.8f, 24.0),
        ExportColumn("الهاتف", 1.1f, 14.0),
        ExportColumn("الفيلا", 0.7f, 9.0, XlsxAlign.CENTER),
        ExportColumn("حالة التصريح", 0.9f, 12.0, XlsxAlign.CENTER)
    )

    fun vehicles(
        rows: List<VehicleEntity>,
        locations: Map<Long, String>,
        includeLocation: Boolean,
        detailed: Boolean
    ): ExportTable {
        val base = if (detailed) vehicleDetailed else vehicleSummary
        val columns = if (includeLocation) base + ExportColumn("الموقع", 1.0f, 16.0) else base
        val data = rows.map { v ->
            val row = if (detailed) mutableListOf(
                v.plateFull, v.plateLetters, v.plateNumbers, v.make, v.model, v.color,
                v.ownerName, v.personSerial, v.villaNumber, v.phone, v.authorization.labelAr, v.notes
            ) else mutableListOf(
                v.plateFull, v.make, v.model, v.ownerName, v.phone, v.villaNumber, v.authorization.labelAr
            )
            if (includeLocation) row.add(locations[v.locationId] ?: "—")
            row
        }
        return ExportTable("سجلات المركبات", null, columns, data)
    }

    // ------------------------------------------------------------ الزوار

    private val visitorDetailed = listOf(
        ExportColumn("اسم الزائر", 1.7f, 24.0),
        ExportColumn("الهاتف", 0.9f, 14.0),
        ExportColumn("الرقم القومي", 1.1f, 18.0),
        ExportColumn("اللوحة", 0.9f, 14.0, XlsxAlign.CENTER),
        ExportColumn("فيلا المقصد", 0.7f, 11.0, XlsxAlign.CENTER),
        ExportColumn("الشخص المزار", 1.5f, 22.0),
        ExportColumn("تاريخ الزيارة", 0.8f, 12.0, XlsxAlign.CENTER),
        ExportColumn("وقت الدخول", 0.7f, 10.0, XlsxAlign.CENTER),
        ExportColumn("وقت الخروج", 0.7f, 10.0, XlsxAlign.CENTER),
        ExportColumn("الحارس", 1.2f, 18.0),
        ExportColumn("الحالة", 0.7f, 10.0, XlsxAlign.CENTER),
        ExportColumn("ملاحظات", 1.2f, 22.0)
    )

    private val visitorSummary = listOf(
        ExportColumn("اسم الزائر", 1.9f, 24.0),
        ExportColumn("الهاتف", 1.0f, 14.0),
        ExportColumn("اللوحة", 1.0f, 14.0, XlsxAlign.CENTER),
        ExportColumn("فيلا المقصد", 0.8f, 11.0, XlsxAlign.CENTER),
        ExportColumn("تاريخ الزيارة", 0.9f, 12.0, XlsxAlign.CENTER),
        ExportColumn("الدخول", 0.8f, 10.0, XlsxAlign.CENTER),
        ExportColumn("الخروج", 0.8f, 10.0, XlsxAlign.CENTER),
        ExportColumn("الحالة", 0.8f, 10.0, XlsxAlign.CENTER)
    )

    fun visitors(
        rows: List<VisitorEntity>,
        locations: Map<Long, String>,
        arabicDigits: Boolean,
        includeLocation: Boolean,
        detailed: Boolean
    ): ExportTable {
        val base = if (detailed) visitorDetailed else visitorSummary
        val columns = if (includeLocation) base + ExportColumn("الموقع", 1.0f, 16.0) else base
        val data = rows.map { v ->
            val row = if (detailed) mutableListOf(
                v.fullName, v.phone, v.nationalId, v.plateFull, v.destinationVilla, v.hostName,
                Dates.formatDate(v.visitDate, arabicDigits), v.entryTime, v.exitTime,
                v.guardName, v.status.labelAr, v.notes
            ) else mutableListOf(
                v.fullName, v.phone, v.plateFull, v.destinationVilla,
                Dates.formatDate(v.visitDate, arabicDigits), v.entryTime, v.exitTime, v.status.labelAr
            )
            if (includeLocation) row.add(locations[v.locationId] ?: "—")
            row
        }
        return ExportTable("سجلات الزوار", null, columns, data)
    }

    // ------------------------------------------------------------ الدخول والخروج

    private val accessDetailed = listOf(
        ExportColumn("الاسم", 1.7f, 24.0),
        ExportColumn("الرقم التسلسلي", 0.9f, 14.0),
        ExportColumn("النوع", 0.8f, 12.0),
        ExportColumn("اللوحة", 0.9f, 14.0, XlsxAlign.CENTER),
        ExportColumn("الفيلا", 0.6f, 9.0, XlsxAlign.CENTER),
        ExportColumn("تاريخ الدخول", 0.8f, 12.0, XlsxAlign.CENTER),
        ExportColumn("وقت الدخول", 0.7f, 10.0, XlsxAlign.CENTER),
        ExportColumn("تاريخ الخروج", 0.8f, 12.0, XlsxAlign.CENTER),
        ExportColumn("وقت الخروج", 0.7f, 10.0, XlsxAlign.CENTER),
        ExportColumn("الحارس", 1.2f, 18.0),
        ExportColumn("الحالة", 0.7f, 10.0, XlsxAlign.CENTER),
        ExportColumn("ملاحظات", 1.2f, 22.0)
    )

    private val accessSummary = listOf(
        ExportColumn("الاسم", 1.9f, 24.0),
        ExportColumn("الرقم التسلسلي", 1.0f, 14.0),
        ExportColumn("اللوحة", 1.0f, 14.0, XlsxAlign.CENTER),
        ExportColumn("الفيلا", 0.7f, 9.0, XlsxAlign.CENTER),
        ExportColumn("تاريخ الدخول", 0.9f, 12.0, XlsxAlign.CENTER),
        ExportColumn("الدخول", 0.8f, 10.0, XlsxAlign.CENTER),
        ExportColumn("الخروج", 0.8f, 10.0, XlsxAlign.CENTER),
        ExportColumn("الحالة", 0.8f, 10.0, XlsxAlign.CENTER)
    )

    fun access(
        rows: List<AccessEntity>,
        locations: Map<Long, String>,
        arabicDigits: Boolean,
        includeLocation: Boolean,
        detailed: Boolean
    ): ExportTable {
        val base = if (detailed) accessDetailed else accessSummary
        val columns = if (includeLocation) base + ExportColumn("الموقع", 1.0f, 16.0) else base
        val data = rows.map { a ->
            val row = if (detailed) mutableListOf(
                a.personName, a.serial, a.personType.labelAr, a.plateFull, a.villaNumber,
                Dates.formatDate(a.entryDate, arabicDigits), a.entryTime,
                Dates.formatDate(a.exitDate, arabicDigits), a.exitTime,
                a.guardName, a.accessStatus.labelAr, a.notes
            ) else mutableListOf(
                a.personName, a.serial, a.plateFull, a.villaNumber,
                Dates.formatDate(a.entryDate, arabicDigits), a.entryTime, a.exitTime, a.accessStatus.labelAr
            )
            if (includeLocation) row.add(locations[a.locationId] ?: "—")
            row
        }
        return ExportTable("سجلات الدخول والخروج", null, columns, data)
    }

    // ------------------------------------------------------------ البلاغات

    private val incidentDetailed = listOf(
        ExportColumn("رقم البلاغ", 0.9f, 14.0),
        ExportColumn("النوع", 1.0f, 16.0),
        ExportColumn("التاريخ والوقت", 1.0f, 16.0, XlsxAlign.CENTER),
        ExportColumn("الوصف", 2.0f, 34.0),
        ExportColumn("الأشخاص المعنيون", 1.2f, 20.0),
        ExportColumn("الحارس", 1.0f, 16.0),
        ExportColumn("الإجراءات المتخذة", 1.5f, 24.0),
        ExportColumn("الحالة", 0.8f, 12.0, XlsxAlign.CENTER),
        ExportColumn("ملاحظات", 1.2f, 22.0)
    )

    private val incidentSummary = listOf(
        ExportColumn("رقم البلاغ", 1.0f, 14.0),
        ExportColumn("النوع", 1.2f, 16.0),
        ExportColumn("التاريخ والوقت", 1.2f, 16.0, XlsxAlign.CENTER),
        ExportColumn("الوصف", 2.4f, 34.0),
        ExportColumn("الحالة", 0.9f, 12.0, XlsxAlign.CENTER)
    )

    fun incidents(
        rows: List<IncidentEntity>,
        locations: Map<Long, String>,
        arabicDigits: Boolean,
        includeLocation: Boolean,
        detailed: Boolean
    ): ExportTable {
        val base = if (detailed) incidentDetailed else incidentSummary
        val columns = if (includeLocation) base + ExportColumn("الموقع", 1.0f, 16.0) else base
        val data = rows.map { i ->
            val row = if (detailed) mutableListOf(
                i.incidentNumber, i.type, Dates.formatDateTime(i.dateTime, arabicDigits), i.description,
                i.personsInvolved, i.guardName, i.actionsTaken, i.status.labelAr, i.notes
            ) else mutableListOf(
                i.incidentNumber, i.type, Dates.formatDateTime(i.dateTime, arabicDigits),
                i.description, i.status.labelAr
            )
            if (includeLocation) row.add(locations[i.locationId] ?: "—")
            row
        }
        return ExportTable("بلاغات الأمن", null, columns, data)
    }

    // ------------------------------------------------------------ مواصفات الطباعة وPDF

    fun spec(
        table: ExportTable,
        title: String,
        subtitle: String?,
        generatedAt: String,
        total: Int
    ): ReportSpec = ReportSpec(
        companyName = COMPANY,
        title = title,
        subtitle = subtitle,
        generatedAt = generatedAt,
        totalRecords = total,
        columns = table.columns.map { ReportColumn(it.header, it.weight, it.align.toReportAlign()) },
        rows = table.rows,
        ownerName = OWNER
    )

    fun summarySpec(
        locations: List<Pair<String, Int>>,
        generatedAt: String,
        total: Int,
        title: String
    ): ReportSpec = ReportSpec(
        companyName = COMPANY,
        title = title,
        subtitle = "ملخص كل المواقع",
        generatedAt = generatedAt,
        totalRecords = total,
        columns = listOf(
            ReportColumn("الموقع", 2.0f, Align2.START),
            ReportColumn("عدد السجلات", 1.0f, Align2.CENTER)
        ),
        rows = locations.map { listOf(it.first, it.second.toString()) },
        ownerName = OWNER
    )

    private fun XlsxAlign.toReportAlign(): Align2 = when (this) {
        XlsxAlign.START -> Align2.START
        XlsxAlign.CENTER -> Align2.CENTER
        XlsxAlign.END -> Align2.END
    }
}
