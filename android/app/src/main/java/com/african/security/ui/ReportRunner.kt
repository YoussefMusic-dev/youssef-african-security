package com.african.security.ui

import android.content.Context
import android.graphics.Bitmap
import com.african.security.core.Dates
import com.african.security.core.ReportSpec
import com.african.security.data.Repository
import com.african.security.export.ExcelExport
import com.african.security.export.ExportTable
import com.african.security.export.PaintMeasure
import com.african.security.export.PdfExport
import com.african.security.export.ReportPages
import com.african.security.export.ShareUtil
import com.african.security.export.Tables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** كل أعمال التقارير: بناء الجداول، Excel، PDF، والطباعة. تعمل على الجهاز بالكامل. */
object ReportRunner {

    enum class RecordType(val labelAr: String, val fileBase: String) {
        PERSONS("الأشخاص", "سجلات_الأشخاص"),
        VEHICLES("المركبات", "سجلات_المركبات"),
        VISITORS("الزوار", "سجلات_الزوار"),
        ACCESS("الدخول والخروج", "سجلات_الدخول"),
        INCIDENTS("البلاغات", "بلاغات_الأمن")
    }

    private fun generatedAt(arabic: Boolean): String =
        "تاريخ التقرير: " + Dates.formatDate(Dates.todayEpochDay(), arabic)

    suspend fun locationsMap(repo: Repository): Map<Long, String> =
        repo.locationsOnce().associate { it.id to it.name }

    suspend fun tableFor(
        repo: Repository,
        type: RecordType,
        locationId: Long?,
        arabic: Boolean,
        detailed: Boolean,
        includeLocation: Boolean
    ): ExportTable {
        val names = locationsMap(repo)
        val ids: List<Long> = if (locationId != null) listOf(locationId) else names.keys.toList()
        val include = if (locationId != null) false else includeLocation
        return when (type) {
            RecordType.PERSONS -> Tables.persons(
                repo.allPersons().filter { it.locationId in ids }, names, arabic, include, detailed
            )

            RecordType.VEHICLES -> Tables.vehicles(
                repo.allVehicles().filter { it.locationId in ids }, names, include, detailed
            )

            RecordType.VISITORS -> Tables.visitors(
                repo.allVisitors().filter { it.locationId in ids }, names, arabic, include, detailed
            )

            RecordType.ACCESS -> Tables.access(
                repo.allAccess().filter { it.locationId in ids }, names, arabic, include, detailed
            )

            RecordType.INCIDENTS -> Tables.incidents(
                repo.allIncidents().filter { it.locationId in ids }, names, arabic, include, detailed
            )
        }
    }

    suspend fun exportExcel(
        context: Context,
        table: ExportTable,
        sheetName: String,
        baseName: String
    ): File = withContext(Dispatchers.IO) {
        val file = File(ShareUtil.exportDir(context), ShareUtil.safeFileName(baseName, "xlsx"))
        ExcelExport.write(table, sheetName, file)
    }

    suspend fun exportPdf(
        context: Context,
        specs: List<ReportSpec>,
        logo: Bitmap,
        baseName: String
    ): File = withContext(Dispatchers.Default) {
        val pages = ReportPages.build(specs, PaintMeasure())
        val file = File(ShareUtil.exportDir(context), ShareUtil.safeFileName(baseName, "pdf"))
        PdfExport.write(pages, logo, file)
    }

    suspend fun print(context: Context, specs: List<ReportSpec>, logo: Bitmap, jobName: String) {
        val pages = withContext(Dispatchers.Default) { ReportPages.build(specs, PaintMeasure()) }
        PdfExport.print(context, pages, logo, jobName)
    }

    /** تقرير موقع واحد. */
    fun singleSpec(table: ExportTable, title: String, subtitle: String?, arabic: Boolean): ReportSpec =
        Tables.spec(table, title, subtitle, generatedAt(arabic), table.rows.size)

    /** تقرير كل المواقع: صفحة ملخص ثم قسم لكل موقع، بأرقام صفحات متصلة. */
    suspend fun combinedSpecs(
        repo: Repository,
        type: RecordType,
        arabic: Boolean
    ): List<ReportSpec> {
        val locations = repo.locationsOnce()
        val names = locations.associate { it.id to it.name }
        val perLocation = ArrayList<Pair<String, Int>>()
        val specs = ArrayList<ReportSpec>()
        var total = 0
        for (location in locations) {
            val table = tableFor(repo, type, location.id, arabic, detailed = false, includeLocation = false)
            perLocation.add(location.name to table.rows.size)
            total += table.rows.size
            if (table.rows.isNotEmpty()) {
                specs.add(Tables.spec(table, type.labelAr, location.name, generatedAt(arabic), table.rows.size))
            }
        }
        val summary = Tables.summarySpec(perLocation, generatedAt(arabic), total, "ملخص " + type.labelAr)
        return listOf(summary) + specs
    }
}
