// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 GwenMaxineStacy
// See LICENSE and the limited section 7 permission in ADDITIONAL-PERMISSIONS.md.

package com.liskovsoft.smartyoutubetv2.common.captions;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import org.json.JSONObject;

final class DeviceAiDefaults {
    private static final String SETTING = "magpie_ai_config";

    static JSONObject parse(String value) throws Exception {
        if (value == null || value.length() > 4096) return null;
        JSONObject config = new JSONObject(value);
        if (config.length() != 3 || !config.has("base") || !config.has("model")
                || !(config.opt("protocol") instanceof String)) return null;
        return AiConfigProvider.parse(config.put("key", "").toString());
    }

    static JSONObject read(Context context) {
        try {
            return parse(Settings.Global.getString(context.getContentResolver(), SETTING));
        } catch (Exception unavailable) {
            return null;
        }
    }

    static boolean canImport(boolean inherited, boolean local, String key, String headers) {
        return (inherited || !local) && key.isEmpty() && "{}".equals(headers);
    }

    static void load(Context context, SharedPreferences prefs) {
        boolean inherited = prefs.getBoolean("deviceAiDefaults", false);
        if (!canImport(inherited, prefs.contains("base") || prefs.contains("model") || prefs.contains("protocol"),
                prefs.getString("key", ""), prefs.getString("aiHeaders", "{}"))) return;
        JSONObject config = read(context);
        if (config == null) {
            if (inherited) prefs.edit().remove("base").remove("model").remove("protocol")
                    .remove("deviceAiDefaults").apply();
            return;
        }
        prefs.edit().putString("base", config.optString("base").trim())
                .putString("model", config.optString("model").trim())
                .putString("protocol", config.optString("protocol"))
                .putBoolean("deviceAiDefaults", true).apply();
    }
}
