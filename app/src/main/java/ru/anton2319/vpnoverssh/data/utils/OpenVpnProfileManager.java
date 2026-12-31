package ru.anton2319.vpnoverssh.data.utils;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import ru.anton2319.vpnoverssh.data.OpenVpnProfile;

public class OpenVpnProfileManager {
    private static final String TAG = "OpenVpnProfileManager";
    private static final String FILE_NAME = "openvpn_profiles.json";
    private final AtomicFile file;
    private final Gson gson = new Gson();
    private final Type listType = new TypeToken<List<OpenVpnProfile>>() {}.getType();

    public OpenVpnProfileManager(Context context) {
        file = new AtomicFile(new File(context.getFilesDir(), FILE_NAME));
    }

    public synchronized List<OpenVpnProfile> loadProfiles() {
        if (!file.getBaseFile().exists()) {
            return new ArrayList<>();
        }
        try (InputStream in = file.openRead();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
            }
            List<OpenVpnProfile> profiles = gson.fromJson(
                    new String(out.toByteArray(), StandardCharsets.UTF_8), listType);
            return profiles != null ? profiles : new ArrayList<>();
        } catch (Exception e) {
            Log.e(TAG, "Unable to read OpenVPN profiles", e);
            return new ArrayList<>();
        }
    }

    public synchronized boolean saveProfiles(List<OpenVpnProfile> profiles) {
        FileOutputStream out = null;
        try {
            out = file.startWrite();
            out.write(gson.toJson(profiles).getBytes(StandardCharsets.UTF_8));
            file.finishWrite(out);
            return true;
        } catch (Exception e) {
            if (out != null) file.failWrite(out);
            Log.e(TAG, "Unable to save OpenVPN profiles", e);
            return false;
        }
    }

    public synchronized boolean saveProfile(OpenVpnProfile profile) {
        if (profile == null || profile.uuid == null || profile.uuid.trim().isEmpty()) return false;
        List<OpenVpnProfile> profiles = loadProfiles();
        boolean replaced = false;
        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i) != null && profile.uuid.equals(profiles.get(i).uuid)) {
                profiles.set(i, profile);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            profiles.add(profile);
        }
        return saveProfiles(profiles);
    }

    public synchronized boolean deleteProfile(String uuid) {
        if (uuid == null) return false;
        List<OpenVpnProfile> profiles = loadProfiles();
        boolean changed = profiles.removeIf(p -> p != null && uuid.equals(p.uuid));
        return !changed || saveProfiles(profiles);
    }

    public synchronized OpenVpnProfile findByUuid(String uuid) {
        if (uuid == null || uuid.trim().isEmpty()) return null;
        for (OpenVpnProfile profile : loadProfiles()) {
            if (profile != null && uuid.equals(profile.uuid)) {
                return profile;
            }
        }
        return null;
    }
}
