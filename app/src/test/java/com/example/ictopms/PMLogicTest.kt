package com.example.ictopms

import com.example.ictopms.data.model.Asset
import com.example.ictopms.data.model.AuditLog
import com.example.ictopms.data.model.PMRecord
import com.example.ictopms.data.model.PMTask
import com.example.ictopms.data.repository.AssetRepository
import com.example.ictopms.data.repository.PMRepository
import com.example.ictopms.viewmodel.PMUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PMLogicTest {

    @Test
    fun formatAssetDocId_padsAndNormalizesOffice() {
        assertEquals("ICTO-001", AssetRepository.formatAssetDocId("icto", 1))
        assertEquals("CAS-042", AssetRepository.formatAssetDocId(" cas ", 42))
        assertEquals("ICTO-1000", AssetRepository.formatAssetDocId("", 1000))
    }

    @Test
    fun pmsCode_handlesAlreadyPrefixedDocIdsWithoutDoublePrefix() {
        val prefixed = Asset(id = "ICTO-1000", office = "ICTO")
        val legacyNumeric = Asset(id = "5", office = "CAS")
        assertEquals("ICTO-1000", prefixed.pmsCode)
        assertEquals("CAS-005", legacyNumeric.pmsCode)
    }

    @Test
    fun generatePmCode_formatsWithFullPmsCodeDateAndSequence() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 11, 10, 30, 0)
        }
        val code = AssetRepository.generatePmCode("ICTO-001", 2, cal.timeInMillis)
        assertEquals("ICTO-001-20261211-02", code)
    }

    @Test
    fun calculateNextPmDate_addsExactlyThreeMonths() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 15, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val next = AssetRepository.calculateNextPmDate(cal.timeInMillis)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        assertEquals("2026-04-15", fmt.format(Date(next)))
    }

    @Test
    fun countRecordsOnSameDay_countsOnlyMatchingDate() {
        val day1 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 11, 9, 0, 0) }.timeInMillis
        val day1Later = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 11, 16, 45, 0) }.timeInMillis
        val day2 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 9, 0, 0) }.timeInMillis

        val records = listOf(
            PMRecord(id = "1", date = day1),
            PMRecord(id = "2", date = day1Later),
            PMRecord(id = "3", date = day2)
        )
        assertEquals(2, PMRepository.countRecordsOnSameDay(records, day1))
    }

    @Test
    fun categoryHeaderVisibility_isOrderIndependentForIndex() {
        val tasks = listOf(
            PMTask("System Boot", "With Power"),
            PMTask("System Boot", "With Display"),
            PMTask("Hardware", "RAM")
        )
        val showHeader = { i: Int -> i == 0 || tasks[i - 1].category != tasks[i].category }
        assertTrue(showHeader(0))
        assertFalse(showHeader(1))
        assertTrue(showHeader(2))
    }

    @Test
    fun auditLog_andPMUiState_preserveExpectedFields() {
        val log = AuditLog(
            id = "log1",
            userId = "u1",
            userName = "Admin",
            action = "complete",
            entityType = "pm_record",
            entityId = "rec1"
        )
        assertEquals("complete", log.action)
        assertEquals("pm_record", log.entityType)

        val state = PMUiState(history = listOf(PMRecord(id = "r1")))
        val updated = state.copy(isLoading = false)
        assertEquals(1, updated.history.size)
    }
}
