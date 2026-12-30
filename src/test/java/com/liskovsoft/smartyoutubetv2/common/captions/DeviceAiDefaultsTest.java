// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 GwenMaxineStacy
// See LICENSE and the limited section 7 permission in ADDITIONAL-PERMISSIONS.md.

package com.liskovsoft.smartyoutubetv2.common.captions;

import org.junit.Test;
import static org.junit.Assert.*;

public class DeviceAiDefaultsTest {
    private static final String CONFIG = "{\"base\":\"https://example.org/v1\",\"model\":\"test\",\"protocol\":\"chat\"}";

    @Test public void acceptsOnlyPublicFields() throws Exception {
        for (String protocol : new String[]{"chat", "responses", "claude", "gemini"}) {
            assertEquals(protocol, DeviceAiDefaults.parse(CONFIG.replace("chat", protocol)).getString("protocol"));
        }
        assertNull(DeviceAiDefaults.parse(null));
        assertNull(DeviceAiDefaults.parse(CONFIG.replace("}", ",\"key\":\"secret\"}")));
        assertNull(DeviceAiDefaults.parse(CONFIG.replace("}", ",\"headers\":{}}")));
        for (String invalid : new String[]{CONFIG.replace("chat", "other"), CONFIG.replace("https:", "http:"),
                CONFIG.replace("test", " "), CONFIG.replace("v1", "v1?token=secret")}) {
            try {
                DeviceAiDefaults.parse(invalid);
                fail("Invalid defaults accepted");
            } catch (IllegalArgumentException expected) {
                assertNotNull(expected);
            }
        }
    }

    @Test public void credentialsAndLocalOverridesStayBoundToTheirService() {
        assertTrue(DeviceAiDefaults.canImport(false, false, "", "{}"));
        assertTrue(DeviceAiDefaults.canImport(true, true, "", "{}"));
        assertFalse(DeviceAiDefaults.canImport(false, true, "", "{}"));
        assertFalse(DeviceAiDefaults.canImport(true, true, "private", "{}"));
        assertFalse(DeviceAiDefaults.canImport(false, false, "", "{\"X-Test\":\"value\"}"));
    }
}
