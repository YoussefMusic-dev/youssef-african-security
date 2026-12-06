package com.african.security.core

import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

/**
 * قارئ xlsx مبسّط يعمل بدون أي مكتبة خارجية: يفكّ ضغط الملف ويقرأ
 * النصوص المشتركة والأوراق، ويُرجع الصفوف كخلايا نصية.
 */
object XlsxReader {

    data class Sheet(val name: String, val rows: List<List<String>>)

    private val rowRegex = Regex("(?s)<row\\b([^>]*)>(.*?)</row>")
    private val cellRegex = Regex("(?s)<c\\b([^>]*)>(.*?)</c>")
    private val textRegex = Regex("(?s)<t\\b[^>]*>(.*?)</t>")
    private val valueRegex = Regex("(?s)<v\\b[^>]*>(.*?)</v>")
    private val siRegex = Regex("(?s)<si\\b[^>]*>(.*?)</si>")
    private val refRegex = Regex("r=\"([A-Z]+)(\\d+)\"")

    fun read(bytes: ByteArray): List<Sheet> {
        val entries = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val data = zip.readBytes()
                    if (data.isNotEmpty()) entries[entry.name] = data
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        if (entries.isEmpty()) throw IllegalArgumentException("الملف ليس بصيغة xlsx")

        val shared = entries["xl/sharedStrings.xml"]
            ?.let { sharedStrings(text(it)) } ?: emptyList()

        val names = entries["xl/workbook.xml"]?.let { sheetNames(text(it)) } ?: emptyList()

        val sheetPaths = entries.keys
            .filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
            .sortedBy { path ->
                path.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: 0
            }
        if (sheetPaths.isEmpty()) throw IllegalArgumentException("الملف لا يحتوي على أوراق عمل")

        return sheetPaths.mapIndexed { index, path ->
            val name = names.getOrNull(index) ?: "Sheet${index + 1}"
            Sheet(name, parseSheet(text(entries[path]!!), shared))
        }
    }

    private fun text(bytes: ByteArray) = String(bytes, StandardCharsets.UTF_8)

    private fun sheetNames(xml: String): List<String> =
        Regex("<sheet\\b[^>]*name=\"([^\"]*)\"").findAll(xml).map { unescape(it.groupValues[1]) }.toList()

    private fun sharedStrings(xml: String): List<String> =
        siRegex.findAll(xml).map { match ->
            val body = match.groupValues[1]
            val parts = textRegex.findAll(body).map { unescape(it.groupValues[1]) }.toList()
            if (parts.isEmpty()) unescape(body) else parts.joinToString("")
        }.toList()

    private fun parseSheet(xml: String, shared: List<String>): List<List<String>> {
        val rows = ArrayList<List<String>>()
        for (rowMatch in rowRegex.findAll(xml)) {
            val body = rowMatch.groupValues[2]
            val cells = sortedMapOf<Int, String>()
            for (cellMatch in cellRegex.findAll(body)) {
                val attrs = cellMatch.groupValues[1]
                val content = cellMatch.groupValues[2]
                val column = refRegex.find(attrs)?.groupValues?.get(1)?.let { columnIndex(it) } ?: cells.size
                val type = Regex("t=\"([^\"]*)\"").find(attrs)?.groupValues?.get(1) ?: ""
                val value = when (type) {
                    "s" -> {
                        val index = valueRegex.find(content)?.groupValues?.get(1)?.trim()?.toIntOrNull()
                        if (index != null && index in shared.indices) shared[index] else ""
                    }
                    "inlineStr" -> textRegex.findAll(content).joinToString("") { unescape(it.groupValues[1]) }
                    else -> valueRegex.find(content)?.groupValues?.get(1)?.let { unescape(it) } ?: ""
                }
                cells[column] = value
            }
            if (cells.isEmpty()) {
                rows.add(emptyList())
            } else {
                val width = cells.keys.max() + 1
                rows.add(List(width) { cells[it] ?: "" })
            }
        }
        return rows
    }

    private fun columnIndex(letters: String): Int {
        var index = 0
        for (ch in letters.uppercase()) {
            index = index * 26 + (ch - 'A' + 1)
        }
        return (index - 1).coerceAtLeast(0)
    }

    fun unescape(value: String): String {
        if (value.indexOf('&') < 0) return value
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '&') {
                val end = value.indexOf(';', i)
                if (end > i && end - i <= 10) {
                    val entity = value.substring(i + 1, end)
                    val replacement = when {
                        entity == "amp" -> "&"
                        entity == "lt" -> "<"
                        entity == "gt" -> ">"
                        entity == "quot" -> "\""
                        entity == "apos" -> "'"
                        entity.startsWith("#x") || entity.startsWith("#X") ->
                            entity.drop(2).toIntOrNull(16)?.toChar()?.toString()
                        entity.startsWith("#") -> entity.drop(1).toIntOrNull()?.toChar()?.toString()
                        else -> null
                    }
                    if (replacement != null) {
                        out.append(replacement)
                        i = end + 1
                        continue
                    }
                }
            }
            out.append(ch)
            i++
        }
        return out.toString()
    }
}
