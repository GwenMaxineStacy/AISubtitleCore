package com.liskovsoft.smartyoutubetv2.common.captions;

import org.json.JSONObject;
import java.util.Iterator;
import java.util.Set;

final class UpdatePolicy {
    static final String[] SOURCES = {"", "https://ghfast.top/", "https://gh-proxy.com/"};
    static final String MOBILE = "io.github.aleixrodriala.arc";
    static final String STABLE = "org.smarttube.stable";
    static final String BETA = "org.smarttube.beta";
    final String root;
    final String manifest;
    final String channel;
    final boolean arm64;

    UpdatePolicy(String app, boolean arm64) {
        this.arm64 = arm64;
        if (!MOBILE.equals(app) && !STABLE.equals(app) && !BETA.equals(app)) {
            throw new IllegalArgumentException("Unsupported channel");
        }
        channel = MOBILE.equals(app) ? "newtube" : STABLE.equals(app) ? "smarttube_stable" : "smarttube_beta";
        root = "https://github.com/GwenMaxineStacy/" + (mobile() ? "newtube" : "SmartTube") + "/releases/";
        manifest = root + "latest/download/" + channel + (mobile() ? ".json" : "2.json");
    }

    boolean mobile() {
        return "newtube".equals(channel);
    }

    static final class Release {
        final int code;
        final String url;

        Release(int code, String url) {
            this.code = code;
            this.url = url;
        }
    }

    Release parse(String text) throws Exception {
        JSONObject json = new JSONObject(text);
        JSONObject assets = json.getJSONObject("package");
        String version = null;
        int highest = 0;
        Iterator<String> keys = json.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (!key.matches("[0-9]+(?:\\.[0-9]+){1,3}")) continue;
            int code = json.getJSONObject(key).getInt("versionCode");
            if (code > highest) {
                highest = code;
                version = key;
            }
        }
        if (version == null) throw new IllegalArgumentException("Missing version");
        boolean split = mobile() && arm64 && assets.has("downloadUrlList_arm64-v8a");
        String file = mobile() ? "NewTube_" + version + (split ? "_arm64-v8a.apk" : "_universal.apk") : channel + ".apk";
        String url = root + "download/v" + version + "/" + file;
        if (!url.equals(assets.getJSONArray(split ? "downloadUrlList_arm64-v8a" : "downloadUrlList").getString(0))) {
            throw new IllegalArgumentException("Unexpected release URL");
        }
        return new Release(highest, url);
    }

    static boolean accepts(String app, int installed, Set<?> signers, String candidate, int code, Set<?> signatures, int expected) {
        return app.equals(candidate) && code > installed && (expected == 0 || code == expected)
                && !signers.isEmpty() && signers.equals(signatures);
    }
}
