// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 GwenMaxineStacy
// See LICENSE and the limited section 7 permission in ADDITIONAL-PERMISSIONS.md.

package com.liskovsoft.smartyoutubetv2.common.captions;

import android.content.Context;
import android.graphics.Point;
import android.os.Build;
import android.view.Display;
import android.view.WindowManager;

public final class VideoQuality {
    public static final int[] OPTIONS = {0, 360, 480, 720, 1080, 1440, 2160, 4320, -1};
    private static final String KEY = "autoVideoLimit";

    private VideoQuality() {}

    public static String label(int value) {
        switch (value) {
            case 0: return "跟随屏幕";
            case -1: return "不限制";
            case 2160: return "4K (2160p)";
            case 4320: return "8K (4320p)";
            default: return value + "p";
        }
    }

    public static int setting() {
        return CaptionSettings.prefs == null ? 2160 : CaptionSettings.prefs.getInt(KEY, 2160);
    }

    public static void save(int value) {
        CaptionSettings.prefs.edit().putInt(KEY, value).apply();
    }

    public static int limit(Context context) {
        int value = setting();
        if (value != 0) return value;
        WindowManager manager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if (manager == null) return 2160;
        Display display = manager.getDefaultDisplay();
        if (Build.VERSION.SDK_INT >= 23) {
            Display.Mode mode = display.getMode();
            return screenLimit(mode.getPhysicalWidth(), mode.getPhysicalHeight());
        }
        Point size = new Point();
        if (Build.VERSION.SDK_INT >= 17) display.getRealSize(size);
        else display.getSize(size);
        return screenLimit(size.x, size.y);
    }

    static int screenLimit(int width, int height) {
        return Math.min(Math.min(width, height), Math.max(width, height) * 9 / 16);
    }

    public static int side(int limit) {
        return limit <= 0 ? Integer.MAX_VALUE : (limit * 16 + 8) / 9;
    }

    public static long score(int width, int height, int maxSide, int range, float fps, int bitrate) {
        int size = Math.max(width, height);
        if (range < 0 || size > maxSide || size <= 0 || size > 65535 ||
                Math.min(width, height) > (long) maxSide * 9 / 16) return -1;
        long resolution = (long) size << 44;
        long dynamicRange = (long) range << 42;
        long frameRate = (long) Math.max(0, Math.min(1023, Math.round(fps))) << 32;
        return resolution | dynamicRange | frameRate | Math.max(0, bitrate);
    }
}
