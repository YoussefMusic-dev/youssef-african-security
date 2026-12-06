package com.african.security.ui

import com.african.security.core.ArabicText
import com.african.security.core.ImportPlan
import com.african.security.core.ImportStatus
import com.african.security.data.Repository
import com.african.security.data.toEntity

/** تنفيذ خطة الاستيراد على قاعدة البيانات: دمج فقط، بدون حذف أي شيء. */
object ImportRunner {

    data class Result(
        val added: Int,
        val updated: Int,
        val skipped: Int,
        val rejected: Int,
        val createdLocations: List<String>,
        val errors: List<String>
    )

    suspend fun execute(repo: Repository, plan: ImportPlan): Result {
        val createdLocations = ArrayList<String>()
        for (name in plan.newLocationNames) {
            val existing = repo.locationsOnce().any { ArabicText.normalize(it.name) == ArabicText.normalize(name) }
            if (!existing) {
                runCatching { repo.saveLocation(null, name, "", "") }
                    .onSuccess { createdLocations.add(name) }
            }
        }
        val byName = repo.locationsOnce().associateBy { ArabicText.normalize(it.name) }

        var added = 0
        var updated = 0
        val errors = ArrayList<String>()

        for (row in plan.importable) {
            val location = byName[ArabicText.normalize(row.draft.locationName)]
            if (location == null) {
                errors.add("صف ${row.rowNumber}: الموقع غير موجود")
                continue
            }
            val base = if (row.status == ImportStatus.UPDATE) repo.person(row.matchId) else null
            val entity = row.draft.toEntity(base, location.id)
            runCatching { repo.savePerson(entity, location.name) }
                .onSuccess {
                    if (row.status == ImportStatus.UPDATE) updated++ else added++
                }
                .onFailure { errors.add("صف ${row.rowNumber}: ${it.message ?: "تعذر الحفظ"}") }
        }

        return Result(
            added = added,
            updated = updated,
            skipped = plan.duplicates,
            rejected = plan.invalid,
            createdLocations = createdLocations,
            errors = errors
        )
    }
}
