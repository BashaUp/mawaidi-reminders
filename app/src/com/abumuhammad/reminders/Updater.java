package com.abumuhammad.reminders;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * In-app updater: checks the latest GitHub release, downloads the APK inside
 * the app with progress/cancel, verifies size + package + versionCode +
 * signing certificate, then opens the Android installer.
 *
 * How the remote versionCode is known (in order):
 *   1. asset file name like reminder-app-vc7.apk
 *   2. release body containing "versionCode: 7" (or vc7)
 *   3. tag containing vc7
 * If none is present, the published asset is treated as a candidate: it is
 * downloaded and its real versionCode is read from the APK itself before any
 * install. A candidate that turns out not to be newer is remembered by asset
 * id, so later checks report "already latest" without downloading again.
 */
public class Updater {
    private static final String API =
            "https://api.github.com/repos/BashaUp/mawaidi-reminders/releases/latest";
    private static final String PREFS = "updater";
    private static final String KEY_CHECKED_ASSET = "checked_asset_id";
    private static final String KEY_PENDING_FILE = "pending_file";
    private static final String KEY_PENDING_VC = "pending_vc";

    private final Activity act;
    private volatile boolean cancelled;
    private volatile HttpURLConnection activeConn;

    public Updater(Activity act) { this.act = act; }

    private SharedPreferences prefs() {
        return act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private long installedVc() {
        try {
            PackageInfo pi = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) { return 0; }
    }

    // ---------- entry points ----------

    /** Called from the settings button. */
    public void check() {
        // A previously downloaded, verified newer APK: offer install retry first.
        File pending = pendingFile();
        if (pending != null && prefs().getLong(KEY_PENDING_VC, 0) > installedVc()) {
            new AlertDialog.Builder(act)
                    .setTitle("تحديث جاهز")
                    .setMessage("يوجد تحديث منزّل وجاهز للتثبيت. هل تثبّته الآن؟")
                    .setPositiveButton("تثبيت", (d, w) -> install(pending))
                    .setNegativeButton("فحص جديد", (d, w) -> startCheck())
                    .setNeutralButton("إلغاء", null)
                    .show();
            return;
        }
        startCheck();
    }

    /** Called from onResume: after returning from the install-permission screen. */
    public void maybeResumeInstall() {
        File pending = pendingFile();
        if (pending == null) return;
        if (prefs().getLong(KEY_PENDING_VC, 0) <= installedVc()) {
            clearPending(pending);
            return;
        }
        if (Build.VERSION.SDK_INT >= 26
                && act.getPackageManager().canRequestPackageInstalls()
                && prefs().getBoolean("awaiting_permission", false)) {
            prefs().edit().putBoolean("awaiting_permission", false).apply();
            new AlertDialog.Builder(act)
                    .setTitle("تثبيت التحديث")
                    .setMessage("تم منح إذن التثبيت. هل تثبّت التحديث المنزّل الآن؟")
                    .setPositiveButton("تثبيت", (d, w) -> install(pending))
                    .setNegativeButton("لاحقاً", null)
                    .show();
        }
    }

    private File pendingFile() {
        String p = prefs().getString(KEY_PENDING_FILE, null);
        if (p == null) return null;
        File f = new File(p);
        return f.exists() && f.length() > 0 ? f : null;
    }

    private void clearPending(File f) {
        if (f != null) { try { f.delete(); } catch (Exception ignored) {} }
        prefs().edit().remove(KEY_PENDING_FILE).remove(KEY_PENDING_VC)
                .putBoolean("awaiting_permission", false).apply();
    }

    // ---------- check ----------

    private void startCheck() {
        cancelled = false;
        AlertDialog progress = progressDialog("التحقق من التحديثات", "جارٍ فحص أحدث إصدار...");
        progress.show();
        new Thread(() -> {
            try {
                JSONObject rel = new JSONObject(httpGet(API));
                String tag = rel.optString("tag_name", "");
                String name = rel.optString("name", tag);
                String body = rel.optString("body", "");
                JSONArray assets = rel.optJSONArray("assets");
                JSONObject apk = null;
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.getJSONObject(i);
                        if (a.optString("name", "").toLowerCase().endsWith(".apk")) { apk = a; break; }
                    }
                }
                if (apk == null) throw new Exception("no-apk");
                final String assetName = apk.optString("name", "reminder-app.apk");
                final String url = apk.getString("browser_download_url");
                final long size = apk.optLong("size", 0);
                final long assetId = apk.optLong("id", 0);
                final long remoteVc = parseVc(assetName, body, tag);
                final long mine = installedVc();
                ui(() -> {
                    progress.dismiss();
                    if (cancelled) return;
                    if (remoteVc > 0 && remoteVc <= mine) {
                        toast("أنت على أحدث نسخة ✓");
                    } else if (remoteVc == 0 && assetId != 0
                            && assetId == prefs().getLong(KEY_CHECKED_ASSET, -1)) {
                        toast("أنت على أحدث نسخة ✓");
                    } else {
                        offerDownload(name, body, url, size, assetId, assetName);
                    }
                });
            } catch (Exception e) {
                ui(() -> {
                    progress.dismiss();
                    if (!cancelled) toast("تعذّر التحقق من التحديثات، تأكد من الإنترنت");
                });
            }
        }).start();
    }

    static long parseVc(String assetName, String body, String tag) {
        long v = findVc(assetName);
        if (v > 0) return v;
        if (body != null) {
            Matcher m = Pattern.compile("(?i)version\\s*code\\s*[:=]?\\s*(\\d+)").matcher(body);
            if (m.find()) return Long.parseLong(m.group(1));
            v = findVc(body);
            if (v > 0) return v;
        }
        return findVc(tag);
    }

    private static long findVc(String s) {
        if (s == null) return 0;
        Matcher m = Pattern.compile("(?i)(?:^|[^a-z])vc[-_ ]?(\\d+)").matcher(s);
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }

    private void offerDownload(String name, String body, String url, long size,
                               long assetId, String assetName) {
        String notes = body == null ? "" : body.trim();
        if (notes.length() > 600) notes = notes.substring(0, 600) + "...";
        String msg = "يوجد إصدار جديد: " + name
                + (size > 0 ? "\nالحجم: " + Math.max(1, size / 1024) + " كيلوبايت" : "")
                + (notes.isEmpty() ? "" : "\n\n" + notes)
                + "\n\nسيُنزَّل التحديث داخل التطبيق ثم يفتح المثبّت.";
        new AlertDialog.Builder(act)
                .setTitle("تحديث متاح")
                .setMessage(msg)
                .setPositiveButton("تنزيل وتثبيت", (d, w) -> download(url, size, assetId, assetName))
                .setNegativeButton("لاحقاً", null)
                .show();
    }

    // ---------- download ----------

    private void download(String url, long expectedSize, long assetId, String assetName) {
        cancelled = false;
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(act, 24), Ui.dp(act, 16), Ui.dp(act, 24), Ui.dp(act, 8));
        ProgressBar bar = new ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        TextView label = Ui.text(act, "جارٍ تنزيل التحديث... 0٪", 14, Ui.TEXT, false);
        box.addView(label);
        box.addView(bar);
        AlertDialog dialog = new AlertDialog.Builder(act)
                .setTitle("تنزيل التحديث")
                .setView(box)
                .setCancelable(false)
                .setNegativeButton("إلغاء التنزيل", (d, w) -> {
                    cancelled = true;
                    HttpURLConnection c = activeConn;
                    if (c != null) c.disconnect();
                })
                .create();
        dialog.show();

        new Thread(() -> {
            File dir = new File(act.getCacheDir(), "updates");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            File out = new File(dir, "reminder-app-update.apk");
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                activeConn = conn;
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("User-Agent", "Mawaidi-Updater");
                conn.setInstanceFollowRedirects(true);
                long total = conn.getContentLengthLong();
                if (total <= 0) total = expectedSize;
                long done = 0;
                try (InputStream in = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        if (cancelled) throw new Exception("cancelled");
                        fos.write(buf, 0, n);
                        done += n;
                        if (total > 0) {
                            final int pct = (int) Math.min(100, done * 100 / total);
                            ui(() -> {
                                bar.setProgress(pct);
                                label.setText("جارٍ تنزيل التحديث... " + pct + "٪");
                            });
                        }
                    }
                } finally {
                    conn.disconnect();
                    activeConn = null;
                }
                if (cancelled) throw new Exception("cancelled");
                verifyAndInstall(out, expectedSize, assetId);
                ui(dialog::dismiss);
            } catch (Exception e) {
                try { out.delete(); } catch (Exception ignored) {}
                ui(() -> {
                    dialog.dismiss();
                    if (!cancelled) toast("تعذّر تنزيل التحديث، حاول مرة أخرى");
                });
            }
        }).start();
    }

    /** Verify size, package, real versionCode and signing cert, then install. */
    private void verifyAndInstall(File apk, long expectedSize, long assetId) throws Exception {
        if (expectedSize > 0 && apk.length() != expectedSize) throw new Exception("size");
        PackageManager pm = act.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= 28
                ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo info = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        if (info == null || !act.getPackageName().equals(info.packageName))
            throw new Exception("package");
        long vc = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
        if (vc <= installedVc()) {
            // Published asset is not newer: remember it and say so honestly.
            if (assetId != 0) prefs().edit().putLong(KEY_CHECKED_ASSET, assetId).apply();
            try { apk.delete(); } catch (Exception ignored) {}
            ui(() -> toast("أنت على أحدث نسخة ✓"));
            return;
        }
        if (!sameSigner(pm, info)) throw new Exception("signer");
        prefs().edit()
                .putString(KEY_PENDING_FILE, apk.getAbsolutePath())
                .putLong(KEY_PENDING_VC, vc)
                .apply();
        ui(() -> install(apk));
    }

    private boolean sameSigner(PackageManager pm, PackageInfo archive) {
        try {
            int flags = Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo mine = pm.getPackageInfo(act.getPackageName(), flags);
            Signature[] a = signatures(mine), b = signatures(archive);
            if (a == null || b == null || a.length == 0 || b.length == 0) return false;
            for (Signature s : b)
                for (Signature t : a)
                    if (Arrays.equals(s.toByteArray(), t.toByteArray())) return true;
            return false;
        } catch (Exception e) { return false; }
    }

    private Signature[] signatures(PackageInfo pi) {
        if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null)
            return pi.signingInfo.getApkContentsSigners();
        return pi.signatures;
    }

    // ---------- install ----------

    private void install(File apk) {
        if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
            prefs().edit().putBoolean("awaiting_permission", true).apply();
            new AlertDialog.Builder(act)
                    .setTitle("إذن التثبيت")
                    .setMessage("يحتاج التطبيق إذن «تثبيت تطبيقات غير معروفة» مرة واحدة لتثبيت التحديث. "
                            + "فعّله ثم ارجع، وسيُعرض عليك تثبيت نفس الملف المنزّل.")
                    .setPositiveButton("فتح الإعدادات", (d, w) -> {
                        try {
                            act.startActivity(new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + act.getPackageName())));
                        } catch (Exception e) { toast("افتح إعدادات التطبيق يدوياً"); }
                    })
                    .setNegativeButton("لاحقاً", null)
                    .show();
            return;
        }
        try {
            Uri uri = new Uri.Builder()
                    .scheme("content")
                    .authority(act.getPackageName() + ".fileprovider")
                    .appendPath(apk.getName())
                    .build();
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Exception e) {
            toast("تعذّر فتح المثبّت، جرّب «التحقق من التحديثات» مرة أخرى");
        }
    }

    // ---------- helpers ----------

    private String httpGet(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("User-Agent", "Mawaidi-Updater");
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            return sb.toString();
        } finally { conn.disconnect(); }
    }

    private AlertDialog progressDialog(String title, String msg) {
        ProgressBar bar = new ProgressBar(act);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(act, 24), Ui.dp(act, 16), Ui.dp(act, 24), Ui.dp(act, 8));
        box.addView(Ui.text(act, msg, 14, Ui.TEXT, false));
        box.addView(bar);
        return new AlertDialog.Builder(act)
                .setTitle(title).setView(box).setCancelable(false)
                .setNegativeButton("إلغاء", (d, w) -> cancelled = true)
                .create();
    }

    private void ui(Runnable r) {
        if (!act.isFinishing()) act.runOnUiThread(r);
    }

    private void toast(String s) {
        Toast.makeText(act, s, Toast.LENGTH_LONG).show();
    }
}
