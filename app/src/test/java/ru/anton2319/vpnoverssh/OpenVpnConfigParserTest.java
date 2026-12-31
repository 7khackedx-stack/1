package ru.anton2319.vpnoverssh;

import org.junit.Test;

import java.util.List;

import ru.anton2319.vpnoverssh.data.OpenVpnProfile;
import ru.anton2319.vpnoverssh.utils.OpenVpnConfigParser;

import static org.junit.Assert.*;

public class OpenVpnConfigParserTest {

    private static final String SAMPLE_OVPN = ""
            + "client\n"
            + "dev tun\n"
            + "proto udp\n"
            + "remote sg.openvpn.example 1194\n"
            + "resolv-retry infinite\n"
            + "nobind\n"
            + "cipher AES-256-GCM\n"
            + "auth SHA256\n"
            + "auth-user-pass\n"
            + "<ca>\n"
            + "-----BEGIN CERTIFICATE-----\n"
            + "MIIB\n"
            + "-----END CERTIFICATE-----\n"
            + "</ca>\n";

    @Test
    public void parseValidOvpnExtractsFieldsAndInlineFlags() {
        OpenVpnProfile profile = OpenVpnConfigParser.parse(SAMPLE_OVPN, "SG_Fast.ovpn");
        assertEquals("SG_Fast", profile.name);
        assertEquals("sg.openvpn.example", profile.remoteHost);
        assertEquals(1194, profile.remotePort);
        assertEquals("UDP", profile.protocol);
        assertEquals("AES-256-GCM", profile.cipher);
        assertEquals("SHA256", profile.authDigest);
        assertTrue(profile.requiresAuthUserPass);
        assertTrue(profile.hasInlineCa);
        assertFalse(profile.hasInlineCert);
        assertFalse(profile.hasInlineKey);
        assertFalse(profile.hasTlsAuth);
    }

    @Test
    public void parseTcpWithProtoInRemoteLine() {
        String cfg = "client\nremote 203.0.113.10 443 tcp-client\n";
        OpenVpnProfile profile = OpenVpnConfigParser.parse(cfg, null);
        assertEquals("203.0.113.10", profile.remoteHost);
        assertEquals(443, profile.remotePort);
        assertEquals("TCP", profile.protocol);
        assertEquals("OVPN-203.0.113.10", profile.name);
    }

    @Test
    public void buildChainedConfigRewritesProtoAndInjectsSocksProxyAndLoopRoute() {
        OpenVpnProfile profile = OpenVpnConfigParser.parse(SAMPLE_OVPN, "SG_Fast");
        String chained = OpenVpnConfigParser.buildChainedConfig(profile, "198.51.100.7", 1080, true);
        assertTrue(chained.contains("proto tcp-client"));
        assertFalse(chained.contains("\nproto udp\n"));
        assertTrue(chained.contains("socks-proxy 127.0.0.1 1080"));
        assertTrue(chained.contains("socks-proxy-retry"));
        assertTrue(chained.contains("route 198.51.100.7 255.255.255.255 net_gateway"));
        assertTrue(chained.contains("<ca>"));
        assertTrue(chained.contains("</ca>"));
    }

    @Test
    public void buildChainedConfigDoesNotInjectSocksWhenDirect() {
        OpenVpnProfile profile = OpenVpnConfigParser.parse(SAMPLE_OVPN, "SG_Fast");
        String direct = OpenVpnConfigParser.buildChainedConfig(profile, "198.51.100.7", 1080, false);
        assertTrue(direct.contains("proto udp"));
        assertFalse(direct.contains("socks-proxy 127.0.0.1"));
    }

    @Test
    public void validateReportsMissingRemoteAndEmptyConfig() {
        OpenVpnProfile empty = new OpenVpnProfile();
        List<String> issues = OpenVpnConfigParser.validate(empty, false);
        assertTrue(issues.size() >= 2);
    }
}
