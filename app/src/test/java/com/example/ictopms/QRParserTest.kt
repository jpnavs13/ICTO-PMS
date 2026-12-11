package com.example.ictopms

import com.example.ictopms.util.QRParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QRParserTest {

    @Test
    fun parse_appJsonV2_extractsOfficeAndPmsCode() {
        val info = QRParser.parse("""{"v":2,"id":"ICTO-001","office":"ICTO"}""")
        assertEquals("ICTO-001", info.extractedId)
        assertEquals("ICTO", info.office)
    }

    @Test
    fun parse_jsonMissingId_returnsNullExtractedId() {
        val info = QRParser.parse("""{"v":2,"office":"ICTO"}""")
        assertNull(info.extractedId)
        assertEquals("ICTO", info.office)
    }

    @Test
    fun parse_pmsCodePattern_preservesOfficePrefixAcrossOffices() {
        val icto = QRParser.parse("ICTO-001")
        val cas = QRParser.parse("cas-001")
        assertEquals("ICTO-001", icto.extractedId)
        assertEquals("ICTO", icto.office)
        assertEquals("CAS-001", cas.extractedId)
        assertEquals("CAS", cas.office)
    }

    @Test
    fun parse_legacyMultiLineSticker_extractsSupplyFields() {
        val sticker = """
            Article: LAPTOP
            Inventory No.: MAIN-2025-1040503000-00235
            Serial Number: SN-DELL-9988
            Brand: Dell
            Model: Latitude 3420
            CPU: Intel i5-1135G7
            Issued To: Juan Dela Cruz
        """.trimIndent()
        val info = QRParser.parse(sticker)
        assertEquals("LAPTOP", info.article)
        assertEquals("MAIN-2025-1040503000-00235", info.extractedPropertyNo)
        assertEquals("SN-DELL-9988", info.serialNumber)
        assertEquals("Dell", info.brand)
        assertEquals("Latitude 3420", info.model)
        assertEquals("Intel i5-1135G7", info.cpu)
        assertEquals("Juan Dela Cruz", info.issuedTo)
    }

    @Test
    fun parse_plainPropertyNumber_fallsBackToPropertyAndSerial() {
        val info = QRParser.parse("MAIN-2025-00235")
        assertNull(info.extractedId)
        assertEquals("MAIN-2025-00235", info.extractedPropertyNo)
        assertEquals("MAIN-2025-00235", info.serialNumber)
    }
}
