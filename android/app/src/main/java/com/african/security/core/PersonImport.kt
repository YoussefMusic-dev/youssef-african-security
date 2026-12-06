package com.african.security.core

import java.time.LocalDate

/** بيانات صف واحد من ملف Excel قبل تحويله إلى سجل. */
data class PersonDraft(
    val fullName: String = "",
    val typeLabel: String = "",
    val villa: String = "",
    val plateLetters: String = "",
    val plateNumbers: String = "",
    val plateFull: String = "",
    val phone: String = "",
    val phoneAlt: String = "",
    val nationalId: String = "",
    val registrationDate: Long? = null,
    val expirationDate: Long? = null,
    val notes: String = "",
    val statusLabel: String = "",
    val locationName: String = "",
    val serialInFile: String = ""
)

enum class ImportStatus { NEW, UPDATE, DUPLICATE, INVALID }

data class ExistingPerson(val id: Long, val serial: String, val duplicateKey: String)

data class ImportRow(
    val rowNumber: Int,
    val draft: PersonDraft,
    val status: ImportStatus,
    val matchId: Long = 0L,
    val reason: String = ""
)

data class ImportPlan(
    val rows: List<ImportRow>,
    val newLocationNames: List<String>
) {
    val totalRows: Int get() = rows.size
    val added: Int get() = rows.count { it.status == ImportStatus.NEW }
    val updated: Int get() = rows.count { it.status == ImportStatus.UPDATE }
    val duplicates: Int get() = rows.count { it.status == ImportStatus.DUPLICATE }
    val invalid: Int get() = rows.count { it.status == ImportStatus.INVALID }
    val importable: List<ImportRow> get() = rows.filter { it.status == ImportStatus.NEW || it.status == ImportStatus.UPDATE }
    val issues: List<ImportRow> get() = rows.filter { it.status == ImportStatus.DUPLICATE || it.status == ImportStatus.INVALID }
}

/**
 * استيراد الأشخاص من ورقة Excel: يتعرّف على الأعمدة بالاسم (عربي أو إنجليزي)
 * بأي ترتيب، ويتجاهل الأعمدة الزائدة، ويصنّف كل صف قبل أي كتابة في قاعدة البيانات.
 */
object PersonImport {

    enum class Field { SERIAL, NAME, TYPE, VILLA, PLATE_LETTERS, PLATE_NUMBERS, PLATE_FULL, PHONE, PHONE_ALT, NATIONAL_ID, REGISTRATION, EXPIRATION, NOTES, STATUS, LOCATION }

    private val synonyms: Map<Field, List<String>> = mapOf(
        Field.SERIAL to listOf("serial", "serial number", "رقم تسلسلي", "الرقم التسلسلي", "التسلسل", "رقم السجل", "كود", "code"),
        Field.NAME to listOf("name", "full name", "person", "person name", "الاسم", "اسم", "الاسم بالكامل", "اسم الشخص", "اسم المالك", "owner name"),
        Field.TYPE to listOf("type", "person type", "النوع", "نوع", "نوع الشخص", "صفة", "الصفة"),
        Field.VILLA to listOf("villa", "villa number", "villa no", "house", "unit", "الفيلا", "رقم الفيلا", "فيلا", "الوحدة", "رقم الوحدة", "المنزل"),
        Field.PLATE_LETTERS to listOf("plate letters", "letters", "حروف اللوحة", "حروف", "الحروف"),
        Field.PLATE_NUMBERS to listOf("plate numbers", "numbers", "أرقام اللوحة", "ارقام اللوحة", "أرقام", "ارقام"),
        Field.PLATE_FULL to listOf("plate", "plate number", "plate full", "car plate", "اللوحة", "رقم اللوحة", "لوحة السيارة", "لوحة"),
        Field.PHONE to listOf("phone", "mobile", "telephone", "phone number", "الهاتف", "هاتف", "الموبايل", "موبايل", "الجوال", "رقم الهاتف", "تليفون"),
        Field.PHONE_ALT to listOf("phone 2", "second phone", "alt phone", "alternative phone", "هاتف بديل", "هاتف آخر", "رقم آخر", "هاتف اضافي", "هاتف إضافي"),
        Field.NATIONAL_ID to listOf("national id", "id", "national number", "الرقم القومي", "رقم قومي", "بطاقة"),
        Field.REGISTRATION to listOf("registration", "registration date", "date", "start date", "تاريخ التسجيل", "تاريخ", "تاريخ البدء"),
        Field.EXPIRATION to listOf("expiration", "expiry", "expiration date", "end date", "تاريخ الانتهاء", "تاريخ انتهاء", "انتهاء", "تاريخ النهاية"),
        Field.NOTES to listOf("notes", "note", "comment", "ملاحظات", "ملاحظة", "تعليق"),
        Field.STATUS to listOf("status", "state", "الحالة", "حالة"),
        Field.LOCATION to listOf("location", "site", "branch", "الموقع", "موقع", "الفرع", "فرع")
    )

    private val normalizedSynonyms: Map<Field, List<String>> =
        synonyms.mapValues { (_, list) -> list.map { ArabicText.normalize(it) } }

    fun detectColumns(header: List<String>): Map<Field, Int> {
        val found = HashMap<Field, Int>()
        val normalized = header.map { ArabicText.normalize(it) }
        // 1) مطابقة تامة أولًا لكل الأعمدة، حتى لا يسرق "هاتف" عمود "هاتف بديل"
        normalized.forEachIndexed { index, text ->
            if (text.isEmpty()) return@forEachIndexed
            for ((field, options) in normalizedSynonyms) {
                if (found.containsKey(field)) continue
                if (options.any { it == text }) {
                    found[field] = index
                    break
                }
            }
        }
        // 2) ثم مطابقة جزئية للأعمدة التي لم تُطابق
        val used = found.values.toHashSet()
        normalized.forEachIndexed { index, text ->
            if (text.isEmpty() || used.contains(index)) return@forEachIndexed
            for ((field, options) in normalizedSynonyms) {
                if (found.containsKey(field)) continue
                if (options.any { it.length > 3 && text.contains(it) }) {
                    found[field] = index
                    used.add(index)
                    break
                }
            }
        }
        return found
    }

    fun isHeaderRow(row: List<String>): Boolean {
        val columns = detectColumns(row)
        return columns.containsKey(Field.NAME)
    }

    fun plan(
        sheet: XlsxReader.Sheet,
        existing: List<ExistingPerson>,
        locations: List<String>,
        defaultLocation: String?
    ): ImportPlan {
        val headerIndex = sheet.rows.indices.firstOrNull { it < 8 && isHeaderRow(sheet.rows[it]) }
            ?: throw IllegalArgumentException("لم يتم العثور على صف العناوين أو عمود الاسم في الملف")
        val columns = detectColumns(sheet.rows[headerIndex])

        val bySerial = HashMap<String, ExistingPerson>()
        val byKey = HashMap<String, ExistingPerson>()
        for (person in existing) {
            val serialKey = ArabicText.normalize(person.serial)
            if (serialKey.isNotEmpty()) bySerial[serialKey] = person
            val key = person.duplicateKey.trim()
            if (key.isNotEmpty()) byKey[key] = person
        }
        val knownLocations = locations.map { ArabicText.normalize(it) }.toHashSet()
        val seenSerials = HashSet<String>()
        val seenKeys = HashSet<String>()
        val newLocations = LinkedHashSet<String>()
        val rows = ArrayList<ImportRow>()

        for (index in (headerIndex + 1) until sheet.rows.size) {
            val row = sheet.rows[index]
            val rowNumber = index + 1
            if (row.all { it.isBlank() }) continue

            fun cell(field: Field): String {
                val column = columns[field] ?: return ""
                return row.getOrNull(column)?.trim() ?: ""
            }

            val draft = PersonDraft(
                fullName = cell(Field.NAME),
                typeLabel = cell(Field.TYPE),
                villa = cell(Field.VILLA),
                plateLetters = cell(Field.PLATE_LETTERS),
                plateNumbers = cell(Field.PLATE_NUMBERS),
                plateFull = cell(Field.PLATE_FULL),
                phone = ArabicText.digitsToAscii(cell(Field.PHONE)),
                phoneAlt = ArabicText.digitsToAscii(cell(Field.PHONE_ALT)),
                nationalId = ArabicText.digitsToAscii(cell(Field.NATIONAL_ID)),
                registrationDate = parseDateCell(cell(Field.REGISTRATION)),
                expirationDate = parseDateCell(cell(Field.EXPIRATION)),
                notes = cell(Field.NOTES),
                statusLabel = cell(Field.STATUS),
                locationName = cell(Field.LOCATION).ifBlank { defaultLocation.orEmpty() },
                serialInFile = cell(Field.SERIAL)
            ).let {
                if (it.plateFull.isBlank() && (it.plateLetters.isNotBlank() || it.plateNumbers.isNotBlank())) {
                    it.copy(plateFull = (it.plateLetters + " " + it.plateNumbers).trim())
                } else it
            }

            if (draft.fullName.isBlank()) {
                rows.add(ImportRow(rowNumber, draft, ImportStatus.INVALID, reason = "الاسم مفقود"))
                continue
            }
            if (draft.locationName.isBlank()) {
                rows.add(ImportRow(rowNumber, draft, ImportStatus.INVALID, reason = "الموقع مفقود"))
                continue
            }

            val serialKey = ArabicText.normalize(draft.serialInFile)
            val key = Serials.duplicateKey(draft.fullName, draft.phone, draft.villa)
            if (serialKey.isNotEmpty() && !seenSerials.add(serialKey)) {
                rows.add(ImportRow(rowNumber, draft, ImportStatus.DUPLICATE, reason = "مكرر داخل الملف (نفس الرقم التسلسلي)"))
                continue
            }
            if (seenKeys.contains(key)) {
                rows.add(ImportRow(rowNumber, draft, ImportStatus.DUPLICATE, reason = "مكرر داخل الملف (نفس الاسم والهاتف والفيلا)"))
                continue
            }
            seenKeys.add(key)

            val match = (if (serialKey.isNotEmpty()) bySerial[serialKey] else null) ?: byKey[key]
            if (match != null) {
                rows.add(ImportRow(rowNumber, draft, ImportStatus.UPDATE, matchId = match.id, reason = "سجل موجود"))
            } else {
                rows.add(ImportRow(rowNumber, draft, ImportStatus.NEW))
            }

            if (!knownLocations.contains(ArabicText.normalize(draft.locationName))) {
                newLocations.add(draft.locationName.trim())
            }
        }

        return ImportPlan(rows, newLocations.toList())
    }

    /** يقبل تواريخ نصية بأشكال متعددة، وأرقام Excel التسلسلية. */
    fun parseDateCell(raw: String): Long? {
        val text = ArabicText.digitsToAscii(raw).trim()
        if (text.isEmpty()) return null
        val iso = text.take(10).replace('/', '-')
        if (Regex("^\\d{4}-\\d{1,2}-\\d{1,2}$").matches(iso)) {
            val parts = iso.split('-')
            runCatching {
                LocalDate.of(parts[0].toInt(), parts[1].toInt(), parts[2].toInt()).toEpochDay()
            }.getOrNull()?.let { return it }
        }
        Dates.parseDate(text)?.let { return it }
        val number = text.toDoubleOrNull()
        if (number != null && number > 20000 && number < 80000) {
            return LocalDate.of(1899, 12, 30).plusDays(number.toLong()).toEpochDay()
        }
        return null
    }
}
