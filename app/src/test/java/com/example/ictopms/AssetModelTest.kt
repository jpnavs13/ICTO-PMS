package com.example.ictopms

import com.example.ictopms.data.model.Asset
import com.example.ictopms.data.model.AssetStatus
import com.example.ictopms.data.model.DeviceLock
import com.example.ictopms.viewmodel.AssetListUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetModelTest {

    @Test
    fun computedStatus_returnsRawStatusWhenNextPmDueIsZero() {
        val asset = Asset(id = "001", office = "ICTO", nextPmDue = 0L, status = "ok")
        assertEquals("ok", asset.computedStatus)
    }

    @Test
    fun computedStatus_returnsOverdueWhenNextPmDueInPast() {
        val now = System.currentTimeMillis()
        val asset = Asset(id = "001", nextPmDue = now - 60_000L, status = "ok")
        assertEquals(AssetStatus.OVERDUE.label, asset.computedStatus)
    }

    @Test
    fun computedStatus_returnsDueSoonWithinSevenDays() {
        val now = System.currentTimeMillis()
        val threeDaysFromNow = now + (3L * 24 * 60 * 60 * 1000)
        val asset = Asset(id = "001", nextPmDue = threeDaysFromNow, status = "ok")
        assertEquals(AssetStatus.DUE_SOON.label, asset.computedStatus)
    }

    @Test
    fun computedStatus_returnsOkBeyondSevenDays() {
        val now = System.currentTimeMillis()
        val thirtyDaysFromNow = now + (30L * 24 * 60 * 60 * 1000)
        val asset = Asset(id = "001", nextPmDue = thirtyDaysFromNow, status = "ok")
        assertEquals(AssetStatus.OK.label, asset.computedStatus)
    }

    @Test
    fun pmsCode_formatsOfficeAndPaddedId() {
        val asset = Asset(id = "7", office = "CAS")
        assertEquals("CAS-007", asset.pmsCode)
    }

    @Test
    fun deviceLock_expiryAndOwnershipChecks() {
        val now = 10_000_000L
        val activeLock = DeviceLock(uid = "tech-1", name = "Tech One", lockedAt = now - 60_000L)
        val expiredLock = DeviceLock(uid = "tech-1", name = "Tech One", lockedAt = now - DeviceLock.LOCK_TIMEOUT_MILLIS)

        assertFalse(activeLock.isExpired(now))
        assertTrue(expiredLock.isExpired(now))

        val assetWithActiveLock = Asset(id = "001", deviceLock = activeLock)
        assertFalse(assetWithActiveLock.isLockedByOther("tech-1", now))
        assertTrue(assetWithActiveLock.isLockedByOther("tech-2", now))

        val assetWithExpiredLock = Asset(id = "001", deviceLock = expiredLock)
        assertFalse(assetWithExpiredLock.isLockedByOther("tech-2", now))
    }

    @Test
    fun assetListUiState_filtersAndCountsCorrectly() {
        val now = System.currentTimeMillis()
        val assets = listOf(
            Asset(id = "001", office = "ICTO", model = "Latitude 3420", serialNumber = "SN1", nextPmDue = now - 1000L),
            Asset(id = "002", office = "CAS", model = "Optiplex", serialNumber = "SN2", nextPmDue = now + 86_400_000L),
            Asset(id = "003", office = "ICTO", model = "ThinkPad", serialNumber = "SN3", nextPmDue = now + 30L * 86_400_000L)
        )
        val state = AssetListUiState(assets = assets, searchQuery = "latitude")
        assertEquals(1, state.filteredAssets.size)
        assertEquals("001", state.filteredAssets.first().id)
        assertEquals(1, state.overdueCount)
        assertEquals(1, state.dueSoonCount)
    }
}
