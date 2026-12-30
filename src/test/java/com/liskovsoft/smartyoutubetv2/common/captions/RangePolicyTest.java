// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 GwenMaxineStacy
// See LICENSE and the limited section 7 permission in ADDITIONAL-PERMISSIONS.md.

package com.liskovsoft.smartyoutubetv2.common.captions;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.liskovsoft.smartyoutubetv2.common.captions.RangePolicy.*;

public class RangePolicyTest {
    @Test public void usesMetadataOverContainerHints() {
        assertEquals(SDR, detect(null, "vp9.2", "337", 3));
        assertEquals(HLG, detect(null, "hvc1", null, 7));
        assertEquals(PQ, detect(null, "av01.0.12M.10.0.110.09.16.09.0", null, -1));
        assertEquals(HLG, detect(null, "vp09.02.51.10.01.09.18.09.01", null, -1));
        assertEquals(SDR, detect(null, "av01.0.12M.10", null, -1));
        assertEquals(UNKNOWN_HDR, detect(null, null, "337", -1));
        assertEquals(VISION, detect("video/dolby-vision", null, null, 6));
        assertEquals(VISION, detect(null, "dvhe.05.06", null, -1));
    }

    @Test public void checksTheSpecificDisplayType() {
        assertEquals(-1, rank(VISION, mask(2,3,4)));
        assertEquals(-1, rank(HLG, mask(2)));
        assertEquals(-1, rank(PQ, mask(3)));
        assertEquals(-1, rank(UNKNOWN_HDR, mask()));
        assertTrue(rank(PQ, mask(4)) > 0);
        for (int display : new int[]{mask(1,2,3), mask(2,1,3)}) {
            assertTrue(rank(VISION, display) > rank(PQ, display));
            assertTrue(rank(HLG, display) > rank(SDR, display));
        }
    }
}
