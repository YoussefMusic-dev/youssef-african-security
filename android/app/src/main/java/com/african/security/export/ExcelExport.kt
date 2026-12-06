package com.african.security.export

import com.african.security.core.XlsxColumn
import com.african.security.core.XlsxSheet
import com.african.security.core.XlsxWriter
import java.io.File
import java.io.FileOutputStream

/** تصدير Excel محلي بالكامل: يبني ملف xlsx من الجدول ويحفظه على الجهاز. */
object ExcelExport {

    fun bytes(table: ExportTable, sheetName: String): ByteArray =
        XlsxWriter.toBytes(
            listOf(
                XlsxSheet(
                    name = sheetName,
                    columns = table.columns.map { XlsxColumn(it.header, it.width, it.align) },
                    rows = table.rows
                )
            )
        )

    fun write(table: ExportTable, sheetName: String, file: File): File {
        FileOutputStream(file).use { out -> out.write(bytes(table, sheetName)) }
        return file
    }
}
