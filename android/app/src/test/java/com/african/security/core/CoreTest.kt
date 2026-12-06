package com.african.security.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {

    @Test
    fun arabicNormalizationFoldsHamzaAndDigits() {
        assertEquals(ArabicText.normalize("أحمد"), ArabicText.normalize("احمد"))
        assertEquals(ArabicText.normalize("مُحَمَّد"), ArabicText.normalize("محمد"))
        assertEquals("01012345678", ArabicText.digitsToAscii("٠١٠١٢٣٤٥٦٧٨"))
        assertEquals("25", ArabicText.digitsToAscii("٢٥"))
    }

    @Test
    fun searchTermsSplitArabicQuery() {
        val terms = ArabicText.terms("أحمد 25")
        assertTrue(terms.isNotEmpty())
        assertTrue(terms.any { it.contains("حمد") })
    }

    @Test
    fun searchSqlBuildsUnionWithLocationFilter() {
        val query = SearchSql.build(listOf("احمد", "0101"), listOf(3L, 4L))
        assertTrue(query.sql.contains("UNION ALL"))
        assertTrue(query.sql.contains("LIKE"))
        assertTrue(query.args.isNotEmpty())
        assertTrue(query.args.any { it.toString().contains("0101") })
    }

    @Test
    fun searchSqlWithoutLocationFilterStillBuilds() {
        val query = SearchSql.build(listOf("٢٥"), null)
        assertTrue(query.sql.isNotBlank())
        assertTrue(query.args.isNotEmpty())
    }

    private fun sheet(rows: List<List<String>>) = XlsxReader.Sheet("Sheet1", rows)

    @Test
    fun importPlanReadsColumnsInAnyOrderAndClassifiesRows() {
        val rows = listOf(
            listOf("الهاتف", "الاسم", "الموقع", "رقم الفيلا"),
            listOf("01012345678", "أحمد علي", "كمبوند النخيل", "25"),
            listOf("01012345678", "احمد علي", "كمبوند النخيل", "٢٥"),
            listOf("01099999999", "", "كمبوند النخيل", "7"),
            listOf("", "", "", "")
        )
        val plan = PersonImport.plan(
            sheet(rows),
            emptyList(),
            listOf("كمبوند النخيل"),
            null
        )
        assertEquals(1, plan.added)
        assertEquals(1, plan.duplicates)
        assertEquals(1, plan.invalid)
        assertEquals(0, plan.newLocationNames.size)
        assertEquals("أحمد علي", plan.importable.first().draft.fullName)
        assertEquals(2, plan.importable.first().rowNumber)
    }

    @Test
    fun importPlanMatchesExistingSerialAsUpdate() {
        val existing = listOf(ExistingPerson(7L, "ASG-000007", "x|y|z"))
        val rows = listOf(
            listOf("الاسم", "الرقم التسلسلي", "الموقع"),
            listOf("سامي فؤاد", "asg-000007", "موقع جديد")
        )
        val plan = PersonImport.plan(sheet(rows), existing, listOf("الموقع القديم"), null)
        assertEquals(1, plan.updated)
        assertEquals(0, plan.added)
        assertEquals(7L, plan.importable.first().matchId)
        assertEquals(listOf("موقع جديد"), plan.newLocationNames)
    }

    @Test
    fun importParsesExcelSerialAndTextDates() {
        val serialDate = PersonImport.parseDateCell("45992")
        assertNotNull(serialDate)
        assertEquals(2025, java.time.LocalDate.ofEpochDay(serialDate!!).year)
        assertEquals(12, java.time.LocalDate.ofEpochDay(serialDate).monthValue)
        val text = PersonImport.parseDateCell("31/12/2026")
        assertNotNull(text)
        assertEquals(31, java.time.LocalDate.ofEpochDay(text!!).dayOfMonth)
        assertEquals(2026, java.time.LocalDate.ofEpochDay(text).year)
        assertEquals(null, PersonImport.parseDateCell("غير محدد"))
    }

    @Test
    fun serialsAndQrPayloadRoundTrip() {
        val serial = Serials.personSerial(42)
        assertEquals("ASG-000042", serial)
        assertEquals(serial, Serials.parseQrPayload(Serials.qrPayload(serial)))
        assertEquals(serial, Serials.parseQrPayload(serial))
    }

    @Test
    fun duplicateKeyIgnoresDiacriticsAndDigitsShape() {
        val a = Serials.duplicateKey("أحمد علي", "٠١٠١٢٣٤٥٦٧٨", "٢٥")
        val b = Serials.duplicateKey("احمد علي", "01012345678", "25")
        assertEquals(a, b)
    }
}

/** تحقّق من ملف القالب الحقيقي الذي أرسله العميل، لا من ملف نولّده بأنفسنا. */
class TemplateFileTest {

    private fun template(): ByteArray =
        javaClass.classLoader!!.getResourceAsStream("template.xlsx")!!.readBytes()

    private val expectedHeaders = listOf(
        "رقم التسلسل", "الاسم", "نوع الشخص", "رقم الفيلا", "حروف اللوحة", "أرقام اللوحة",
        "الهاتف", "هاتف بديل", "الرقم القومي", "تاريخ التسجيل", "تاريخ الانتهاء",
        "الحالة", "الموقع", "ملاحظات"
    )

    @Test
    fun templateHeadersAreDetectedInOrder() {
        val sheets = XlsxReader.read(template())
        assertTrue(sheets.size >= 2)
        val header = sheets.first().rows.first()
        assertEquals(expectedHeaders, header)
        val columns = PersonImport.detectColumns(header)
        assertEquals(14, columns.size)
        assertEquals(0, columns[PersonImport.Field.SERIAL])
        assertEquals(1, columns[PersonImport.Field.NAME])
        assertEquals(2, columns[PersonImport.Field.TYPE])
        assertEquals(5, columns[PersonImport.Field.PLATE_NUMBERS])
        assertEquals(6, columns[PersonImport.Field.PHONE])
        assertEquals(7, columns[PersonImport.Field.PHONE_ALT])
        assertEquals(9, columns[PersonImport.Field.REGISTRATION])
        assertEquals(12, columns[PersonImport.Field.LOCATION])
        org.junit.Assert.assertFalse(columns.containsKey(PersonImport.Field.PLATE_FULL))
    }

    @Test
    fun exampleRowsProduceCorrectPlan() {
        val sheets = XlsxReader.read(template())
        val header = sheets.first().rows.first()
        val exampleRows = sheets[1].rows.drop(1).filter { row -> row.any { it.isNotBlank() } }
        val sheet = XlsxReader.Sheet("الأشخاص", listOf(header) + exampleRows)
        val plan = PersonImport.plan(sheet, emptyList(), emptyList(), null)

        assertTrue("expected at least 3 importable rows, got ${plan.totalRows}", plan.added >= 3)
        val first = plan.importable.first()
        assertEquals("يوسف", first.draft.fullName.substringBefore(" "))
        assertEquals("25", first.draft.villa)
        assertEquals("01012345678", first.draft.phone)
        assertTrue("location was: " + first.draft.locationName, first.draft.locationName.isNotBlank())
        assertNotNull(first.draft.registrationDate)
        assertEquals(2026, java.time.LocalDate.ofEpochDay(first.draft.registrationDate!!).year)
    }

    @Test
    fun exportHeadersMatchTheTemplateExactly() {
        assertEquals(expectedHeaders, com.african.security.export.Tables.PERSON_HEADERS)
    }
}
