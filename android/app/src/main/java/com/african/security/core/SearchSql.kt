package com.african.security.core

/**
 * استعلام البحث الموحّد. مكتوب مرة واحدة ويُستخدم من التطبيق ومن اختبار SQLite الحقيقي،
 * حتى يُختبر نفس الاستعلام الذي يعمل على الجهاز.
 */
object SearchSql {

    const val LIMIT = 400

    /** توحيد كل الجداول القابلة للبحث في شكل واحد. */
    const val UNION = """
        SELECT 'PERSON' AS kind, p.id AS id, p.serial AS serial, p.fullName AS title,
               p.phone AS phone, p.phoneAlt AS phoneAlt, p.villaNumber AS villa,
               p.plateFull AS plate, p.status AS status, p.notes AS notes,
               l.name AS locationName, p.searchBlob AS blob, p.updatedAt AS updatedAt
        FROM persons p LEFT JOIN locations l ON l.id = p.locationId
        UNION ALL
        SELECT 'VEHICLE', v.id, COALESCE(v.personSerial, ''), v.plateFull, v.phone, '',
               v.villaNumber, v.plateFull, v.authorization, v.notes, l.name, v.searchBlob, v.updatedAt
        FROM vehicles v LEFT JOIN locations l ON l.id = v.locationId
        UNION ALL
        SELECT 'VISITOR', vi.id, '', vi.fullName, vi.phone, '', vi.destinationVilla,
               vi.plateFull, vi.status, vi.notes, l.name, vi.searchBlob, vi.updatedAt
        FROM visitors vi LEFT JOIN locations l ON l.id = vi.locationId
        UNION ALL
        SELECT 'ACCESS', a.id, a.serial, a.personName, '', '', a.villaNumber, a.plateFull,
               a.accessStatus, a.notes, l.name, a.searchBlob, a.updatedAt
        FROM access_records a LEFT JOIN locations l ON l.id = a.locationId
        UNION ALL
        SELECT 'INCIDENT', i.id, i.incidentNumber, i.type, '', '', '', '', i.status,
               i.notes, l.name, i.searchBlob, i.updatedAt
        FROM incidents i LEFT JOIN locations l ON l.id = i.locationId
    """

    data class Query(val sql: String, val args: List<Any>)

    /**
     * [terms] كلمات مطبَّعة. [locationIds] = null لكل المواقع، أو قائمة المواقع المسموحة.
     * كل الكلمات يجب أن تظهر (AND) داخل حقل البحث المطبَّع.
     */
    fun build(terms: List<String>, locationIds: List<Long>?): Query {
        val args = ArrayList<Any>()
        val where = StringBuilder("1=1")
        for (term in terms) {
            where.append(" AND blob LIKE ?")
            args.add("%" + term + "%")
        }
        if (locationIds != null) {
            if (locationIds.isEmpty()) {
                where.append(" AND 1=0")
            } else {
                where.append(" AND locationId IN (")
                where.append(locationIds.joinToString(",") { "?" })
                where.append(")")
                locationIds.forEach { args.add(it) }
            }
        }
        val sql = "SELECT * FROM ($UNION) WHERE $where ORDER BY updatedAt DESC LIMIT $LIMIT"
        return Query(sql, args)
    }

    /** بناء حقل البحث المطبَّع من كل الحقول القابلة للبحث. */
    fun blob(parts: List<String>): String =
        parts.filter { it.isNotBlank() }
            .joinToString(" | ") { ArabicText.normalize(it) }
            .trim()
}
