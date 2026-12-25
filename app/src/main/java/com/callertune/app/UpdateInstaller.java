package com.callertune.app;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Downloads a new APK, checks it, and hands it to Android's own installer.
 * Android asks the person to confirm. Nothing is installed silently.
 */
public final class UpdateInstaller {
    public interface Progress {
        void at(long done, long total);
    }

    public static final String ACTION = "com.callertune.app.UPDATE_RESULT";

    private UpdateInstaller() {
    }

    public static File download(Context context, UpdateInfo info, Progress progress, AtomicBoolean cancel)
            throws IOException {
        if (!info.canDownload()) {
            throw new IOException("This release has no https download address or no SHA-256 checksum, "
                    + "so it will not be installed.");
        }
        File folder = new File(context.getCacheDir(), "updates");
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Could not create the download folder.");
        File[] old = folder.listFiles();
        if (old != null) {
            for (File f : old) {
                if (!f.delete()) android.util.Log.w("CallerTune", "Could not remove " + f);
            }
        }
        File apk = new File(folder, "CallerTune-" + info.versionCode + ".apk");
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("This phone cannot verify downloads.");
        }
        HttpURLConnection c = (HttpURLConnection) new URL(info.apkUrl).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        boolean ok = false;
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("The download server answered " + code + ".");
            long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : info.sizeBytes;
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(apk)) {
                byte[] buffer = new byte[16384];
                long done = 0;
                int n;
                while ((n = in.read(buffer)) > 0) {
                    if (cancel.get()) throw new IOException("Download cancelled.");
                    out.write(buffer, 0, n);
                    digest.update(buffer, 0, n);
                    done += n;
                    progress.at(done, total);
                }
            }
            ok = true;
        } catch (UnknownHostException | SocketTimeoutException e) {
            throw new IOException("The connection was lost. Check your internet and try again.");
        } finally {
            c.disconnect();
            if (!ok && apk.exists() && !apk.delete()) android.util.Log.w("CallerTune", "Partial file left");
        }

        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(String.format("%02x", b));
        if (!hex.toString().equals(info.sha256)) {
            if (!apk.delete()) android.util.Log.w("CallerTune", "Bad file left");
            throw new IOException("The downloaded file does not match the published checksum, so it was "
                    + "deleted and not installed.");
        }
        check(context, apk);
        return apk;
    }

    @SuppressWarnings("deprecation")
    private static void check(Context context, File apk) throws IOException {
        PackageInfo found = context.getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
        if (found == null) throw new IOException("The downloaded file is not a valid app package.");
        if (!context.getPackageName().equals(found.packageName)) {
            throw new IOException("The downloaded file is for a different app.");
        }
        long code = Build.VERSION.SDK_INT >= 28 ? found.getLongVersionCode() : found.versionCode;
        if (code <= UpdateInfo.installedCode(context)) {
            throw new IOException("The downloaded file is not newer than the installed version.");
        }
    }

    /** Opens a session and commits it. Android then shows its own confirmation screen. */
    public static void install(Context context, File apk) throws IOException {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(context.getPackageName());
        int id = installer.createSession(params);
        try (PackageInstaller.Session session = installer.openSession(id)) {
            try (OutputStream out = session.openWrite("CallerTune.apk", 0, apk.length());
                 InputStream in = new FileInputStream(apk)) {
                byte[] buffer = new byte[16384];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                session.fsync(out);
            }
            Intent result = new Intent(context, UpdateInstallReceiver.class).setAction(ACTION);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            session.commit(PendingIntent.getBroadcast(context, id, result, flags).getIntentSender());
        } catch (IOException | RuntimeException e) {
            installer.abandonSession(id);
            throw new IOException("Android refused to start the install: " + e.getMessage());
        }
    }
}