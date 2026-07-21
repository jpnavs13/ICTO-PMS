package com.example.ictopms.util

import android.content.Context
import android.net.Uri
import com.example.ictopms.data.model.Asset
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.InputStream

object ExcelImporter {

    fun parseExcelFile(context: Context, uri: Uri): List<Asset> {
        val assets = mutableListOf<Asset>()
        var inputStream: InputStream? = null
        try {
            inputStream = context.contentResolver.openInputStream(uri)
            val workbook = WorkbookFactory.create(inputStream)
            val sheet = workbook.getSheetAt(0)
            
            // This is a basic mapper. We might need to adjust column indices 
            // once we see the actual Excel structure.
            for (i in 1..sheet.lastRowNum) {
                val row = sheet.getRow(i) ?: continue
                
                val asset = Asset(
                    article = row.getCell(0)?.toString() ?: "",
                    brand = row.getCell(1)?.toString() ?: "",
                    model = row.getCell(2)?.toString() ?: "",
                    serialNumber = row.getCell(3)?.toString() ?: "",
                    propertyNo = row.getCell(4)?.toString() ?: "",
                    endUser = row.getCell(5)?.toString() ?: "",
                    location = row.getCell(6)?.toString() ?: "",
                    unitCost = try { row.getCell(7)?.numericCellValue ?: 0.0 } catch (e: Exception) { 0.0 },
                    fundSource = row.getCell(8)?.toString() ?: ""
                )
                
                if (asset.article.isNotBlank() || asset.propertyNo.isNotBlank()) {
                    assets.add(asset)
                }
            }
            workbook.close()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            inputStream?.close()
        }
        return assets
    }
}
