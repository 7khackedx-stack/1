package ru.anton2319.vpnoverssh.utils;

import android.graphics.Bitmap;
import android.net.Uri;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import ru.anton2319.vpnoverssh.data.SSHConnectionProfile;

public class ServerConfigImporter {
    private static final String TAG = "ServerConfigImporter";

    public static List<SSHConnectionProfile> parseConfig(String raw) {
        List<SSHConnectionProfile> results = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return results;
        String content = raw.trim();

        // 1. Try parsing as JSON (single object or array)
        if (content.startsWith("{") || content.startsWith("[")) {
            try {
                results.addAll(parseJson(content));
                if (!results.isEmpty()) return results;
            } catch (Exception e) {
                Log.d(TAG, "Not valid JSON: " + e.getMessage());
            }
        }

        // 2. Try parsing line by line (could be multiple ssh:// URIs)
        String[] lines = content.split("\\r?\\n");
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("ssh://")) {
                SSHConnectionProfile p = parseSshUri(line);
                if (p != null) results.add(p);
            }
        }

        return results;
    }

    public static List<SSHConnectionProfile> parseJson(String jsonString) {
        List<SSHConnectionProfile> list = new ArrayList<>();
        JsonElement element = JsonParser.parseString(jsonString);

        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement item : array) {
                if (item.isJsonObject()) {
                    SSHConnectionProfile p = parseJsonObject(item.getAsJsonObject());
                    if (p != null) list.add(p);
                }
            }
        } else if (element.isJsonObject()) {
            SSHConnectionProfile p = parseJsonObject(element.getAsJsonObject());
            if (p != null) list.add(p);
        }
        return list;
    }

    private static SSHConnectionProfile parseJsonObject(JsonObject obj) {
        try {
            String host = getString(obj, "serverIP", "host", "server_host", "hostname", "ip");
            if (host == null || host.isEmpty()) return null;

            int port = 22;
            if (obj.has("serverPort") && !obj.get("serverPort").isJsonNull()) {
                port = obj.get("serverPort").getAsInt();
            } else if (obj.has("port") && !obj.get("port").isJsonNull()) {
                port = obj.get("port").getAsInt();
            }

            String user = getString(obj, "username", "user", "userName");
            if (user == null || user.isEmpty()) user = "root";

            String pass = getString(obj, "password", "pass");
            String name = getString(obj, "profileName", "name", "title", "label");
            if (name == null || name.isEmpty()) name = host + ":" + port;

            String mode = getString(obj, "connectionMode", "mode");
            if (mode == null || mode.isEmpty()) mode = "DIRECT";

            String payloadUuid = getString(obj, "payloadUuid", "payload_uuid");
            String privateKey = getString(obj, "privateKey", "private_key", "key");

            SSHConnectionProfile profile = new SSHConnectionProfile();
            profile.uuid = UUID.randomUUID();
            profile.setProfileName(name);
            profile.setServerIP(host);
            profile.setServerPort(port);
            profile.setUsername(user);
            profile.setPassword(pass != null ? pass : "");
            profile.setConnectionMode(mode.toUpperCase());
            profile.setPayloadUuid(payloadUuid);
            if (privateKey != null && !privateKey.isEmpty()) {
                profile.setPrivateKey(privateKey);
                profile.setAuthenticationType(SSHConnectionProfile.AuthenticationType.PRIVATE_KEY);
            } else {
                profile.setAuthenticationType(SSHConnectionProfile.AuthenticationType.PASSWORD);
            }
            return profile;
        } catch (Exception e) {
            Log.e(TAG, "Error parsing server JSON object: " + e.getMessage());
            return null;
        }
    }

    private static String getString(JsonObject obj, String... keys) {
        for (String k : keys) {
            if (obj.has(k) && !obj.get(k).isJsonNull()) {
                try {
                    return obj.get(k).getAsString().trim();
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    public static SSHConnectionProfile parseSshUri(String uriString) {
        try {
            // Format: ssh://username:password@hostname:port#ProfileName
            URI uri = URI.create(uriString);
            if (!"ssh".equalsIgnoreCase(uri.getScheme())) return null;

            String host = uri.getHost();
            if (host == null || host.isEmpty()) return null;

            int port = uri.getPort() > 0 ? uri.getPort() : 22;
            String userInfo = uri.getUserInfo();
            String user = "root";
            String pass = "";

            if (userInfo != null && !userInfo.isEmpty()) {
                String decodedUserInfo = URLDecoder.decode(userInfo, StandardCharsets.UTF_8.name());
                if (decodedUserInfo.contains(":")) {
                    String[] parts = decodedUserInfo.split(":", 2);
                    user = parts[0];
                    pass = parts[1];
                } else {
                    user = decodedUserInfo;
                }
            }

            String name = uri.getFragment();
            if (name != null && !name.isEmpty()) {
                name = URLDecoder.decode(name, StandardCharsets.UTF_8.name());
            } else {
                name = host + ":" + port;
            }

            SSHConnectionProfile profile = new SSHConnectionProfile();
            profile.uuid = UUID.randomUUID();
            profile.setProfileName(name);
            profile.setServerIP(host);
            profile.setServerPort(port);
            profile.setUsername(user);
            profile.setPassword(pass);
            profile.setConnectionMode("DIRECT");
            profile.setAuthenticationType(SSHConnectionProfile.AuthenticationType.PASSWORD);
            return profile;
        } catch (Exception e) {
            Log.e(TAG, "Error parsing SSH URI: " + e.getMessage());
            return null;
        }
    }

    public static String decodeQrFromBitmap(Bitmap bitmap) {
        if (bitmap == null) return null;
        try {
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int[] pixels = new int[width * height];
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

            RGBLuminanceSource source = new RGBLuminanceSource(width, height, pixels);
            BinaryBitmap binaryBitmap = new BinaryBitmap(new HybridBinarizer(source));
            Result result = new MultiFormatReader().decode(binaryBitmap);
            return result.getText();
        } catch (Exception e) {
            Log.d(TAG, "Could not decode QR from bitmap: " + e.getMessage());
            return null;
        }
    }

    public static String exportProfilesToJson(List<SSHConnectionProfile> profiles) {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        JsonArray array = new JsonArray();
        for (SSHConnectionProfile p : profiles) {
            if (p == null) continue;
            JsonObject obj = new JsonObject();
            obj.addProperty("profileName", p.getProfileName());
            obj.addProperty("serverIP", p.getServerIP());
            obj.addProperty("serverPort", p.getServerPort());
            obj.addProperty("username", p.getUsername());
            obj.addProperty("password", p.getPassword() != null ? p.getPassword() : "");
            obj.addProperty("connectionMode", p.getConnectionMode() != null ? p.getConnectionMode() : "DIRECT");
            if (p.getPayloadUuid() != null) {
                obj.addProperty("payloadUuid", p.getPayloadUuid());
            }
            if (p.getPrivateKey() != null && !p.getPrivateKey().isEmpty()) {
                obj.addProperty("privateKey", p.getPrivateKey());
            }
            array.add(obj);
        }
        return gson.toJson(array);
    }
}
