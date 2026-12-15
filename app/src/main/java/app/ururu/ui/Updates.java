package app.ururu.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.format.Formatter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Installs a GitHub release of this app over itself. Android only replaces an app with an APK
 * from the same signer whose version code is not lower, so a rollback target must share the
 * installed version code.
 */
public final class Updates {
    private static final String REPO = "gitjoyoung/ururu";
    private static final String ASSET = "Ururu-v2-Linear-arm64.apk";
    private static final String STATUS = "app.ururu.ui.INSTALL_STATUS";
    private static final String TOKEN = "app.ururu.ui.INSTALL_TOKEN";
    private static final long MAX_APK = 200L << 20;
    private static final Pattern VERSION = Pattern.compile("\\d{1,6}(?:\\.\\d{1,6})+");
    private static final Pattern CODE = Pattern.compile(
            "(?:버전\\s*코드|version\\s*code)\\D{0,3}(\\d{1,9})", Pattern.CASE_INSENSITIVE);
    private static final Pattern SHA256 = Pattern.compile("SHA-256\\W{0,4}([0-9a-fA-F]{64})");
    static final int CURRENT = 0, UPDATE = 1, ROLLBACK = 2, BLOCKED = 3;

    private Updates() {}

    static final class Release {
        final String tag, title, notes, page, url, digest, date;
        final long size, code;
        final int[] version;
        final boolean prerelease;

        Release(JSONObject release, JSONObject asset) {
            tag = text(release, "tag_name");
            String name = text(release, "name").trim();
            title = name.isEmpty() ? tag : name;
            notes = text(release, "body");
            page = text(release, "html_url");
            url = text(asset, "browser_download_url");
            size = asset.optLong("size");
            String sum = text(asset, "digest");
            Matcher listed = SHA256.matcher(notes);
            digest = sum.startsWith("sha256:") ? sum.substring(7).toLowerCase(Locale.ROOT)
                    : listed.find() ? listed.group(1).toLowerCase(Locale.ROOT) : "";
            Matcher stated = CODE.matcher(notes);
            code = stated.find() ? Long.parseLong(stated.group(1)) : 0;
            version = parse(tag);
            prerelease = release.optBoolean("prerelease");
            String published = text(release, "published_at");
            date = published.length() >= 10 ? published.substring(0, 10) : published;
        }

        String label() {
            return title.startsWith("우르르v2 ") ? title.substring(6) : title;
        }
    }

    /** Opens the release list. Called from the app information screen. */
    public static void open(Activity a) {
        AlertDialog wait = new AlertDialog.Builder(a)
                .setTitle(tr(a, "업데이트 확인", "Check for updates"))
                .setMessage(tr(a, "GitHub 릴리스를 확인하는 중…", "Checking GitHub releases…"))
                .setNegativeButton(tr(a, "닫기", "Close"), null)
                .show();
        Context app = a.getApplicationContext();
        new Thread(() -> {
            List<Release> releases = null;
            String error = null;
            try {
                releases = fetch(app);
            } catch (Exception e) {
                error = reason(app, e);
            }
            List<Release> found = releases;
            String failure = error;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed() || !wait.isShowing()) return;
                wait.dismiss();
                if (found == null) show(a, tr(a, "업데이트 확인", "Check for updates"), failure);
                else choose(a, found);
            });
        }, "UruruUpdates").start();
    }

    static List<Release> fetch(Context c) throws Exception {
        HttpURLConnection http = connect("https://api.github.com/repos/" + REPO + "/releases?per_page=50");
        http.setRequestProperty("Accept", "application/vnd.github+json");
        http.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        try {
            int status = http.getResponseCode();
            if (status == 403 || status == 429) {
                throw new Failure(tr(c, "GitHub 요청 한도에 도달했습니다. 잠시 후 다시 시도하세요.",
                        "GitHub's request limit was reached. Try again later."));
            }
            if (status != 200) throw new IOException("GitHub HTTP " + status);
            JSONArray items = new JSONArray(read(http.getInputStream()));
            List<Release> releases = new ArrayList<>();
            for (int i = 0; i < items.length(); i++) {
                JSONObject release = items.getJSONObject(i);
                JSONArray assets = release.optJSONArray("assets");
                if (release.optBoolean("draft") || assets == null) continue;
                for (int j = 0; j < assets.length(); j++) {
                    JSONObject asset = assets.getJSONObject(j);
                    if (ASSET.equals(asset.optString("name"))
                            && "uploaded".equals(asset.optString("state", "uploaded"))) {
                        releases.add(new Release(release, asset));
                        break;
                    }
                }
            }
            Collections.sort(releases, (x, y) -> {
                int order = compare(y.version, x.version);
                if (order != 0) return order;
                if (x.code != y.code) return Long.compare(y.code, x.code);
                return y.date.compareTo(x.date);
            });
            return releases;
        } finally {
            http.disconnect();
        }
    }

    static int[] parse(String text) {
        Matcher m = VERSION.matcher(text == null ? "" : text);
        if (!m.find()) return new int[0];
        String[] parts = m.group().split("\\.");
        int[] version = new int[parts.length];
        for (int i = 0; i < parts.length; i++) version[i] = Integer.parseInt(parts[i]);
        return version;
    }

    static int compare(int[] a, int[] b) {
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? a[i] : 0, y = i < b.length ? b[i] : 0;
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }

    /** A release without a stated version code is checked again after download. */
    static int kind(Release r, long installedCode, int[] installedVersion) {
        if (r.code != 0 && r.code < installedCode) return BLOCKED;
        int order = compare(r.version, installedVersion);
        if (order > 0 || (order == 0 && r.code > installedCode)) return UPDATE;
        return order == 0 ? CURRENT : ROLLBACK;
    }

    private static void choose(Activity a, List<Release> releases) {
        PackageInfo me = self(a);
        long code = code(me);
        int[] version = parse(me.versionName);
        String title = tr(a, "현재 버전 ", "Installed ") + me.versionName;
        if (releases.isEmpty()) {
            show(a, title, tr(a, "설치 파일이 있는 GitHub 릴리스가 없습니다.",
                    "No GitHub release has an installable APK."));
            return;
        }
        String[] rows = new String[releases.size()];
        for (int i = 0; i < rows.length; i++) {
            Release r = releases.get(i);
            rows[i] = r.label() + "\n" + state(a, kind(r, code, version))
                    + (r.prerelease ? tr(a, " · 미리 보기", " · Pre-release") : "") + " · " + r.date;
        }
        new AlertDialog.Builder(a)
                .setTitle(title)
                .setItems(rows, (d, i) -> detail(a, releases.get(i)))
                .setNeutralButton("GitHub", (d, w) -> browse(a, "https://github.com/" + REPO + "/releases"))
                .setNegativeButton(tr(a, "닫기", "Close"), null)
                .show();
    }

    private static String state(Context c, int kind) {
        switch (kind) {
            case UPDATE: return tr(c, "업데이트", "Update");
            case ROLLBACK: return tr(c, "롤백", "Rollback");
            case BLOCKED: return tr(c, "설치 불가", "Cannot install");
            default: return tr(c, "현재 버전", "Installed");
        }
    }

    private static void detail(Activity a, Release r) {
        PackageInfo me = self(a);
        long code = code(me);
        int kind = kind(r, code, parse(me.versionName));
        String keeps = tr(a, " 앱 데이터와 복제본은 지워지지 않습니다. 설치가 끝나면 앱이 닫히니 다시 열어 주세요.",
                " App data and clones are kept. The app closes after installing, so open it again.");
        String head;
        switch (kind) {
            case UPDATE:
                head = tr(a, "이 버전으로 업데이트합니다.", "Updates to this version.") + keeps;
                break;
            case ROLLBACK:
                head = tr(a, "이 버전으로 되돌립니다.", "Returns to this version.") + keeps
                        + tr(a, " 되돌린 버전에 업데이트 확인 기능이 없으면 GitHub에서 APK를 받아 설치하세요.",
                        " If that version has no update check, install a newer APK from GitHub.");
                break;
            case BLOCKED:
                head = blocked(a, r.code, code);
                break;
            default:
                head = tr(a, "지금 설치된 버전입니다.", "This version is installed.");
        }
        String size = r.size > 0 ? Formatter.formatShortFileSize(a, r.size) + " · " : "";
        AlertDialog.Builder b = new AlertDialog.Builder(a)
                .setTitle(r.title)
                .setMessage(head + "\n\n" + plain(r.notes) + "\n\n" + size + r.date)
                .setNegativeButton(tr(a, "닫기", "Close"), null)
                .setNeutralButton(tr(a, "릴리스 노트", "Release notes"), (d, w) -> browse(a, r.page));
        if (kind == UPDATE || kind == ROLLBACK) {
            b.setPositiveButton(kind == UPDATE ? tr(a, "업데이트", "Update") : tr(a, "롤백", "Roll back"),
                    (d, w) -> install(a, r));
        }
        b.show();
    }

    private static String blocked(Context c, long releaseCode, long installedCode) {
        return tr(c, "이 릴리스의 버전 코드 " + releaseCode + "는 설치된 앱의 " + installedCode
                        + "보다 낮습니다. Android는 앱 데이터를 지우지 않고는 낮은 버전 코드를 설치하지 않습니다."
                        + " 앱을 삭제하면 모든 복제본 데이터가 지워집니다.",
                "This release has version code " + releaseCode + ", lower than the installed "
                        + installedCode + ". Android installs a lower version code only after the app's data"
                        + " is erased, which deletes every clone.");
    }

    static String plain(String markdown) {
        String text = markdown.replace("\r", "")
                .replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("(?m)^\\s*[-*]\\s+", "• ")
                .replace("**", "").replace("`", "")
                .replaceAll("\n{3,}", "\n\n").trim();
        return text.length() > 1500 ? text.substring(0, 1500) + "…" : text;
    }

    private static void install(Activity a, Release r) {
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(a)
                    .setTitle(tr(a, "설치 권한 필요", "Allow installs"))
                    .setMessage(tr(a, "업데이트를 설치하려면 Android 설정에서 이 앱의 ‘알 수 없는 앱 설치’를 허용하세요."
                                    + " 허용한 뒤 돌아와서 다시 누르세요.",
                            "To install updates, allow ‘Install unknown apps’ for this app in Android settings,"
                                    + " then come back and try again."))
                    .setPositiveButton(tr(a, "설정 열기", "Open settings"), (d, w) -> {
                        try {
                            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + a.getPackageName())));
                        } catch (ActivityNotFoundException e) {
                            a.startActivity(new Intent(Settings.ACTION_SETTINGS));
                        }
                    })
                    .setNegativeButton(tr(a, "취소", "Cancel"), null)
                    .show();
            return;
        }
        int pad = Math.round(24 * a.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setIndeterminate(r.size <= 0);
        TextView note = new TextView(a);
        note.setText(tr(a, "내려받는 중…", "Downloading…"));
        box.addView(bar);
        box.addView(note);
        AtomicBoolean cancelled = new AtomicBoolean();
        AlertDialog progress = new AlertDialog.Builder(a)
                .setTitle(r.title)
                .setView(box)
                .setCancelable(false)
                .setNegativeButton(tr(a, "취소", "Cancel"), (d, w) -> cancelled.set(true))
                .show();
        Context app = a.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            File apk = null;
            String error = null;
            try {
                apk = download(app, r, cancelled, (done, total) -> main.post(() -> {
                    if (total > 0) {
                        bar.setIndeterminate(false);
                        bar.setProgress((int) (done * 1000 / total));
                    }
                    note.setText(Formatter.formatShortFileSize(app, done)
                            + (total > 0 ? " / " + Formatter.formatShortFileSize(app, total) : ""));
                }));
                verify(app, apk);
                if (cancelled.get()) throw new InterruptedIOException();
                main.post(() -> note.setText(tr(app, "설치 확인 창을 여는 중…", "Opening the installer…")));
                commit(app, apk);
            } catch (Exception e) {
                if (!cancelled.get()) error = reason(app, e);
            } finally {
                if (apk != null) apk.delete();
            }
            String failure = error;
            main.post(() -> {
                if (!a.isDestroyed() && progress.isShowing()) progress.dismiss();
                if (failure != null) show(a, r.title, failure);
            });
        }, "UruruInstall").start();
    }

    interface Progress {
        void update(long done, long total);
    }

    private static File download(Context c, Release r, AtomicBoolean cancelled, Progress progress)
            throws Exception {
        if (!r.url.startsWith("https://")) {
            throw new Failure(tr(c, "다운로드 주소가 올바르지 않습니다.", "The download address is invalid."));
        }
        File dir = new File(c.getCacheDir(), "updates");
        File[] stale = dir.listFiles();
        if (stale != null) for (File f : stale) f.delete();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
        File apk = new File(dir, "update.apk");
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        HttpURLConnection http = connect(r.url);
        try {
            int status = http.getResponseCode();
            if (status != 200) throw new IOException("Download HTTP " + status);
            long total = http.getContentLengthLong();
            if (total <= 0) total = r.size;
            if (total > MAX_APK) throw new IOException("APK too large: " + total);
            long done = 0, shown = 0;
            try (InputStream in = http.getInputStream(); OutputStream out = new FileOutputStream(apk)) {
                byte[] buffer = new byte[64 * 1024];
                for (int n; (n = in.read(buffer)) != -1; ) {
                    if (cancelled.get()) throw new InterruptedIOException();
                    out.write(buffer, 0, n);
                    sha.update(buffer, 0, n);
                    done += n;
                    if (done > MAX_APK) throw new IOException("APK too large");
                    long now = SystemClock.uptimeMillis();
                    if (now - shown > 150) {
                        shown = now;
                        progress.update(done, total);
                    }
                }
            }
            progress.update(done, total);
            if (r.size > 0 && done != r.size) {
                throw new Failure(tr(c, "내려받은 파일 크기가 GitHub 정보와 다릅니다. 다시 시도하세요.",
                        "The downloaded size does not match GitHub. Try again."));
            }
            if (!r.digest.isEmpty() && !r.digest.equals(hex(sha.digest()))) {
                throw new Failure(tr(c, "내려받은 파일의 SHA-256이 GitHub 정보와 다릅니다. 다시 시도하세요.",
                        "The downloaded SHA-256 does not match GitHub. Try again."));
            }
            return apk;
        } catch (Exception e) {
            apk.delete();
            throw e;
        } finally {
            http.disconnect();
        }
    }

    /** Explains rejections that Android would otherwise report only after the confirmation. */
    private static void verify(Context c, File apk) throws Failure {
        int flags = PackageManager.GET_SIGNATURES
                | (Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : 0);
        PackageInfo file = c.getPackageManager().getPackageArchiveInfo(apk.getPath(), flags);
        PackageInfo me = self(c);
        if (file == null) throw new Failure(tr(c, "APK 파일을 읽을 수 없습니다.", "Cannot read the APK."));
        if (!c.getPackageName().equals(file.packageName)) {
            throw new Failure(tr(c, "다른 앱의 설치 파일입니다.", "This APK belongs to another app."));
        }
        if (code(file) < code(me)) throw new Failure(blocked(c, code(file), code(me)));
        if (!sameSigner(file, me)) {
            throw new Failure(tr(c, "설치된 앱과 서명이 달라 설치할 수 없습니다.",
                    "The APK is signed with a different key than the installed app."));
        }
    }

    private static boolean sameSigner(PackageInfo file, PackageInfo me) {
        Set<String> mine = signers(me);
        if (mine.isEmpty() || signers(file).equals(mine)) return true;
        if (Build.VERSION.SDK_INT >= 28 && file.signingInfo != null && !file.signingInfo.hasMultipleSigners()) {
            for (Signature past : file.signingInfo.getSigningCertificateHistory()) {
                if (mine.contains(past.toCharsString())) return true;
            }
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    private static Set<String> signers(PackageInfo p) {
        Signature[] list = p.signatures;
        if (Build.VERSION.SDK_INT >= 28 && p.signingInfo != null) list = p.signingInfo.getApkContentsSigners();
        Set<String> out = new HashSet<>();
        if (list != null) for (Signature s : list) out.add(s.toCharsString());
        return out;
    }

    private static void commit(Context c, File apk) throws IOException {
        Context app = c.getApplicationContext();
        PackageInstaller installer = app.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(app.getPackageName());
        params.setSize(apk.length());
        if (Build.VERSION.SDK_INT >= 26) params.setInstallReason(PackageManager.INSTALL_REASON_USER);
        int id = installer.createSession(params);
        BroadcastReceiver receiver = null;
        try (PackageInstaller.Session session = installer.openSession(id)) {
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite("base.apk", 0, apk.length())) {
                byte[] buffer = new byte[64 * 1024];
                for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
                session.fsync(out);
            }
            String token = UUID.randomUUID().toString();
            receiver = listen(app, id, token);
            Intent status = new Intent(STATUS).setPackage(app.getPackageName()).putExtra(TOKEN, token);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            session.commit(PendingIntent.getBroadcast(app, id, status, flags).getIntentSender());
        } catch (IOException | RuntimeException e) {
            if (receiver != null) app.unregisterReceiver(receiver);
            installer.abandonSession(id);
            throw e;
        }
    }

    /** The random token rejects broadcasts from other apps on Android versions without unexported receivers. */
    private static BroadcastReceiver listen(Context app, int session, String token) {
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            @SuppressWarnings("deprecation")
            public void onReceive(Context context, Intent intent) {
                if (!token.equals(intent.getStringExtra(TOKEN))
                        || intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != session) return;
                int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    Intent confirm = Build.VERSION.SDK_INT >= 34
                            ? intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class)
                            : (Intent) intent.getParcelableExtra(Intent.EXTRA_INTENT);
                    if (confirm == null) return;
                    try {
                        app.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (RuntimeException e) {
                        Toast.makeText(app, reason(app, e), Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                app.unregisterReceiver(this);
                if (status != PackageInstaller.STATUS_SUCCESS) {
                    Toast.makeText(app, failure(app, status,
                            intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)), Toast.LENGTH_LONG).show();
                }
            }
        };
        IntentFilter filter = new IntentFilter(STATUS);
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else app.registerReceiver(receiver, filter);
        return receiver;
    }

    private static String failure(Context c, int status, String detail) {
        String reason;
        switch (status) {
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                return tr(c, "설치를 취소했습니다.", "Installation cancelled.");
            case PackageInstaller.STATUS_FAILURE_BLOCKED:
                reason = tr(c, "기기 정책이 설치를 막았습니다.", "A device policy blocked the installation.");
                break;
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
                reason = tr(c, "설치된 앱과 서명 또는 버전 코드가 맞지 않습니다.",
                        "The signature or version code conflicts with the installed app.");
                break;
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                reason = tr(c, "이 기기와 호환되지 않는 APK입니다.", "This APK is not compatible with the device.");
                break;
            case PackageInstaller.STATUS_FAILURE_INVALID:
                reason = tr(c, "APK 파일이 올바르지 않습니다.", "The APK is invalid.");
                break;
            case PackageInstaller.STATUS_FAILURE_STORAGE:
                reason = tr(c, "저장공간이 부족합니다.", "Not enough storage.");
                break;
            default:
                reason = tr(c, "설치하지 못했습니다.", "Installation failed.");
        }
        return detail == null || detail.isEmpty() ? reason : reason + "\n" + detail;
    }

    private static String reason(Context c, Exception e) {
        if (e instanceof Failure) return e.getMessage();
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException
                || e instanceof java.net.SocketTimeoutException || e instanceof javax.net.ssl.SSLException) {
            return tr(c, "GitHub에 연결하지 못했습니다. 인터넷 연결을 확인하세요.",
                    "Could not reach GitHub. Check the internet connection.");
        }
        return tr(c, "처리하지 못했습니다: ", "Failed: ") + e;
    }

    @SuppressWarnings("deprecation")
    private static PackageInfo self(Context c) {
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), flags);
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("deprecation")
    private static long code(PackageInfo p) {
        return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
    }

    private static HttpURLConnection connect(String url) throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL(url).openConnection();
        http.setConnectTimeout(15000);
        http.setReadTimeout(30000);
        http.setRequestProperty("User-Agent", "Ururu-v2-updater");
        return http;
    }

    private static String read(InputStream in) throws IOException {
        try (InputStream input = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16 * 1024];
            for (int n; (n = input.read(buffer)) != -1; ) {
                out.write(buffer, 0, n);
                if (out.size() > (8 << 20)) throw new IOException("GitHub response too large");
            }
            return out.toString("UTF-8");
        }
    }

    private static String text(JSONObject o, String key) {
        return o.isNull(key) ? "" : o.optString(key);
    }

    private static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder();
        for (byte b : bytes) s.append(String.format(Locale.ROOT, "%02x", b));
        return s.toString();
    }

    private static void browse(Activity a, String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(a, url, Toast.LENGTH_LONG).show();
        }
    }

    private static void show(Activity a, String title, String message) {
        if (a.isFinishing() || a.isDestroyed()) {
            Toast.makeText(a.getApplicationContext(), message, Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(a).setTitle(title).setMessage(message)
                .setPositiveButton(tr(a, "확인", "OK"), null).show();
    }

    private static String tr(Context c, String ko, String en) {
        return "ko".equals(c.getResources().getConfiguration().getLocales().get(0).getLanguage()) ? ko : en;
    }

    static final class Failure extends Exception {
        Failure(String message) {
            super(message);
        }
    }
}
