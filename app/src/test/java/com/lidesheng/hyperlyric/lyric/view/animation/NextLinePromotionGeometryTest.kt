// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view.animation

import org.junit.Assert.assertEquals
import org.junit.Test

class NextLinePromotionGeometryTest {

    @Test
    fun leftAlignedPinsLeftEdgeAndPushesMainBySameDistance() {
        val geometry = LyricSwitchAnimator.resolveNextLinePromotionGeometry(
            mainLeft = 0,
            mainTop = 10,
            mainAvailableWidth = 300f,
            mainTextSize = 20f,
            mainBaselineInView = 24f,
            currentMainTextWidth = 140f,
            currentMainTextStartX = 0f,
            currentMainAlignRight = false,
            currentMainAlignCenter = false,
            targetMainTextWidth = 125f,
            targetMainTextStartX = 0f,
            targetMainAlignRight = false,
            targetMainAlignCenter = false,
            secondaryLeft = 0,
            secondaryTop = 58,
            secondaryTextSize = 16f,
            secondaryBaselineInView = 16f,
            secondaryTextWidth = 100f,
            secondaryTextStartX = 0f
        )

        assertEquals(1.25f, geometry.targetScale, 0.001f)
        assertEquals(0.85f, geometry.mainExitScale, 0.001f)
        assertEquals(0f, geometry.mainPivotX, 0.001f)
        assertEquals(0f, geometry.pivotX, 0.001f)
        assertEquals(0f, geometry.targetTranslationX, 0.001f)
        // main baseline = 10 + 24 = 34; scaled secondary baseline = 58 + 16 * 1.25 = 78 -> delta = -44
        assertEquals(-44f, geometry.targetTranslationY, 0.001f)
        assertEquals(geometry.targetTranslationY, geometry.mainTargetTranslationY, 0.001f)
        assertEquals(44f, geometry.incomingStartOffsetY, 0.001f)
    }

    @Test
    fun centerAlignedPinsHorizontalCenterForBothRows() {
        val geometry = LyricSwitchAnimator.resolveNextLinePromotionGeometry(
            mainLeft = 0,
            mainTop = 10,
            mainAvailableWidth = 300f,
            mainTextSize = 20f,
            mainBaselineInView = 20f,
            currentMainTextWidth = 160f,
            currentMainTextStartX = 70f,
            currentMainAlignRight = false,
            currentMainAlignCenter = true,
            targetMainTextWidth = 125f,
            targetMainTextStartX = 87.5f,
            targetMainAlignRight = false,
            targetMainAlignCenter = true,
            secondaryLeft = 0,
            secondaryTop = 50,
            secondaryTextSize = 16f,
            secondaryBaselineInView = 16f,
            secondaryTextWidth = 100f,
            secondaryTextStartX = 100f
        )

        assertEquals(150f, geometry.mainPivotX, 0.001f)
        assertEquals(150f, geometry.pivotX, 0.001f)
        assertEquals(0f, geometry.targetTranslationX, 0.001f)
        assertEquals(-40f, geometry.targetTranslationY, 0.001f)
        assertEquals(-40f, geometry.mainTargetTranslationY, 0.001f)
    }

    @Test
    fun rightAlignedPinsRightEdgeForBothRows() {
        val geometry = LyricSwitchAnimator.resolveNextLinePromotionGeometry(
            mainLeft = 0,
            mainTop = 10,
            mainAvailableWidth = 300f,
            mainTextSize = 20f,
            mainBaselineInView = 20f,
            currentMainTextWidth = 180f,
            currentMainTextStartX = 120f,
            currentMainAlignRight = true,
            currentMainAlignCenter = false,
            targetMainTextWidth = 125f,
            targetMainTextStartX = 175f,
            targetMainAlignRight = true,
            targetMainAlignCenter = false,
            secondaryLeft = 0,
            secondaryTop = 50,
            secondaryTextSize = 16f,
            secondaryBaselineInView = 16f,
            secondaryTextWidth = 100f,
            secondaryTextStartX = 200f
        )

        assertEquals(300f, geometry.mainPivotX, 0.001f)
        assertEquals(300f, geometry.pivotX, 0.001f)
        assertEquals(0f, geometry.targetTranslationX, 0.001f)
    }

    @Test
    fun overflowingMainFallsBackToLeftEdgeAnchor() {
        val geometry = LyricSwitchAnimator.resolveNextLinePromotionGeometry(
            mainLeft = 0,
            mainTop = 10,
            mainAvailableWidth = 300f,
            mainTextSize = 20f,
            mainBaselineInView = 20f,
            currentMainTextWidth = 340f,
            currentMainTextStartX = 0f,
            currentMainAlignRight = false,
            currentMainAlignCenter = true,
            targetMainTextWidth = 320f,
            targetMainTextStartX = 0f,
            targetMainAlignRight = false,
            targetMainAlignCenter = true,
            secondaryLeft = 0,
            secondaryTop = 50,
            secondaryTextSize = 16f,
            secondaryBaselineInView = 16f,
            secondaryTextWidth = 256f,
            secondaryTextStartX = 22f
        )

        assertEquals(0f, geometry.mainPivotX, 0.001f)
        assertEquals(22f, geometry.pivotX, 0.001f)
        assertEquals(-22f, geometry.targetTranslationX, 0.001f)
    }
}
