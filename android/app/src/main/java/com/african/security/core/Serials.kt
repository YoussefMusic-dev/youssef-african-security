package com.african.security.core

import java.time.LocalDate

/** توليد الأرقام التسلسلية ومعرّفات QR، بدون أي اعتماد على أندرويد. */
object Serials {

    const val PERSON_PREFIX = "ASG"

    fun personSerial(id: Long): String = PERSON_PREFIX + "-" + id.toString().padStart(6, '0')

    fun incidentNumber(id: Long, year: Int = LocalDate.now().year): String =
        "INC-" + year + "-" + id.toString().padStart(4, '0')

    fun accessNumber(id: Long): String = "ACC-" + id.toString().padStart(6, '0')

    fun qrPayload(serial: String): String = "ASMS:P:" + serial.trim()

    fun parseQrPayload(raw: String?): String? {
        if (raw == null) return null
        val text = raw.trim()
        if (text.isEmpty()) return null
        val prefixes = listOf("ASMS:P:", "ASMS:", "SERIAL:")
        for (p in prefixes) {
            if (text.startsWith(p, ignoreCase = true)) {
                val serial = text.substring(p.length).trim()
                if (serial.isNotEmpty()) return serial
            }
        }
        if (Regex("^[A-Za-z]{2,6}-\\d{3,}$").matches(text)) return text
        return null
    }

    /** مفتاح كشف التكرار: الاسم + الهاتف + الفيلا مطبَّعين. */
    fun duplicateKey(fullName: String, phone: String, villa: String): String =
        ArabicText.normalize(fullName) + "|" + ArabicText.normalize(phone) + "|" + ArabicText.normalize(villa)
}
