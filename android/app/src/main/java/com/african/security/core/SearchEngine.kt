package com.african.security.core

/** نوع السجل في نتائج البحث الموحّد. */
enum class SearchKind(val labelAr: String) {
    PERSON("شخص"),
    VEHICLE("مركبة"),
    VISITOR("زائر"),
    INCIDENT("بلاغ"),
    ACCESS("دخول");

    companion object {
        fun from(value: String): SearchKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PERSON
    }
}

/** صف نتيجة بحث كما يخرج من قاعدة البيانات. */
data class SearchRowData(
    val kind: SearchKind,
    val id: Long,
    val serial: String,
    val title: String,
    val phone: String,
    val phoneAlt: String,
    val villa: String,
    val plate: String,
    val status: String,
    val notes: String,
    val locationName: String,
    val blob: String,
    val updatedAt: Long
)

/**
 * ترتيب نتائج البحث وإبراز الكلمات. يعمل على JVM بالكامل.
 */
object SearchEngine {

    /** وزن كل نوع عند تساوي الدرجات: الأشخاص أولًا. */
    private fun kindOrder(kind: SearchKind): Int = when (kind) {
        SearchKind.PERSON -> 0
        SearchKind.VEHICLE -> 1
        SearchKind.VISITOR -> 2
        SearchKind.ACCESS -> 3
        SearchKind.INCIDENT -> 4
    }

    fun score(row: SearchRowData, terms: List<String>): Int {
        if (terms.isEmpty()) return 0
        val serial = ArabicText.normalize(row.serial)
        val title = ArabicText.normalize(row.title)
        val phone = ArabicText.normalize(row.phone)
        val phoneAlt = ArabicText.normalize(row.phoneAlt)
        val villa = ArabicText.normalize(row.villa)
        val plate = ArabicText.normalize(row.plate)
        val location = ArabicText.normalize(row.locationName)
        val notes = ArabicText.normalize(row.notes)
        val blob = row.blob

        var total = 0
        for (term in terms) {
            total += when {
                serial == term -> 240
                serial.startsWith(term) -> 210
                serial.contains(term) -> 180
                title == term -> 170
                title.startsWith(term) -> 150
                title.contains(term) -> 125
                phone.startsWith(term) -> 115
                phone.contains(term) -> 95
                phoneAlt.contains(term) -> 85
                villa == term -> 100
                villa.startsWith(term) -> 90
                plate.contains(term) -> 80
                location.startsWith(term) -> 45
                location.contains(term) -> 35
                notes.contains(term) -> 20
                blob.contains(term) -> 10
                else -> 0
            }
        }
        // مكافأة عندما تكون كل الكلمات متجاورة في العنوان (مثال: "يوسف عبد")
        val phrase = terms.joinToString(" ")
        if (terms.size > 1 && title.contains(phrase)) total += 60
        return total
    }

    /** يفلتر ويرتب النتائج: الأكثر صلة أولًا ثم الأحدث. */
    fun rank(rows: List<SearchRowData>, terms: List<String>, limit: Int = 200): List<SearchRowData> {
        if (terms.isEmpty()) return emptyList()
        val scored = rows.map { it to score(it, terms) }
            .filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<SearchRowData, Int>> { it.second }
                    .thenBy { kindOrder(it.first.kind) }
                    .thenByDescending { it.first.updatedAt }
            )
        return scored.take(limit).map { it.first }
    }

    /** نطاقات التمييز داخل نص معروض. */
    fun highlight(text: String, terms: List<String>): List<IntRange> =
        if (text.isEmpty() || terms.isEmpty()) emptyList()
        else ArabicText.normalizeWithMap(text).rangesOf(terms)
}
