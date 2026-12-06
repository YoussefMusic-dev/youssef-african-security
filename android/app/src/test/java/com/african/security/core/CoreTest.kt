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
