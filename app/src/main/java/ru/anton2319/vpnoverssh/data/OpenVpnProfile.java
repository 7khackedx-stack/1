package ru.anton2319.vpnoverssh.data;

import java.util.UUID;

public class OpenVpnProfile {
    public String uuid;
    public String name;
    public String remoteHost;
    public int remotePort;
    public String protocol; // "TCP" or "UDP"
    public String username;
    public String password;
    public String ovpnConfig;
    public boolean useSshProxy;
    public boolean hasInlineCa;
    public boolean hasInlineCert;
    public boolean hasInlineKey;
    public boolean hasTlsAuth;
    public boolean requiresAuthUserPass;
    public String cipher;
    public String authDigest;
    public long createdAt;

    public OpenVpnProfile() {
        this.uuid = UUID.randomUUID().toString();
        this.remotePort = 1194;
        this.protocol = "TCP";
        this.username = "";
        this.password = "";
        this.ovpnConfig = "";
        this.useSshProxy = true;
        this.createdAt = System.currentTimeMillis();
    }

    public String getDisplayName() {
        if (name != null && !name.trim().isEmpty()) {
            return name.trim();
        }
        if (remoteHost != null && !remoteHost.trim().isEmpty()) {
            return remoteHost.trim() + ":" + remotePort;
        }
        return "OpenVPN Profile";
    }

    public String getSummary() {
        String host = (remoteHost != null && !remoteHost.trim().isEmpty()) ? remoteHost.trim() : "ยังไม่ระบุ Host";
        String proto = (protocol != null && !protocol.trim().isEmpty()) ? protocol.toUpperCase() : "TCP";
        String mode = useSshProxy ? "SSH+OVPN" : "Direct";
        return host + ":" + remotePort + " • " + proto + " • " + mode;
    }

    public OpenVpnProfile copyAsNew(String newName) {
        OpenVpnProfile copy = new OpenVpnProfile();
        copy.uuid = UUID.randomUUID().toString();
        copy.name = (newName != null && !newName.trim().isEmpty()) ? newName.trim() : getDisplayName() + " (สำเนา)";
        copy.remoteHost = this.remoteHost;
        copy.remotePort = this.remotePort;
        copy.protocol = this.protocol;
        copy.username = this.username;
        copy.password = this.password;
        copy.ovpnConfig = this.ovpnConfig;
        copy.useSshProxy = this.useSshProxy;
        copy.hasInlineCa = this.hasInlineCa;
        copy.hasInlineCert = this.hasInlineCert;
        copy.hasInlineKey = this.hasInlineKey;
        copy.hasTlsAuth = this.hasTlsAuth;
        copy.requiresAuthUserPass = this.requiresAuthUserPass;
        copy.cipher = this.cipher;
        copy.authDigest = this.authDigest;
        copy.createdAt = System.currentTimeMillis();
        return copy;
    }
}
