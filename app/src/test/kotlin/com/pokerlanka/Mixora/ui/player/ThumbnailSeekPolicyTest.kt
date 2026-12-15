/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.player

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailSeekPolicyTest {

    @Test
    fun `thumbnailTapZoneOf splits width into back, center, and forward thirds`() {
        assertEquals(ThumbnailTapZone.BACK, thumbnailTapZoneOf(x = 100f, width = 900f))
        assertEquals(ThumbnailTapZone.CENTER, thumbnailTapZoneOf(x = 450f, width = 900f))
        assertEquals(ThumbnailTapZone.FORWARD, thumbnailTapZoneOf(x = 800f, width = 900f))
    }

    @Test
    fun `thumbnailTapZoneOf treats unmeasured width as center`() {
        assertEquals(ThumbnailTapZone.CENTER, thumbnailTapZoneOf(x = 10f, width = 0f))
        assertEquals(ThumbnailTapZone.CENTER, thumbnailTapZoneOf(x = 10f, width = -100f))
    }

    @Test
    fun `resolveSeekTap requires double tap to start seeking and continues on single taps while active`() {
        assertEquals(
            SeekTapOutcome.NONE,
            resolveSeekTap(
                zone = ThumbnailTapZone.BACK,
                pendingZone = null,
                isSeekBackActive = false,
                isSeekForwardActive = false,
            ),
        )
        assertEquals(
            SeekTapOutcome.SEEK_BACK,
            resolveSeekTap(
                zone = ThumbnailTapZone.BACK,
                pendingZone = ThumbnailTapZone.BACK,
                isSeekBackActive = false,
                isSeekForwardActive = false,
            ),
        )
        assertEquals(
            SeekTapOutcome.SEEK_BACK,
            resolveSeekTap(
                zone = ThumbnailTapZone.BACK,
                pendingZone = null,
                isSeekBackActive = true,
                isSeekForwardActive = false,
            ),
        )
    }

    @Test
    fun `resolveSeekTap does not trigger seek when tapping opposite sides back to back`() {
        assertEquals(
            SeekTapOutcome.NONE,
            resolveSeekTap(
                zone = ThumbnailTapZone.FORWARD,
                pendingZone = ThumbnailTapZone.BACK,
                isSeekBackActive = false,
                isSeekForwardActive = false,
            ),
        )
        assertEquals(
            SeekTapOutcome.NONE,
            resolveSeekTap(
                zone = ThumbnailTapZone.FORWARD,
                pendingZone = null,
                isSeekBackActive = true,
                isSeekForwardActive = false,
            ),
        )
    }

    @Test
    fun `resolveSeekTap center always toggles play pause`() {
        assertEquals(
            SeekTapOutcome.TOGGLE_PLAY_PAUSE,
            resolveSeekTap(
                zone = ThumbnailTapZone.CENTER,
                pendingZone = ThumbnailTapZone.BACK,
                isSeekBackActive = true,
                isSeekForwardActive = false,
            ),
        )
    }

    @Test
    fun `computeSeekTargetMs accumulates across rapid continued taps`() {
        val first =
            computeSeekTargetMs(
                currentPositionMs = 20_000L,
                pendingTargetMs = null,
                durationMs = 120_000L,
                deltaMs = DOUBLE_TAP_SEEK_STEP_MS,
                continuing = false,
            )
        assertEquals(25_000L, first)

        // Even if player.currentPosition hasn't updated yet, the next tap builds on pendingTargetMs.
        val second =
            computeSeekTargetMs(
                currentPositionMs = 20_000L,
                pendingTargetMs = first,
                durationMs = 120_000L,
                deltaMs = DOUBLE_TAP_SEEK_STEP_MS,
                continuing = true,
            )
        assertEquals(30_000L, second)
    }

    @Test
    fun `computeSeekTargetMs clamps to zero and duration and ignores unset duration`() {
        assertEquals(
            0L,
            computeSeekTargetMs(
                currentPositionMs = 2_000L,
                pendingTargetMs = null,
                durationMs = 60_000L,
                deltaMs = -DOUBLE_TAP_SEEK_STEP_MS,
                continuing = false,
            ),
        )
        assertEquals(
            60_000L,
            computeSeekTargetMs(
                currentPositionMs = 58_000L,
                pendingTargetMs = null,
                durationMs = 60_000L,
                deltaMs = DOUBLE_TAP_SEEK_STEP_MS,
                continuing = false,
            ),
        )
        assertEquals(
            15_000L,
            computeSeekTargetMs(
                currentPositionMs = 10_000L,
                pendingTargetMs = null,
                durationMs = C.TIME_UNSET,
                deltaMs = DOUBLE_TAP_SEEK_STEP_MS,
                continuing = false,
            ),
        )
    }
}
