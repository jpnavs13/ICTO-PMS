package com.example.ictopms

import com.example.ictopms.data.repository.AssetRepository
import com.example.ictopms.util.OfflinePhotoSyncManager
import com.example.ictopms.util.QRParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineSupportTest {

    @Test
    fun formatOfflineAssetDocId_formatsCleanlyAndProducesUniqueIds() {
        val id1 = AssetRepository.formatOfflineAssetDocId(" icto ", 1_700_000_000_123L, 42)
        val id2 = AssetRepository.formatOfflineAssetDocId("cas", 1_700_000_000_124L, 43)

        assertTrue(id1.startsWith("ICTO-L"))
        assertTrue(id2.startsWith("CAS-L"))
        assertNotEquals(id1, id2)
        assertTrue(Regex("^ICTO-L[A-Z0-9]{6}$").matches(id1))
    }

    @Test
    fun qrParser_recognizesOfflineGeneratedPmsCodes() {
        val offlineId = AssetRepository.formatOfflineAssetDocId("ICTO", 1_700_000_000_123L, 123)

        val rawParsed = QRParser.parse(offlineId.lowercase())
        assertEquals(offlineId, rawParsed.extractedId)
        assertEquals("ICTO", rawParsed.office)

        val jsonParsed = QRParser.parse("""{"v":2,"id":"$offlineId","office":"ICTO"}""")
        assertEquals(offlineId, jsonParsed.extractedId)
        assertEquals("ICTO", jsonParsed.office)
    }

    @Test
    fun offlinePhotoSyncQueue_serializesAndDeserializesWithoutBlanksOrDuplicates() {
        val serialized = OfflinePhotoSyncManager.serializeQueue(setOf("rec1", " rec2 ", "", "rec1"))
        val deserialized = OfflinePhotoSyncManager.deserializeQueue(serialized)
        assertEquals(setOf("rec1", "rec2"), deserialized)
        assertTrue(OfflinePhotoSyncManager.deserializeQueue(" , , ").isEmpty())
    }
}
