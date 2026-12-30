// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 GwenMaxineStacy
// See LICENSE and the limited section 7 permission in ADDITIONAL-PERMISSIONS.md.

package com.liskovsoft.smartyoutubetv2.common.captions;

import org.junit.Test;
import static org.junit.Assert.*;

public class VideoQualityTest {
    @Test public void ceilingWorksInBothOrientations() {
        assertEquals(3840, VideoQuality.side(2160));
        assertEquals(1440, VideoQuality.screenLimit(1600, 2560));
        assertEquals(1080, VideoQuality.screenLimit(2400, 1080));
        assertEquals(-1, VideoQuality.score(3840, 2880, 3840, 2, 60, 1));
        assertEquals(-1, VideoQuality.score(7680, 4320, 3840, 3, 60, 90000000));
        assertEquals(-1, VideoQuality.score(4320, 7680, 3840, 3, 60, 90000000));
        assertTrue(VideoQuality.score(2160, 3840, 3840, 0, 30, 1) > 0);
        assertEquals(-1, VideoQuality.score(3840, 2160, 3840, -1, 60, 1));
    }

    @Test public void resolutionThenRangeThenFramesThenBitrate() {
        long uhd = VideoQuality.score(3840, 2160, 3840, 0, 24, 1);
        assertTrue(uhd > VideoQuality.score(1920, 1080, 3840, 3, 60, 50000000));
        long hdr = VideoQuality.score(3840, 2160, 3840, 2, 24, 1);
        assertTrue(hdr > VideoQuality.score(3840, 2160, 3840, 0, 60, 50000000));
        assertTrue(VideoQuality.score(3840, 2160, 3840, 2, 60, 1) > hdr);
        assertTrue(VideoQuality.score(3840, 2160, 3840, 2, 24, 2) > hdr);
    }
}
