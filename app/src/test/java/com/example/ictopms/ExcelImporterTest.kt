package com.example.ictopms

import com.example.ictopms.util.ExcelImporter
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ExcelImporterTest {

    @Test
    fun parseExcelStream_preservesNumericSerialsWithoutDecimalSuffixAndMatchesHeaders() {
        val baos = ByteArrayOutputStream()
        XSSFWorkbook().use { wb ->
            val sheet = wb.createSheet("Assets")
            val header = sheet.createRow(0)
            header.createCell(0).setCellValue("Article")
            header.createCell(1).setCellValue("Brand")
            header.createCell(2).setCellValue("Model")
            header.createCell(3).setCellValue("Serial Number")
            header.createCell(4).setCellValue("Property No.")
            header.createCell(5).setCellValue("End User")
            header.createCell(6).setCellValue("Location")
            header.createCell(7).setCellValue("Unit Cost")
            header.createCell(8).setCellValue("Fund Source")

            val row1 = sheet.createRow(1)
            row1.createCell(0).setCellValue("LAPTOP")
            row1.createCell(1).setCellValue("Dell")
            row1.createCell(2).setCellValue("Latitude 3420")
            row1.createCell(3).setCellValue(123456.0)
            row1.createCell(4).setCellValue(98765.0)
            row1.createCell(5).setCellValue("Juan Dela Cruz")
            row1.createCell(6).setCellValue("ICTO Lab")
            row1.createCell(7).setCellValue(45500.50)
            row1.createCell(8).setCellValue("FUND 164")

            // Blank row should be ignored
            sheet.createRow(2)

            wb.write(baos)
        }

        val assets = ExcelImporter.parseExcelStream(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(1, assets.size)
        val asset = assets.first()
        assertEquals("LAPTOP", asset.article)
        assertEquals("123456", asset.serialNumber)
        assertEquals("98765", asset.propertyNo)
        assertEquals(45500.50, asset.unitCost, 0.001)
        assertEquals("FUND 164", asset.fundSource)
    }

    @Test
    fun parseExcelStream_detectsReorderedHeaderColumns() {
        val baos = ByteArrayOutputStream()
        XSSFWorkbook().use { wb ->
            val sheet = wb.createSheet("Fund101")
            val header = sheet.createRow(0)
            header.createCell(0).setCellValue("Property Number")
            header.createCell(1).setCellValue("Item Description")
            header.createCell(2).setCellValue("Unit Cost")

            val row1 = sheet.createRow(1)
            row1.createCell(0).setCellValue("PROP-2026-01")
            row1.createCell(1).setCellValue("DESKTOP PC")
            row1.createCell(2).setCellValue("35,000.00")

            wb.write(baos)
        }

        val assets = ExcelImporter.parseExcelStream(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(1, assets.size)
        assertEquals("PROP-2026-01", assets.first().propertyNo)
        assertEquals("DESKTOP PC", assets.first().article)
        assertEquals(35000.0, assets.first().unitCost, 0.001)
    }
}
