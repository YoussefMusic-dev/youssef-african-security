package com.african.security.core

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * كاتب ملفات XLSX محلي بالكامل (بدون أي مكتبة خارجية وبدون إنترنت).
 * ينتج ملفًا قياسيًا يفتح في Excel وGoogle Sheets وWPS، مع تجميد الصف الأول،
 * وفلاتر على كل الأعمدة، وعرض أعمدة مناسب، واتجاه من اليمين إلى اليسار.
 */
enum class XlsxAlign { START, CENTER, END }

data class XlsxColumn(
    val header: String,
    val width: Double = 18.0,
    val align: XlsxAlign = XlsxAlign.START
)

data class XlsxSheet(
    val name: String,
    val columns: List<XlsxColumn>,
    val rows: List<List<String>>
)

object XlsxWriter {

    private const val NS_MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val NS_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val NS_PKG_REL = "http://schemas.openxmlformats.org/package/2006/relationships"

    fun toBytes(sheets: List<XlsxSheet>, creator: String = "African Security Management System"): ByteArray {
        val out = ByteArrayOutputStream(64 * 1024)
        write(sheets, out, creator)
        return out.toByteArray()
    }

    fun write(sheets: List<XlsxSheet>, out: OutputStream, creator: String = "African Security Management System") {
        require(sheets.isNotEmpty()) { "workbook needs at least one sheet" }
        val names = uniqueNames(sheets)
        val zip = ZipOutputStream(out)
        zip.use { z ->
            entry(z, "[Content_Types].xml", contentTypes(sheets.size))
            entry(z, "_rels/.rels", rootRels())
            entry(z, "docProps/core.xml", coreProps(creator))
            entry(z, "docProps/app.xml", appProps(sheets.size))
            entry(z, "xl/workbook.xml", workbook(names))
            entry(z, "xl/_rels/workbook.xml.rels", workbookRels(sheets.size))
            entry(z, "xl/styles.xml", styles())
            sheets.forEachIndexed { index, sheet ->
                entry(z, "xl/worksheets/sheet${index + 1}.xml", worksheet(sheet))
            }
        }
    }

    private fun entry(zip: ZipOutputStream, name: String, body: String) {
        val entry = ZipEntry(name)
        entry.time = System.currentTimeMillis()
        zip.putNextEntry(entry)
        zip.write(body.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun worksheet(sheet: XlsxSheet): String {
        val cols = sheet.columns
        val nCols = cols.size
        val nRows = sheet.rows.size
        val sb = StringBuilder(8192)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"").append(NS_MAIN).append("\" xmlns:r=\"").append(NS_REL).append("\">")
        sb.append("<dimension ref=\"A1:").append(cellRef(nCols - 1, nRows + 1)).append("\"/>")
        sb.append("<sheetViews><sheetView showGridLines=\"0\" rightToLeft=\"1\" tabSelected=\"1\" workbookViewId=\"0\">")
        sb.append("<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>")
        sb.append("<selection pane=\"bottomLeft\" activeCell=\"A2\" sqref=\"A2\"/>")
        sb.append("</sheetView></sheetViews>")
        sb.append("<sheetFormatPr defaultRowHeight=\"18\"/>")
        sb.append("<cols>")
        cols.forEachIndexed { i, c ->
            sb.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1)
                .append("\" width=\"").append(width(c.width)).append("\" customWidth=\"1\"/>")
        }
        sb.append("</cols><sheetData>")
        sb.append("<row r=\"1\" ht=\"28\" customHeight=\"1\">")
        cols.forEachIndexed { i, c -> sb.append(cell(i, 1, c.header, 1)) }
        sb.append("</row>")
        sheet.rows.forEachIndexed { r, row ->
            val rowNumber = r + 2
            sb.append("<row r=\"").append(rowNumber).append("\" ht=\"20\" customHeight=\"1\">")
            for (i in 0 until nCols) {
                val value = row.getOrElse(i) { "" }
                val style = when (cols[i].align) {
                    XlsxAlign.START -> 2
                    XlsxAlign.CENTER -> 3
                    XlsxAlign.END -> 4
                }
                sb.append(cell(i, rowNumber, value, style))
            }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        sb.append("<autoFilter ref=\"A1:").append(cellRef(nCols - 1, nRows + 1)).append("\"/>")
        sb.append("<pageMargins left=\"0.4\" right=\"0.4\" top=\"0.5\" bottom=\"0.5\" header=\"0.3\" footer=\"0.3\"/>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun cell(col: Int, row: Int, value: String, style: Int): String {
        val ref = cellRef(col, row)
        val v = value.take(32000)
        if (v.isEmpty()) return "<c r=\"$ref\" s=\"$style\"/>"
        if (isNumeric(v)) return "<c r=\"$ref\" s=\"$style\"><v>$v</v></c>"
        return "<c r=\"$ref\" s=\"$style\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${escape(v)}</t></is></c>"
    }

    private fun isNumeric(value: String): Boolean =
        Regex("^-?(0|[1-9]\\d{0,13})(\\.\\d{1,4})?$").matches(value)

    private fun cellRef(col: Int, row: Int): String = columnLetters(col) + row

    fun columnLetters(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (true) {
            sb.insert(0, ('A' + (i % 26)))
            i = i / 26 - 1
            if (i < 0) break
        }
        return sb.toString()
    }

    private fun width(value: Double): String = String.format(Locale.US, "%.2f", value)

    fun escape(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\n' -> sb.append("&#10;")
                else -> if (ch.code < 0x20 && ch != '\t' && ch != '\r') sb.append(' ') else sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun uniqueNames(sheets: List<XlsxSheet>): List<String> {
        val used = HashSet<String>()
        return sheets.mapIndexed { index, sheet ->
            var base = sheet.name.replace(Regex("[\\[\\]:*?/\\\\]"), " ").trim().take(31)
            if (base.isEmpty()) base = "Sheet${index + 1}"
            var name = base
            var n = 2
            while (!used.add(name)) {
                val suffix = "($n)"
                name = base.take(31 - suffix.length) + suffix
                n++
            }
            name
        }
    }

    private fun contentTypes(sheetCount: Int): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        sb.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        sb.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        sb.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
        sb.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
        for (i in 1..sheetCount) {
            sb.append("<Override PartName=\"/xl/worksheets/sheet$i.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
        }
        sb.append("<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>")
        sb.append("<Override PartName=\"/docProps/app.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.extended-properties+xml\"/>")
        sb.append("</Types>")
        return sb.toString()
    }

    private fun rootRels(): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"$NS_PKG_REL\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>" +
            "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties\" Target=\"docProps/app.xml\"/>" +
            "</Relationships>"

    private fun coreProps(creator: String): String {
        val now = java.time.Instant.now().toString()
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" " +
            "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" " +
            "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">" +
            "<dc:creator>${escape(creator)}</dc:creator>" +
            "<cp:lastModifiedBy>${escape(creator)}</cp:lastModifiedBy>" +
            "<dcterms:created xsi:type=\"dcterms:W3CDTF\">$now</dcterms:created>" +
            "<dcterms:modified xsi:type=\"dcterms:W3CDTF\">$now</dcterms:modified>" +
            "</cp:coreProperties>"
    }

    private fun appProps(sheetCount: Int): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Properties xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/extended-properties\" " +
            "xmlns:vt=\"http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes\">" +
            "<Application>African Security Management System</Application>" +
            "<Sheets>$sheetCount</Sheets>" +
            "</Properties>"

    private fun workbook(names: List<String>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<workbook xmlns=\"").append(NS_MAIN).append("\" xmlns:r=\"").append(NS_REL).append("\">")
        sb.append("<fileVersion appName=\"xl\" lastEdited=\"7\" lowestEdited=\"7\" rupBuild=\"9303\"/>")
        sb.append("<workbookPr defaultThemeVersion=\"124226\"/>")
        sb.append("<bookViews><workbookView xWindow=\"0\" yWindow=\"0\" windowWidth=\"24000\" windowHeight=\"12000\"/></bookViews>")
        sb.append("<sheets>")
        names.forEachIndexed { i, name ->
            sb.append("<sheet name=\"").append(escape(name)).append("\" sheetId=\"").append(i + 1)
                .append("\" r:id=\"rId").append(i + 1).append("\"/>")
        }
        sb.append("</sheets>")
        sb.append("<calcPr calcId=\"124519\" fullCalcOnLoad=\"1\"/>")
        sb.append("</workbook>")
        return sb.toString()
    }

    private fun workbookRels(sheetCount: Int): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<Relationships xmlns=\"").append(NS_PKG_REL).append("\">")
        for (i in 1..sheetCount) {
            sb.append("<Relationship Id=\"rId$i\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet$i.xml\"/>")
        }
        sb.append("<Relationship Id=\"rId${sheetCount + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>")
        sb.append("</Relationships>")
        return sb.toString()
    }

    private fun styles(): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"$NS_MAIN\">" +
            "<fonts count=\"3\">" +
            "<font><sz val=\"11\"/><color rgb=\"FF1A1A1A\"/><name val=\"Arial\"/><family val=\"2\"/></font>" +
            "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Arial\"/><family val=\"2\"/></font>" +
            "<font><b/><sz val=\"14\"/><color rgb=\"FF0B1F3A\"/><name val=\"Arial\"/><family val=\"2\"/></font>" +
            "</fonts>" +
            "<fills count=\"3\">" +
            "<fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF0B1F3A\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "</fills>" +
            "<borders count=\"2\">" +
            "<border><left/><right/><top/><bottom/><diagonal/></border>" +
            "<border><left style=\"thin\"><color rgb=\"FFBFC7D1\"/></left><right style=\"thin\"><color rgb=\"FFBFC7D1\"/></right>" +
            "<top style=\"thin\"><color rgb=\"FFBFC7D1\"/></top><bottom style=\"thin\"><color rgb=\"FFBFC7D1\"/></bottom><diagonal/></border>" +
            "</borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"5\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"center\" vertical=\"center\" readingOrder=\"2\" wrapText=\"1\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"right\" vertical=\"center\" readingOrder=\"2\" wrapText=\"1\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"center\" vertical=\"center\" readingOrder=\"2\" wrapText=\"1\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"left\" vertical=\"center\" readingOrder=\"2\" wrapText=\"1\"/></xf>" +
            "</cellXfs>" +
            "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
            "<dxfs count=\"0\"/>" +
            "<tableStyles count=\"0\" defaultTableStyle=\"TableStyleMedium2\" defaultPivotStyle=\"PivotStyleLight16\"/>" +
            "</styleSheet>"
}
