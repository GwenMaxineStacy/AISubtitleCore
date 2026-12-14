package com.liskovsoft.smartyoutubetv2.common.captions;

import org.junit.Test;
import java.util.Collections;
import java.util.Set;
import static org.junit.Assert.*;

public class UpdatePolicyTest {
    private final Set<String> signer = Collections.singleton("installed");

    @Test public void onlyExactSignerMatches() {
        assertTrue(UpdatePolicy.accepts("app", 1, signer, "app", 2, signer, 2));
        assertFalse(UpdatePolicy.accepts("app", 1, signer, "app", 2, Collections.singleton("other"), 2));
        assertFalse(UpdatePolicy.accepts("app", 1, Collections.emptySet(), "app", 2, Collections.emptySet(), 2));
    }

    @Test public void rejectsRollbackAndWrongPackage() {
        assertFalse(UpdatePolicy.accepts("app", 2, signer, "app", 2, signer, 0));
        assertFalse(UpdatePolicy.accepts("app", 2, signer, "app", 1, signer, 0));
        assertFalse(UpdatePolicy.accepts("app", 2, signer, "beta", 3, signer, 3));
        assertFalse(UpdatePolicy.accepts("app", 2, signer, "app", 3, signer, 4));
    }

    @Test public void mobileSelectsNativePackage() throws Exception {
        UpdatePolicy policy = new UpdatePolicy(UpdatePolicy.MOBILE, true);
        String url = policy.root + "download/v1.17.3/NewTube_1.17.3_";
        String json = "{\"package\":{\"downloadUrlList\":[\"" + url + "universal.apk\"],\"downloadUrlList_arm64-v8a\":[\"" +
                url + "arm64-v8a.apk\"]},\"1.17.3\":{\"versionCode\":11703},\"1.17.2\":{\"versionCode\":11702}}";
        assertEquals(url + "arm64-v8a.apk", policy.parse(json).url);
        assertEquals(url + "universal.apk", new UpdatePolicy(UpdatePolicy.MOBILE, false).parse(json).url);
    }

    @Test(expected = IllegalArgumentException.class) public void betaCannotReplaceStable() throws Exception {
        UpdatePolicy policy = new UpdatePolicy(UpdatePolicy.STABLE, false);
        policy.parse("{\"package\":{\"downloadUrlList\":[\"" + policy.root +
                "download/v32.97/smarttube_beta.apk\"]},\"32.97\":{\"versionCode\":2487}}");
    }

    @Test public void githubBeforeMirrors() throws Exception {
        assertEquals("", UpdatePolicy.SOURCES[0]);
        assertTrue(UpdatePolicy.SOURCES.length >= 3);
        UpdatePolicy policy = new UpdatePolicy(UpdatePolicy.BETA, false);
        String url = policy.root + "download/v32.97/smarttube_beta.apk";
        assertEquals(2487, policy.parse("{\"package\":{\"downloadUrlList\":[\"" + url +
                "\"]},\"32.97\":{\"versionCode\":2487}}").code);
    }
}
