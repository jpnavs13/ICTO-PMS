package com.example.ictopms.util

import com.example.ictopms.data.model.Asset

enum class StickerGridPreset(
    val label: String,
    val columns: Int,
    val rows: Int
) {
    LARGE_6("6 per A4 (2×3)", 2, 3),
    STANDARD_8("8 per A4 (2×4)", 2, 4),
    COMPACT_10("10 per A4 (2×5)", 2, 5);

    val perPage: Int get() = columns * rows
}

data class StickerSlot(
    val pageIndex: Int,
    val row: Int,
    val col: Int,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

object StickerSheetLayout {
    const val A4_WIDTH_PT = 595f
    const val A4_HEIGHT_PT = 842f
    const val DEFAULT_MARGIN_PT = 24f
    const val DEFAULT_GAP_PT = 10f

    fun pageCount(itemCount: Int, preset: StickerGridPreset): Int {
        if (itemCount <= 0) return 0
        return (itemCount + preset.perPage - 1) / preset.perPage
    }

    fun computeSlots(
        itemCount: Int,
        preset: StickerGridPreset,
        pageWidth: Float = A4_WIDTH_PT,
        pageHeight: Float = A4_HEIGHT_PT,
        margin: Float = DEFAULT_MARGIN_PT,
        gap: Float = DEFAULT_GAP_PT
    ): List<StickerSlot> {
        if (itemCount <= 0) return emptyList()
        val cols = preset.columns
        val rows = preset.rows
        val perPage = preset.perPage
        val slotWidth = (pageWidth - 2f * margin - (cols - 1) * gap) / cols
        val slotHeight = (pageHeight - 2f * margin - (rows - 1) * gap) / rows

        return List(itemCount) { index ->
            val pageIndex = index / perPage
            val posInPage = index % perPage
            val row = posInPage / cols
            val col = posInPage % cols
            val left = margin + col * (slotWidth + gap)
            val top = margin + row * (slotHeight + gap)
            StickerSlot(
                pageIndex = pageIndex,
                row = row,
                col = col,
                left = left,
                top = top,
                width = slotWidth,
                height = slotHeight
            )
        }
    }

    fun filterAssetsByOfficeAndQuery(
        assets: List<Asset>,
        officeFilter: String?,
        query: String
    ): List<Asset> {
        val normalizedOffice = officeFilter?.trim()?.takeIf { it.isNotEmpty() && !it.equals("All", ignoreCase = true) }
        val q = query.trim()

        return assets.filter { asset ->
            val officeMatches = normalizedOffice == null ||
                asset.office.equals(normalizedOffice, ignoreCase = true)
            val queryMatches = q.isEmpty() ||
                asset.pmsCode.contains(q, ignoreCase = true) ||
                asset.article.contains(q, ignoreCase = true) ||
                asset.equipmentType.contains(q, ignoreCase = true) ||
                asset.model.contains(q, ignoreCase = true) ||
                asset.serialNumber.contains(q, ignoreCase = true) ||
                asset.endUser.contains(q, ignoreCase = true) ||
                asset.location.contains(q, ignoreCase = true)
            officeMatches && queryMatches
        }
    }
}
