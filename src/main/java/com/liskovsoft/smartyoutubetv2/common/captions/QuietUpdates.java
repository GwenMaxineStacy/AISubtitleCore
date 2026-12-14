package com.liskovsoft.smartyoutubetv2.common.captions;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.core.content.FileProvider;
import com.liskovsoft.appupdatechecker2.other.SettingsManager;
import com.liskovsoft.sharedutils.okhttp.CaptionNetwork;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;

public final class QuietUpdates implements Application.ActivityLifecycleCallbacks {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private static final int MAX_SIZE = 256 * 1024 * 1024;
    private final Application app;
    private final SettingsManager settings;
    private final UpdatePolicy policy;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final File ready;
    private final File partial;
    private Activity current;
    private int started;
    private volatile long session;
    private volatile long downloadedIn = -1;
    private long stoppedAt;
    private boolean requested;
    private boolean returningFromInstaller;
    private long checking;
    private static QuietUpdates instance;

    public interface Result {
        void complete(File apk, boolean failed);
    }

    public static boolean check(Result result) {
        QuietUpdates updater = instance;
        if (updater == null || !updater.enabled()) return false;
        WORK.execute(() -> {
            try {
                if (updater.enabled()) updater.run(0);
                File apk = updater.ready.exists() ? updater.ready : null;
                updater.main.post(() -> result.complete(apk, false));
            } catch (Exception error) {
                updater.main.post(() -> result.complete(null, true));
            }
        });
        return true;
    }

    public static void register(Application app) {
        if ((app.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) return;
        String name = app.getPackageName();
        if (UpdatePolicy.MOBILE.equals(name) || UpdatePolicy.STABLE.equals(name) || UpdatePolicy.BETA.equals(name)) {
            instance = new QuietUpdates(app);
            app.registerActivityLifecycleCallbacks(instance);
        }
    }

    private QuietUpdates(Application app) {
        this.app = app;
        settings = new SettingsManager(app);
        policy = new UpdatePolicy(app.getPackageName(), Build.VERSION.SDK_INT >= 21 &&
                "arm64-v8a".equals(Build.SUPPORTED_ABIS[0]));
        ready = new File(app.getCacheDir(), "verified-update.apk");
        partial = new File(app.getCacheDir(), "pending-update.apk");
    }

    private boolean enabled() {
        return settings.getMinIntervalMs() > 0;
    }

    public static void retry() {
        QuietUpdates updater = instance;
        if (updater == null || !updater.enabled()) return;
        long opened = updater.session;
        WORK.execute(() -> {
            try {
                if (updater.enabled() && !updater.ready.exists()) updater.run(opened);
            } catch (Exception ignored) {
            }
        });
    }

    @Override public void onActivityStarted(Activity activity) {
        if (started++ == 0 && !returningFromInstaller && (session == 0 || SystemClock.elapsedRealtime() - stoppedAt > 1000)) {
            session++;
            requested = false;
        }
    }

    @Override public void onActivityResumed(Activity activity) {
        returningFromInstaller = false;
        current = activity;
        main.removeCallbacks(launch);
        main.postDelayed(launch, 900);
    }

    private final Runnable launch = () -> {
        long opened = session;
        if (current == null || requested || checking == opened || !enabled()) return;
        checking = opened;
        WORK.execute(() -> {
            try {
                if (enabled()) run(opened);
            } catch (Exception ignored) {
            }
        });
    };

    private void run(long opened) throws Exception {
        partial.delete();
        if (ready.exists()) {
            if (valid(app, ready, 0)) {
                if (opened > 0 && downloadedIn < opened) main.post(() -> install(opened));
                return;
            }
            ready.delete();
        }
        int installed = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionCode;
        OkHttpClient client = CaptionNetwork.configure(new OkHttpClient.Builder())
                .followSslRedirects(false).readTimeout(25, TimeUnit.SECONDS).callTimeout(10, TimeUnit.MINUTES).build();
        for (String mirror : UpdatePolicy.SOURCES) {
            if (!enabled()) return;
            try {
                ByteArrayOutputStream manifest = new ByteArrayOutputStream();
                transfer(client, mirror + policy.manifest, manifest, 512 * 1024);
                UpdatePolicy.Release release = policy.parse(manifest.toString("UTF-8"));
                if (release.code <= installed) return;
                if (download(client, release)) return;
                break;
            } catch (Exception ignored) {
            }
        }
        throw new IOException("No usable release source");
    }

    private boolean download(OkHttpClient client, UpdatePolicy.Release release) {
        for (String mirror : UpdatePolicy.SOURCES) {
            if (!enabled()) return false;
            try {
                try (FileOutputStream output = new FileOutputStream(partial)) {
                    transfer(client, mirror + release.url, output, MAX_SIZE);
                }
                if (valid(app, partial, release.code) && enabled() && partial.renameTo(ready)) {
                    downloadedIn = session;
                    return true;
                }
            } catch (Exception ignored) {
            } finally {
                partial.delete();
            }
        }
        return false;
    }

    private void transfer(OkHttpClient client, String url, OutputStream target, int limit) throws IOException {
        try (Response response = client.newCall(new Request.Builder().url(url).build()).execute()) {
            ResponseBody body = response.body();
            if (response.code() != 200 || body == null || body.contentLength() > limit) throw new IOException();
            InputStream stream = body.byteStream();
            byte[] buffer = new byte[65536];
            int total = 0;
            int count;
            while ((count = stream.read(buffer)) != -1) {
                total += count;
                if (total > limit || !enabled()) throw new IOException();
                target.write(buffer, 0, count);
            }
            if (total == 0 || body.contentLength() >= 0 && total != body.contentLength()) throw new IOException();
        }
    }

    private void install(long opened) {
        if (session != opened || !enabled() || requested) return;
        if (current == null || current.isFinishing()) {
            checking = 0;
            return;
        }
        try {
            requested = true;
            returningFromInstaller = true;
            current.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(
                    FileProvider.getUriForFile(app, app.getPackageName() + ".update_provider", ready),
                    "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (RuntimeException ignored) {
            returningFromInstaller = false;
        }
    }

    public static boolean valid(Context context, File file, int expected) {
        try {
            PackageManager manager = context.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo installed = manager.getPackageInfo(context.getPackageName(), flags);
            PackageInfo apk = manager.getPackageArchiveInfo(file.getAbsolutePath(), flags);
            return apk != null && UpdatePolicy.accepts(installed.packageName, installed.versionCode, signatures(installed),
                    apk.packageName, apk.versionCode, signatures(apk), expected);
        } catch (Exception ignored) {
            return false;
        }
    }

    private static Set<Signature> signatures(PackageInfo info) {
        Signature[] values = Build.VERSION.SDK_INT >= 28 ? info.signingInfo.getApkContentsSigners() : info.signatures;
        return new HashSet<>(Arrays.asList(values));
    }

    @Override public void onActivityPaused(Activity activity) {
        if (current == activity) current = null;
    }
    @Override public void onActivityStopped(Activity activity) {
        if (--started == 0) stoppedAt = activity.isChangingConfigurations() ? SystemClock.elapsedRealtime() + 10000 : SystemClock.elapsedRealtime();
    }
    @Override public void onActivityCreated(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
}
