package com.example.ictopms.util

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.ictopms.data.model.Asset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.InputStream
import java.util.Locale

object ExcelImporter {
    private const val TAG = "ExcelImporter"

    suspend fun parseExcelFile(context: Context, uri: Uri): Result<List<Asset>> =
        withContext(Dispatchers.IO) {
            try {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open selected file"))
                stream.use { input ->
                    Result.success(parseExcelStream(input))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Excel import failed", e)
                Result.failure(e)
            }
        }

    fun parseExcelStream(inputStream: InputStream): List<Asset> {
        val assets = mutableListOf<Asset>()
        val formatter = DataFormatter(Locale.US)

        WorkbookFactory.create(inputStream).use { workbook ->
            if (workbook.numberOfSheets == 0) return emptyList()
            val sheet = workbook.getSheetAt(0) ?: return emptyList()
            val headerRow = sheet.getRow(0)
            val colMap = detectColumns(headerRow, formatter)

            for (i in 1..sheet.lastRowNum) {
                val row = sheet.getRow(i) ?: continue
                val article = cellText(row, colMap["article"] ?: 0, formatter)
                val brand = cellText(row, colMap["brand"] ?: 1, formatter)
                val model = cellText(row, colMap["model"] ?: 2, formatter)
                val serialNumber = cellText(row, colMap["serial"] ?: 3, formatter)
                val propertyNo = cellText(row, colMap["property"] ?: 4, formatter)
                val endUser = cellText(row, colMap["end_user"] ?: 5, formatter)
                val location = cellText(row, colMap["location"] ?: 6, formatter)
                val unitCost = parseCost(row, colMap["cost"] ?: 7, formatter)
                val fundSource = cellText(row, colMap["fund"] ?: 8, formatter)

                if (article.isNotBlank() || propertyNo.isNotBlank() || serialNumber.isNotBlank()) {
                    assets.add(
                        Asset(
                            article = article,
                            brand = brand,
                            model = model,
                            serialNumber = serialNumber,
                            propertyNo = propertyNo,
                            endUser = endUser,
                            location = location,
                            unitCost = unitCost,
                            fundSource = fundSource
                        )
                    )
                }
            }
        }
        return assets
    }

    private fun detectColumns(headerRow: Row?, formatter: DataFormatter): Map<String, Int> {
        if (headerRow == null) return emptyMap()
        val map = mutableMapOf<String, Int>()
        for (c in 0 until headerRow.lastCellNum) {
            val h = formatter.formatCellValue(headerRow.getCell(c)).trim().lowercase(Locale.US)
            when {
                h.contains("article") || h.contains("item") || h.contains("description") -> map.putIfAbsent("article", c)
                h.contains("brand") -> map.putIfAbsent("brand", c)
                h.contains("model") -> map.putIfAbsent("model", c)
                h.contains("serial") -> map.putIfAbsent("serial", c)
                h.contains("property") || h.contains("inventory") -> map.putIfAbsent("property", c)
                h.contains("user") || h.contains("issued") || h.contains("accountable") -> map.putIfAbsent("end_user", c)
                h.contains("location") || h.contains("office") -> map.putIfAbsent("location", c)
                h.contains("cost") || h.contains("amount") || h.contains("value") -> map.putIfAbsent("cost", c)
                h.contains("fund") -> map.putIfAbsent("fund", c)
            }
        }
        return map
    }

    private fun cellText(row: Row, index: Int, formatter: DataFormatter): String {
        val cell = row.getCell(index) ?: return ""
        return formatter.formatCellValue(cell).trim()
    }

    private fun parseCost(row: Row, index: Int, formatter: DataFormatter): Double {
        val cell = row.getCell(index) ?: return 0.0
        return try {
            cell.numericCellValue
        } catch (_: Exception) {
            val raw = formatter.formatCellValue(cell).replace(",", "").replace("PHP", "", ignoreCase = true).trim()
            raw.toDoubleOrNull() ?: 0.0
        }
    }
}
