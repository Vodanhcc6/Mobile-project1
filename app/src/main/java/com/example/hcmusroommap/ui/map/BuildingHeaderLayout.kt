package com.example.hcmusroommap.ui.map

/** Reusable header measurements, all in screen pixels. */
class BuildingHeaderLayout {
    var shortName = false; private set
    var nameSize = 0f; private set
    var badgeAbove = false; private set
    var badgeHeight = 0f; private set
    var badgeTextSize = 0f; private set
    var badgeWidth = 0f; private set

    fun compute(boxWidth: Float, headerHeight: Float, nameWidth11: Float, shortWidth11: Float,
        badgeTextWidth10: Float, density: Float) {
        val inset = 3f * density
        val baseNameSize = 11f * density
        val maxSize = minOf(baseNameSize, 0.8f * headerHeight)
        val avail = maxOf(1f, boxWidth - 2f * inset)
        val fullFit = minOf(maxSize, baseNameSize * avail / nameWidth11)
        val shortFit = minOf(maxSize, baseNameSize * avail / shortWidth11)
        shortName = fullFit < 8f * density && shortFit > fullFit
        nameSize = if (shortName) shortFit else fullFit
        val chosenWidth11 = if (shortName) shortWidth11 else nameWidth11

        val baseBadgeHeight = 14f * density
        badgeHeight = minOf(baseBadgeHeight, 0.9f * headerHeight)
        badgeTextSize = 10f * density * badgeHeight / baseBadgeHeight
        badgeWidth = (badgeTextWidth10 + 10f * density) * badgeHeight / baseBadgeHeight
        val drawnName = chosenWidth11 * nameSize / baseNameSize
        badgeAbove = drawnName + badgeWidth + 3f * inset > boxWidth
        if (badgeAbove) {
            badgeHeight = minOf(12f * density, 0.77f * headerHeight)
            badgeTextSize = 10f * density * badgeHeight / baseBadgeHeight
            badgeWidth = (badgeTextWidth10 + 10f * density) * badgeHeight / baseBadgeHeight
        }
    }
}
