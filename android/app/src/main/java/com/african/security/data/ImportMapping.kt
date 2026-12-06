package com.african.security.data

import com.african.security.core.ArabicText
import com.african.security.core.PersonDraft

/** تحويل نصوص Excel العربية/الإنجليزية إلى أنواع التطبيق. */
fun personTypeFromLabel(label: String): PersonType? {
    val normalized = ArabicText.normalize(label)
    if (normalized.isEmpty()) return null
    return PersonType.entries.firstOrNull {
        ArabicText.normalize(it.labelAr) == normalized || it.name.equals(label.trim(), ignoreCase = true)
    } ?: when (normalized) {
        "مالك", "owner", "owners" -> PersonType.OWNER
        "مستاجر", "tenant" -> PersonType.TENANT
        "سايق مالك", "owner driver" -> PersonType.OWNER_DRIVER
        "سايق مستاجر", "tenant driver" -> PersonType.TENANT_DRIVER
        "زاير", "visitor" -> PersonType.VISITOR
        else -> PersonType.OTHER
    }
}

fun recordStatusFromLabel(label: String): RecordStatus? {
    val normalized = ArabicText.normalize(label)
    if (normalized.isEmpty()) return null
    return RecordStatus.entries.firstOrNull {
        ArabicText.normalize(it.labelAr) == normalized || it.name.equals(label.trim(), ignoreCase = true)
    } ?: when (normalized) {
        "نشط", "active" -> RecordStatus.ACTIVE
        "غير نشط", "inactive" -> RecordStatus.INACTIVE
        "منتهي", "expired" -> RecordStatus.EXPIRED
        else -> null
    }
}

/**
 * دمج صف من Excel مع سجل موجود (أو إنشاء سجل جديد).
 * الخلايا الفارغة لا تمحو بيانات موجودة.
 */
fun PersonDraft.toEntity(base: PersonEntity?, locationId: Long): PersonEntity {
    val seed = base ?: PersonEntity(fullName = fullName.trim(), locationId = locationId)
    return seed.copy(
        fullName = fullName.trim().ifBlank { seed.fullName },
        personType = personTypeFromLabel(typeLabel) ?: seed.personType,
        villaNumber = villa.ifBlank { seed.villaNumber },
        plateLetters = plateLetters.ifBlank { seed.plateLetters },
        plateNumbers = plateNumbers.ifBlank { seed.plateNumbers },
        plateFull = plateFull.ifBlank { seed.plateFull }.ifBlank {
            (plateLetters.ifBlank { seed.plateLetters } + " " + plateNumbers.ifBlank { seed.plateNumbers }).trim()
        },
        phone = phone.ifBlank { seed.phone },
        phoneAlt = phoneAlt.ifBlank { seed.phoneAlt },
        nationalId = nationalId.ifBlank { seed.nationalId },
        registrationDate = registrationDate ?: seed.registrationDate,
        expirationDate = expirationDate ?: seed.expirationDate,
        notes = notes.ifBlank { seed.notes },
        status = recordStatusFromLabel(statusLabel) ?: seed.status,
        locationId = locationId
    )
}
