package ru.anton2319.vpnoverssh.services;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Log;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class OpenVpnHelper {
    private static final String TAG = "OpenVpnHelper";
    public static final String PKG_OPENVPN_CONNECT = "net.openvpn.openvpn";
    public static final String PKG_OPENVPN_ANDROID = "de.blinkt.openvpn";

    public static String findInstalledOpenVpnPackage(Context context) {
        PackageManager pm = context.getPackageManager();
        for (String pkg : new String[]{PKG_OPENVPN_ANDROID, PKG_OPENVPN_CONNECT}) {
            try {
                pm.getPackageInfo(pkg, 0);
                return pkg;
            } catch (PackageManager.NameNotFoundException ignored) {}
        }
        return null;
    }

    public static File writeOvpnToCache(Context context, String profileName, String configContent) throws IOException {
        File dir = new File(context.getCacheDir(), "openvpn");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Unable to create OpenVPN cache directory");
        }
        String safeName = (profileName != null ? profileName : "godarmxvpn_profile")
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safeName.isEmpty()) safeName = "godarmxvpn_profile";
        if (!safeName.toLowerCase().endsWith(".ovpn")) {
            safeName += ".ovpn";
        }
        File file = new File(dir, safeName);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write((configContent != null ? configContent : "").getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    public static Uri getContentUri(Context context, File ovpnFile) {
        return FileProvider.getUriForFile(
                context,
                context.getPackageName() + ".fileprovider",
                ovpnFile
        );
    }

    public static boolean launchExternalOpenVpn(Context context, String profileName, String configContent) {
        try {
            File file = writeOvpnToCache(context, profileName, configContent);
            Uri uri = getContentUri(context, file);
            String installedPkg = findInstalledOpenVpnPackage(context);

            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
            viewIntent.setDataAndType(uri, "application/x-openvpn-profile");
            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            if (installedPkg != null) {
                viewIntent.setPackage(installedPkg);
            }
            if (viewIntent.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(viewIntent);
                return true;
            }

            // Fallback: chooser for any app that handles .ovpn files
            Intent fallback = new Intent(Intent.ACTION_VIEW);
            fallback.setDataAndType(uri, "application/x-openvpn-profile");
            fallback.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(fallback, "เปิดด้วยแอป OpenVPN");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(chooser);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to launch external OpenVPN app", e);
            return false;
        }
    }

    public static boolean shareOvpnFile(Context context, String profileName, String configContent) {
        try {
            File file = writeOvpnToCache(context, profileName, configContent);
            Uri uri = getContentUri(context, file);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("application/x-openvpn-profile");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_SUBJECT, file.getName());
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(share, "ส่งออก / แชร์ไฟล์ .ovpn");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(chooser);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to share .ovpn file", e);
            return false;
        }
    }
}
