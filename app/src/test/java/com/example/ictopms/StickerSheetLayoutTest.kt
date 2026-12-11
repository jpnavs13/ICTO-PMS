package com.example.ictopms

import com.example.ictopms.data.model.Asset
import com.example.ictopms.util.StickerGridPreset
import com.example.ictopms.util.StickerSheetLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StickerSheetLayoutTest {

    @Test
    fun pageCount_calculatesCorrectPagesAcrossPresets() {
        assertEquals(0, StickerSheetLayout.pageCount(0, StickerGridPreset.STANDARD_8))
        assertEquals(1, StickerSheetLayout.pageCount(1, StickerGridPreset.STANDARD_8))
        assertEquals(1, StickerSheetLayout.pageCount(5, StickerGridPreset.STANDARD_8))
        assertEquals(1, StickerSheetLayout.pageCount(8, StickerGridPreset.STANDARD_8))
        assertEquals(2, StickerSheetLayout.pageCount(9, StickerGridPreset.STANDARD_8))
        assertEquals(2, StickerSheetLayout.pageCount(16, StickerGridPreset.STANDARD_8))
        assertEquals(1, StickerSheetLayout.pageCount(6, StickerGridPreset.LARGE_6))
        assertEquals(2, StickerSheetLayout.pageCount(7, StickerGridPreset.LARGE_6))
        assertEquals(1, StickerSheetLayout.pageCount(10, StickerGridPreset.COMPACT_10))
    }

    @Test
    fun computeSlots_fiveUnitsOnStandard8_fitSingleA4PageWithoutOverlap() {
        val slots = StickerSheetLayout.computeSlots(5, StickerGridPreset.STANDARD_8)
        assertEquals(5, slots.size)
        assertTrue(slots.all { it.pageIndex == 0 })

        // Verify coordinates for row 0 (cols 0,1), row 1 (cols 0,1), row 2 (col 0)
        assertEquals(0, slots[0].row); assertEquals(0, slots[0].col)
        assertEquals(0, slots[1].row); assertEquals(1, slots[1].col)
        assertEquals(1, slots[2].row); assertEquals(0, slots[2].col)
        assertEquals(1, slots[3].row); assertEquals(1, slots[3].col)
        assertEquals(2, slots[4].row); assertEquals(0, slots[4].col)

        // All slots stay strictly inside A4 page bounds (595x842)
        slots.forEach { slot ->
            assertTrue(slot.left >= StickerSheetLayout.DEFAULT_MARGIN_PT - 0.01f)
            assertTrue(slot.top >= StickerSheetLayout.DEFAULT_MARGIN_PT - 0.01f)
            assertTrue(slot.left + slot.width <= StickerSheetLayout.A4_WIDTH_PT - StickerSheetLayout.DEFAULT_MARGIN_PT + 0.01f)
            assertTrue(slot.top + slot.height <= StickerSheetLayout.A4_HEIGHT_PT - StickerSheetLayout.DEFAULT_MARGIN_PT + 0.01f)
        }

        // Adjacent slots on same row/col do not overlap
        assertTrue(slots[0].left + slots[0].width < slots[1].left)
        assertTrue(slots[0].top + slots[0].height < slots[2].top)
    }

    @Test
    fun computeSlots_nineUnitsOnStandard8_paginatesToSecondPage() {
        val slots = StickerSheetLayout.computeSlots(9, StickerGridPreset.STANDARD_8)
        assertEquals(9, slots.size)
        assertEquals(8, slots.count { it.pageIndex == 0 })
        assertEquals(1, slots.count { it.pageIndex == 1 })
        assertEquals(0, slots[8].row)
        assertEquals(0, slots[8].col)
    }

    @Test
    fun computeSlots_zeroItems_returnsEmpty() {
        assertTrue(StickerSheetLayout.computeSlots(0, StickerGridPreset.STANDARD_8).isEmpty())
    }

    @Test
    fun filterAssetsByOfficeAndQuery_filtersByOfficeAndSearchText() {
        val assets = listOf(
            Asset(id = "ICTO-001", office = "ICTO", article = "Laptop", model = "Latitude 3420", location = "Server Room"),
            Asset(id = "ICTO-002", office = "ICTO", article = "Desktop", model = "OptiPlex 7090", location = "Helpdesk"),
            Asset(id = "CAS-001", office = "CAS", article = "Laptop", model = "ThinkPad", location = "Dean Office")
        )

        val ictoOnly = StickerSheetLayout.filterAssetsByOfficeAndQuery(assets, "ICTO", "")
        assertEquals(2, ictoOnly.size)

        val ictoLaptop = StickerSheetLayout.filterAssetsByOfficeAndQuery(assets, "ICTO", "latitude")
        assertEquals(1, ictoLaptop.size)
        assertEquals("ICTO-001", ictoLaptop.first().id)

        val allOfficesSearch = StickerSheetLayout.filterAssetsByOfficeAndQuery(assets, "All", "laptop")
        assertEquals(2, allOfficesSearch.size)
    }
}
