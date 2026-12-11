package com.example.ictopms

import com.example.ictopms.data.model.Asset
import com.example.ictopms.data.model.PMRecord
import com.example.ictopms.util.BackupManager
import com.example.ictopms.util.PrinterService
import com.example.ictopms.util.SignatureCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndUtilsTest {

    @Test
    fun signatureCodec_base64RoundTrip() {
        val sample = byteArrayOf(1, 2, 3, 4, 42, -120, 127)
        val encoded = SignatureCodec.encodeBytes(sample)
        val decoded = SignatureCodec.decodeBytes(encoded)
        assertArrayEquals(sample, decoded)
    }

    @Test
    fun printerService_validatesIpv4Addresses() {
        assertTrue(PrinterService.isValidIpv4("192.168.1.100"))
        assertTrue(PrinterService.isValidIpv4(" 10.0.0.1 "))
        assertFalse(PrinterService.isValidIpv4("256.1.1.1"))
        assertFalse(PrinterService.isValidIpv4("192.168.1"))
        assertFalse(PrinterService.isValidIpv4("printer.local"))
    }

    @Test
    fun printerService_buildQrCommandsContainsPayloadAndEscPosHeader() {
        val payload = """{"v":2,"id":"ICTO-001","office":"ICTO"}"""
        val bytes = PrinterService.buildQrCommands(payload)
        assertTrue(bytes.size > payload.length)
        // Starts with GS ( k (0x1D, 0x28, 0x6B)
        assertEquals(0x1D.toByte(), bytes[0])
        assertEquals(0x28.toByte(), bytes[1])
        assertEquals(0x6B.toByte(), bytes[2])
        assertTrue(String(bytes, Charsets.UTF_8).contains("ICTO-001"))
    }

    @Test
    fun backupManager_csvEscapesCommasAndQuotes() {
        val asset = Asset(
            id = "ICTO-001",
            office = "ICTO",
            article = "Laptop, 14\" Pro",
            model = "Latitude 3420",
            unitCost = 45000.0
        )
        val csv = BackupManager.exportAssetsToCsv(listOf(asset))
        assertTrue(csv.contains("\"Laptop, 14\"\" Pro\""))
        assertTrue(csv.startsWith("id,pms_code,office,"))
    }

    @Test
    fun backupManager_jsonExportAndRestoreRoundTrip() {
        val assets = listOf(
            Asset(
                id = "ICTO-001",
                office = "ICTO",
                article = "Laptop",
                brand = "Dell",
                model = "Latitude \"3420\"",
                serialNumber = "SN123",
                propertyNo = "PROP-01",
                unitCost = 42000.5
            )
        )
        val records = listOf(
            PMRecord(id = "r1", assetId = "ICTO-001", pmCode = "ICTO-001-20261211-01", status = "completed")
        )
        val json = BackupManager.exportBackupJson(assets, records)
        val restored = BackupManager.parseAssetsFromBackupJson(json)
        assertEquals(1, restored.size)
        assertEquals("ICTO-001", restored.first().id)
        assertEquals("Latitude \"3420\"", restored.first().model)
        assertEquals(42000.5, restored.first().unitCost, 0.001)
    }
}
