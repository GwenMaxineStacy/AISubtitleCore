// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 GwenMaxineStacy
// See LICENSE and the limited section 7 permission in ADDITIONAL-PERMISSIONS.md.

package com.liskovsoft.smartyoutubetv2.common.captions;

import android.content.Context;
import android.os.Build;
import android.view.Display;
import android.view.WindowManager;
import java.util.Locale;

public final class RangePolicy {
    public static final int SDR = 0, VISION = 1, PQ = 2, HLG = 3, UNKNOWN_HDR = 5;

    private RangePolicy() {}

    public static int display(Context context) {
        if (Build.VERSION.SDK_INT < 24) return 0;
        try {
            WindowManager manager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            Display display = manager.getDefaultDisplay();
            return mask(display.getHdrCapabilities().getSupportedHdrTypes());
        } catch (RuntimeException unavailable) {
            return 0;
        }
    }

    static int mask(int... types) {
        int result = 0;
        for (int type : types) {
            if (type >= 1 && type <= 4) result |= 1 << (type == 4 ? PQ : type);
        }
        return result;
    }

    public static boolean vision(String mime, String codec) {
        if ("video/dolby-vision".equalsIgnoreCase(mime)) return true;
        if (codec == null || codec.length() < 4) return false;
        String prefix = codec.substring(0, 4).toLowerCase(Locale.ROOT);
        return (codec.length() == 4 || codec.charAt(4) == '.') &&
                ("dvhe".equals(prefix) || "dvh1".equals(prefix) || "dvav".equals(prefix) || "dva1".equals(prefix));
    }

    public static int detect(String mime, String codec, String id, int transfer) {
        if (vision(mime, codec)) return VISION;
        if (transfer == 6) return PQ;
        if (transfer == 7) return HLG;
        if (transfer > 0) return SDR;
        if (codec != null) {
            if (codec.startsWith("vp09.") || codec.startsWith("av01.")) {
                String[] fields = codec.split("[.]");
                int index = codec.startsWith("av01.") ? 7 : 6;
                if (fields.length > index) {
                    if ("16".equals(fields[index])) return PQ;
                    if ("18".equals(fields[index])) return HLG;
                    if (!"02".equals(fields[index])) return SDR;
                }
            }
            if ("vp9.2".equals(codec) || codec.endsWith(".hdr")) return UNKNOWN_HDR;
        }
        if (id != null && id.length() == 3 && id.matches("33[0-7]|69[4-9]|70[01]")) return UNKNOWN_HDR;
        return SDR;
    }

    public static int rank(int range, int mask) {
        if (range == SDR) return 0;
        if (range == UNKNOWN_HDR) return (mask & ((1 << PQ) | (1 << HLG))) != 0 ? 1 : -1;
        if ((mask & (1 << range)) == 0) return -1;
        return range == VISION ? 3 : 2;
    }

    public static String label(int range) {
        switch (range) {
            case VISION: return "Dolby Vision";
            case PQ: return "HDR (PQ)";
            case HLG: return "HDR (HLG)";
            case UNKNOWN_HDR: return "HDR";
            default: return "";
        }
    }
}
