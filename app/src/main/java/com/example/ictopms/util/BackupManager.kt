package com.example.ictopms.util

import com.example.ictopms.data.model.Asset
import com.example.ictopms.data.model.PMRecord

object BackupManager {

    fun exportAssetsToCsv(assets: List<Asset>): String {
        val sb = StringBuilder()
        sb.appendLine("id,pms_code,office,article,equipment_type,brand,model,serial_number,property_no,end_user,location,unit_cost,fund_source,status,last_pm_date,next_pm_due")
        for (a in assets) {
            val row = listOf(
                a.id,
                a.pmsCode,
                a.office,
                a.article,
                a.equipmentType,
                a.brand,
                a.model,
                a.serialNumber,
                a.propertyNo,
                a.endUser,
                a.location,
                a.unitCost.toString(),
                a.fundSource,
                a.computedStatus,
                a.lastPmDate.toString(),
                a.nextPmDue.toString()
            ).joinToString(",") { escapeCsv(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun exportBackupJson(assets: List<Asset>, records: List<PMRecord>): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"version\": 1,\n")
        sb.append("  \"exported_at\": ${System.currentTimeMillis()},\n")
        sb.append("  \"assets\": [\n")
        assets.forEachIndexed { idx, a ->
            sb.append("    {")
            sb.append("\"id\":\"${escapeJson(a.id)}\",")
            sb.append("\"office\":\"${escapeJson(a.office)}\",")
            sb.append("\"article\":\"${escapeJson(a.article)}\",")
            sb.append("\"equipment_type\":\"${escapeJson(a.equipmentType)}\",")
            sb.append("\"brand\":\"${escapeJson(a.brand)}\",")
            sb.append("\"model\":\"${escapeJson(a.model)}\",")
            sb.append("\"serial_number\":\"${escapeJson(a.serialNumber)}\",")
            sb.append("\"property_no\":\"${escapeJson(a.propertyNo)}\",")
            sb.append("\"end_user\":\"${escapeJson(a.endUser)}\",")
            sb.append("\"location\":\"${escapeJson(a.location)}\",")
            sb.append("\"cpu\":\"${escapeJson(a.cpu)}\",")
            sb.append("\"fund_source\":\"${escapeJson(a.fundSource)}\",")
            sb.append("\"unit_cost\":${a.unitCost},")
            sb.append("\"last_pm_date\":${a.lastPmDate},")
            sb.append("\"next_pm_due\":${a.nextPmDue},")
            sb.append("\"status\":\"${escapeJson(a.status)}\"")
            sb.append("}")
            if (idx < assets.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ],\n")
        sb.append("  \"pm_records\": [\n")
        records.forEachIndexed { idx, r ->
            sb.append("    {")
            sb.append("\"id\":\"${escapeJson(r.id)}\",")
            sb.append("\"asset_id\":\"${escapeJson(r.assetId)}\",")
            sb.append("\"pm_code\":\"${escapeJson(r.pmCode)}\",")
            sb.append("\"technician_name\":\"${escapeJson(r.technicianName)}\",")
            sb.append("\"date\":${r.date},")
            sb.append("\"status\":\"${escapeJson(r.status)}\",")
            sb.append("\"findings\":\"${escapeJson(r.findings)}\"")
            sb.append("}")
            if (idx < records.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ]\n")
        sb.append("}\n")
        return sb.toString()
    }

    fun parseAssetsFromBackupJson(json: String): List<Asset> {
        val assetsKeyIdx = json.indexOf("\"assets\"")
        if (assetsKeyIdx < 0) return emptyList()
        val arrayStart = json.indexOf('[', assetsKeyIdx)
        if (arrayStart < 0) return emptyList()
        val arrayEnd = findMatchingBracket(json, arrayStart) ?: return emptyList()
        val arrayBody = json.substring(arrayStart + 1, arrayEnd)

        val objects = splitTopLevelObjects(arrayBody)
        return objects.mapNotNull { obj ->
            val fields = parseObjectFields(obj)
            if (fields.isEmpty()) return@mapNotNull null
            Asset(
                id = fields["id"] ?: "",
                office = fields["office"]?.ifBlank { "ICTO" } ?: "ICTO",
                article = fields["article"] ?: "",
                equipmentType = fields["equipment_type"] ?: "",
                brand = fields["brand"] ?: "",
                model = fields["model"] ?: "",
                serialNumber = fields["serial_number"] ?: "",
                propertyNo = fields["property_no"] ?: "",
                endUser = fields["end_user"] ?: "",
                location = fields["location"] ?: "",
                cpu = fields["cpu"] ?: "",
                fundSource = fields["fund_source"] ?: "",
                unitCost = fields["unit_cost"]?.toDoubleOrNull() ?: 0.0,
                lastPmDate = fields["last_pm_date"]?.toLongOrNull() ?: 0L,
                nextPmDue = fields["next_pm_due"]?.toLongOrNull() ?: 0L,
                status = fields["status"]?.ifBlank { "ok" } ?: "ok"
            )
        }
    }

    private fun findMatchingBracket(text: String, openIdx: Int): Int? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in openIdx until text.length) {
            val ch = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '[') depth++
                else if (ch == ']') {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private fun splitTopLevelObjects(body: String): List<String> {
        val result = mutableListOf<String>()
        var depth = 0
        var start = -1
        var inString = false
        var escaped = false
        for (i in body.indices) {
            val ch = body[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '{') {
                    if (depth == 0) start = i
                    depth++
                } else if (ch == '}') {
                    depth--
                    if (depth == 0 && start >= 0) {
                        result.add(body.substring(start, i + 1))
                        start = -1
                    }
                }
            }
        }
        return result
    }

    private fun parseObjectFields(obj: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val pairRegex = Regex(""""([^"\\]+)"\s*:\s*(?:"((?:\\.|[^"\\])*)"|([0-9.\-]+|true|false|null))""")
        pairRegex.findAll(obj).forEach { m ->
            val key = m.groupValues[1]
            val value = if (m.groups[2] != null) {
                unescapeJson(m.groupValues[2])
            } else if (m.groupValues[3] != "null") {
                m.groupValues[3]
            } else {
                ""
            }
            map[key] = value
        }
        return map
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")

    private fun unescapeJson(value: String): String =
        value.replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
}
