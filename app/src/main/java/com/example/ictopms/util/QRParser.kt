package com.example.ictopms.util

data class ScannedAssetInfo(
    val rawCode: String,
    val extractedId: String? = null,
    val extractedPropertyNo: String? = null,
    val office: String? = null,
    val itemId: String? = null,
    val brand: String? = null,
    val model: String? = null,
    val cpu: String? = null,
    val serialNumber: String? = null,
    val issuedTo: String? = null,
    val article: String? = null
)

object QRParser {

    private val PMS_PATTERN = Regex("^[A-Za-z]+-(?:[0-9]+|[Ll][A-Za-z0-9]{4,10})$")

    fun parse(code: String): ScannedAssetInfo {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return ScannedAssetInfo(rawCode = "")

        // 1. Try App-Generated or structured JSON payload (pure Kotlin, JVM-testable)
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            val fields = parseSimpleJson(trimmed)
            if (fields.isNotEmpty()) {
                val idStr = fields["id"]?.takeIf { it.isNotBlank() }
                val office = fields["office"]?.takeIf { it.isNotBlank() }
                    ?: idStr?.takeIf { it.contains("-") }?.substringBefore("-")
                val normalizedId = when {
                    idStr == null -> null
                    idStr.contains("-") -> idStr.uppercase()
                    !office.isNullOrBlank() -> "${office.uppercase()}-${idStr.padStart(3, '0')}"
                    else -> idStr
                }
                return ScannedAssetInfo(
                    rawCode = trimmed,
                    extractedId = normalizedId,
                    extractedPropertyNo = fields["property_no"]?.takeIf { it.isNotBlank() },
                    office = office?.uppercase(),
                    itemId = fields["item_id"]?.takeIf { it.isNotBlank() },
                    brand = fields["brand"]?.takeIf { it.isNotBlank() },
                    model = fields["model"]?.takeIf { it.isNotBlank() },
                    cpu = fields["cpu"]?.takeIf { it.isNotBlank() },
                    serialNumber = fields["serial_number"]?.takeIf { it.isNotBlank() }
                        ?: fields["serial"]?.takeIf { it.isNotBlank() },
                    issuedTo = fields["issued_to"]?.takeIf { it.isNotBlank() },
                    article = fields["article"]?.takeIf { it.isNotBlank() }
                )
            }
        }

        // 2. Try PMS Code Pattern (e.g. ICTO-001, CAS-001) — preserve full office prefix!
        if (PMS_PATTERN.matches(trimmed)) {
            val parts = trimmed.uppercase().split("-")
            return ScannedAssetInfo(
                rawCode = trimmed,
                extractedId = "${parts[0]}-${parts[1]}",
                office = parts[0]
            )
        }

        // 3. Try Legacy Multi-Line / Key-Value Supply Office Sticker
        if (trimmed.contains(":") || trimmed.contains("=") || trimmed.contains("\n") || trimmed.contains("|")) {
            val kv = parseLegacyKeyValues(trimmed)
            if (kv.isNotEmpty()) {
                val propNo = kv["inventory_no"] ?: kv["property_no"] ?: kv["inv_no"]
                val serial = kv["serial_number"] ?: kv["serial_no"] ?: kv["serial"] ?: kv["sn"]
                val itemId = kv["item_id"] ?: kv["id"]
                return ScannedAssetInfo(
                    rawCode = trimmed,
                    extractedPropertyNo = propNo ?: trimmed,
                    itemId = itemId,
                    brand = kv["brand"],
                    model = kv["model"],
                    cpu = kv["cpu"] ?: kv["processor"],
                    serialNumber = serial,
                    issuedTo = kv["issued_to"] ?: kv["end_user"],
                    article = kv["article"] ?: kv["item"]
                )
            }
        }

        // 4. Fallback: Treat as raw Property Number or Serial Number
        return ScannedAssetInfo(
            rawCode = trimmed,
            extractedPropertyNo = trimmed,
            serialNumber = trimmed
        )
    }

    private fun parseSimpleJson(json: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val inner = json.removePrefix("{").removeSuffix("}")
        val pairRegex = Regex(""""([^"\\]+)"\s*:\s*(?:"((?:\\.|[^"\\])*)"|([0-9.\-]+|true|false|null))""")
        pairRegex.findAll(inner).forEach { match ->
            val key = match.groupValues[1].trim().lowercase()
            val strVal = match.groupValues[2]
            val primVal = match.groupValues[3]
            val value = if (match.groups[2] != null) {
                strVal.replace("\\\"", "\"").replace("\\\\", "\\")
            } else if (primVal != "null") {
                primVal
            } else {
                ""
            }
            if (value.isNotEmpty()) {
                result[key] = value.trim()
            }
        }
        return result
    }

    private fun parseLegacyKeyValues(text: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val tokens = text.split('\n', ';', '|')
        for (token in tokens) {
            val idx = token.indexOf(':').takeIf { it >= 0 } ?: token.indexOf('=')
            if (idx <= 0) continue
            val rawKey = token.substring(0, idx).trim().lowercase()
                .replace(".", "")
                .replace(Regex("\\s+"), "_")
            val value = token.substring(idx + 1).trim()
            if (rawKey.isNotEmpty() && value.isNotEmpty()) {
                map[rawKey] = value
            }
        }
        return map
    }
}
