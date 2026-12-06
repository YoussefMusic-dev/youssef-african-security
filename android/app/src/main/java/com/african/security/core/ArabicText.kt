package com.african.security.core

/**
 * تطبيع النص العربي والأرقام لاستخدامه في البحث الجزئي.
 * كل شيء هنا يعمل بدون أي اعتماد على أندرويد، ويتم اختباره على JVM.
 */
object ArabicText {

    private const val ARABIC_INDIC_START = '\u0660'
    private const val PERSIAN_START = '\u06F0'

    /** يحول الأرقام العربية/الفارسية إلى أرقام إنجليزية. */
    fun digitsToAscii(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(when (ch) {
                in '\u0660'..'\u0669' -> ('0' + (ch - ARABIC_INDIC_START))
                in '\u06F0'..'\u06F9' -> ('0' + (ch - PERSIAN_START))
                else -> ch
            })
        }
        return sb.toString()
    }

    fun toArabicDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(if (ch in '0'..'9') ('\u0660' + (ch - '0')) else ch)
        }
        return sb.toString()
    }

    private fun isDiacritic(ch: Char): Boolean =
        ch in '\u064B'..'\u065F' || ch == '\u0670' || ch == '\u0640' ||
            ch in '\u06D6'..'\u06DC' || ch in '\u06DF'..'\u06E4' ||
            ch in '\u06E7'..'\u06E8' || ch in '\u06EA'..'\u06ED'

    private fun fold(ch: Char): Char = when (ch) {
        'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
        'ى', 'ئ' -> 'ي'
        'ة', 'ہ' -> 'ه'
        'ک' -> 'ك'
        else -> ch
    }

    /**
     * نص مطبَّع: حروف صغيرة، بلا تشكيل، أ/إ/آ -> ا، ى -> ي، ة -> ه، أرقام إنجليزية،
     * ومسافات مفردة بين الكلمات.
     */
    fun normalize(input: String): String = normalizeWithMap(input).text

    /** نفس التطبيع، مع خريطة ترجع كل حرف مطبَّع إلى موضعه في النص الأصلي (للتمييز بالألوان). */
    fun normalizeWithMap(input: String): NormalizedText {
        val ascii = digitsToAscii(input)
        val sb = StringBuilder(ascii.length)
        val map = IntArray(ascii.length)
        var lastWasSpace = true
        for (i in ascii.indices) {
            val raw = ascii[i]
            if (isDiacritic(raw)) continue
            val folded = if (raw.isWhitespace()) null else fold(raw.lowercaseChar())
            if (folded == null || !folded.isLetterOrDigit()) {
                if (!lastWasSpace && sb.isNotEmpty()) {
                    sb.append(' ')
                    map[sb.length - 1] = i
                    lastWasSpace = true
                }
                continue
            }
            sb.append(folded)
            map[sb.length - 1] = i
            lastWasSpace = false
        }
        while (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.deleteCharAt(sb.length - 1)
        }
        return NormalizedText(sb.toString(), map.copyOf(sb.length))
    }

    fun looseEquals(a: String, b: String): Boolean = normalize(a) == normalize(b)

    /** كلمات مطبَّعة فريدة، بحد أقصى [limit] كلمة. */
    fun terms(query: String, limit: Int = 6): List<String> {
        val norm = normalize(query)
        if (norm.isEmpty()) return emptyList()
        return norm.split(' ').filter { it.isNotEmpty() }.distinct().take(limit)
    }
}

/** نص مطبَّع مع إمكانية إرجاع نطاق في النص الأصلي. */
class NormalizedText(val text: String, private val indexMap: IntArray) {

    /** يرجع النطاقات (بمواضع النص الأصلي) التي يظهر فيها أي من الكلمات. */
    fun rangesOf(terms: List<String>): List<IntRange> {
        if (text.isEmpty() || terms.isEmpty()) return emptyList()
        val found = ArrayList<IntRange>()
        for (term in terms) {
            if (term.isEmpty()) continue
            var from = 0
            var guard = 0
            while (from <= text.length - term.length && guard < 40) {
                val at = text.indexOf(term, from)
                if (at < 0) break
                val startOrig = indexMap.getOrElse(at) { 0 }
                val endOrig = indexMap.getOrElse(at + term.length - 1) { startOrig }
                found.add(startOrig..endOrig)
                from = at + term.length
                guard++
            }
        }
        return merge(found)
    }

    private fun merge(ranges: List<IntRange>): List<IntRange> {
        if (ranges.isEmpty()) return ranges
        val sorted = ranges.sortedBy { it.first }
        val out = ArrayList<IntRange>()
        var cur = sorted.first()
        for (r in sorted.drop(1)) {
            cur = if (r.first <= cur.last + 1) cur.first..maxOf(cur.last, r.last) else {
                out.add(cur)
                r
            }
        }
        out.add(cur)
        return out
    }
}
