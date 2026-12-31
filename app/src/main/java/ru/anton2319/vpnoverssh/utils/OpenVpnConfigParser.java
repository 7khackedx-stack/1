package ru.anton2319.vpnoverssh.utils;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import ru.anton2319.vpnoverssh.data.OpenVpnProfile;

public class OpenVpnConfigParser {
    private static final Pattern IPV4_PATTERN =
            Pattern.compile("^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

    public static class ProbeResult {
        public final boolean reachable;
        public final long latencyMs;
        public final String message;
        public final String detail;

        public ProbeResult(boolean reachable, long latencyMs, String message, String detail) {
            this.reachable = reachable;
            this.latencyMs = latencyMs;
            this.message = message;
            this.detail = detail;
        }
    }

    public static OpenVpnProfile parse(String rawConfig, String fallbackName) {
        OpenVpnProfile profile = new OpenVpnProfile();
        profile.name = (fallbackName != null && !fallbackName.trim().isEmpty())
                ? fallbackName.trim().replaceAll("\\.ovpn$", "")
                : "";
        profile.ovpnConfig = rawConfig != null ? rawConfig.trim() : "";

        if (rawConfig == null || rawConfig.trim().isEmpty()) {
            return profile;
        }

        String lower = rawConfig.toLowerCase(Locale.ROOT);
        profile.hasInlineCa = lower.contains("<ca>") && lower.contains("</ca>");
        profile.hasInlineCert = lower.contains("<cert>") && lower.contains("</cert>");
        profile.hasInlineKey = lower.contains("<key>") && lower.contains("</key>");
        profile.hasTlsAuth = (lower.contains("<tls-auth>") && lower.contains("</tls-auth>"))
                || (lower.contains("<tls-crypt>") && lower.contains("</tls-crypt>"));

        String[] lines = rawConfig.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        boolean inInlineBlock = false;
        boolean foundRemote = false;

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) {
                continue;
            }
            if (line.startsWith("<") && !line.startsWith("</")) {
                inInlineBlock = true;
                continue;
            }
            if (line.startsWith("</")) {
                inInlineBlock = false;
                continue;
            }
            if (inInlineBlock) {
                continue;
            }

            String[] parts = line.split("\\s+");
            if (parts.length == 0) continue;
            String directive = parts[0].toLowerCase(Locale.ROOT);

            switch (directive) {
                case "remote":
                    if (!foundRemote && parts.length >= 2) {
                        profile.remoteHost = parts[1].trim();
                        if (parts.length >= 3) {
                            try {
                                int p = Integer.parseInt(parts[2].trim());
                                if (p >= 1 && p <= 65535) profile.remotePort = p;
                            } catch (NumberFormatException ignored) {}
                        }
                        if (parts.length >= 4) {
                            profile.protocol = normalizeProto(parts[3]);
                        }
                        foundRemote = true;
                    }
                    break;
                case "port":
                    if (parts.length >= 2 && profile.remotePort == 1194) {
                        try {
                            int p = Integer.parseInt(parts[1].trim());
                            if (p >= 1 && p <= 65535) profile.remotePort = p;
                        } catch (NumberFormatException ignored) {}
                    }
                    break;
                case "proto":
                    if (parts.length >= 2) {
                        profile.protocol = normalizeProto(parts[1]);
                    }
                    break;
                case "cipher":
                case "data-ciphers":
                    if (parts.length >= 2) {
                        profile.cipher = parts[1].trim();
                    }
                    break;
                case "auth":
                    if (parts.length >= 2) {
                        profile.authDigest = parts[1].trim();
                    }
                    break;
                case "auth-user-pass":
                    profile.requiresAuthUserPass = true;
                    break;
            }
        }

        if ((profile.name == null || profile.name.isEmpty())
                && profile.remoteHost != null && !profile.remoteHost.isEmpty()) {
            profile.name = "OVPN-" + profile.remoteHost;
        }
        return profile;
    }

    public static String normalizeProto(String rawProto) {
        if (rawProto == null) return "TCP";
        String lower = rawProto.trim().toLowerCase(Locale.ROOT);
        if (lower.startsWith("udp")) return "UDP";
        return "TCP";
    }

    public static List<String> validate(OpenVpnProfile profile, boolean viaSshProxy) {
        List<String> issues = new ArrayList<>();
        if (profile == null) {
            issues.add("ยังไม่ได้เลือกโปรไฟล์ OpenVPN");
            return issues;
        }
        if (profile.remoteHost == null || profile.remoteHost.trim().isEmpty()) {
            issues.add("ไม่พบ remote host ในไฟล์ .ovpn");
        }
        if (profile.remotePort < 1 || profile.remotePort > 65535) {
            issues.add("พอร์ต OpenVPN ไม่ถูกต้อง (" + profile.remotePort + ")");
        }
        if (profile.ovpnConfig == null || profile.ovpnConfig.trim().isEmpty()) {
            issues.add("เนื้อหาคอนฟิก .ovpn ว่างเปล่า (กรุณานำเข้าหรือวางไฟล์ .ovpn)");
        }
        if (viaSshProxy && "UDP".equalsIgnoreCase(profile.protocol)) {
            // Informational notice handled during config chaining (forced to tcp-client)
        }
        return issues;
    }

    public static String buildChainedConfig(
            OpenVpnProfile profile,
            String sshServerHost,
            int localSocksPort,
            boolean useSshProxy
    ) {
        if (profile == null) return "";
        String base = profile.ovpnConfig != null ? profile.ovpnConfig.trim() : "";

        // If user only entered host/port without a full .ovpn body, generate a minimal valid header
        if (base.isEmpty()) {
            String proto = useSshProxy ? "tcp-client" : ("UDP".equalsIgnoreCase(profile.protocol) ? "udp" : "tcp-client");
            String host = profile.remoteHost != null ? profile.remoteHost.trim() : "example.com";
            base = "client\n"
                    + "dev tun\n"
                    + "proto " + proto + "\n"
                    + "remote " + host + " " + profile.remotePort + "\n"
                    + "resolv-retry infinite\n"
                    + "nobind\n"
                    + "persist-key\n"
                    + "persist-tun\n"
                    + "remote-cert-tls server\n"
                    + "auth-user-pass\n";
        }

        String[] lines = base.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        StringBuilder out = new StringBuilder();
        out.append("# Generated by godarmxvpn\n");
        if (useSshProxy) {
            out.append("# Mode: SSH Tunnel + OpenVPN (SOCKS5 Proxy 127.0.0.1:").append(localSocksPort).append(")\n");
        } else {
            out.append("# Mode: OpenVPN Direct\n");
        }

        boolean inInlineBlock = false;
        boolean hasProto = false;
        boolean hasRemote = false;

        for (String rawLine : lines) {
            String trimmed = rawLine.trim();
            if (trimmed.startsWith("<") && !trimmed.startsWith("</")) {
                inInlineBlock = true;
                out.append(rawLine).append("\n");
                continue;
            }
            if (trimmed.startsWith("</")) {
                inInlineBlock = false;
                out.append(rawLine).append("\n");
                continue;
            }
            if (inInlineBlock) {
                out.append(rawLine).append("\n");
                continue;
            }

            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (useSshProxy) {
                // Remove conflicting proxy or previous generated route directives
                if (lower.startsWith("socks-proxy ") || lower.startsWith("http-proxy ")
                        || lower.startsWith("http-proxy-option ")) {
                    continue;
                }
                if (lower.startsWith("proto ")) {
                    out.append("proto tcp-client\n");
                    hasProto = true;
                    continue;
                }
                if (lower.startsWith("remote ")) {
                    String host = (profile.remoteHost != null && !profile.remoteHost.trim().isEmpty())
                            ? profile.remoteHost.trim() : null;
                    if (!hasRemote && host != null) {
                        out.append("remote ").append(host).append(" ").append(profile.remotePort).append("\n");
                        hasRemote = true;
                    } else {
                        out.append(rawLine).append("\n");
                    }
                    continue;
                }
            } else {
                if (lower.startsWith("proto ") && profile.protocol != null) {
                    out.append("proto ").append("UDP".equalsIgnoreCase(profile.protocol) ? "udp" : "tcp-client").append("\n");
                    hasProto = true;
                    continue;
                }
            }

            out.append(rawLine).append("\n");
        }

        if (!hasProto) {
            out.append("proto ").append(useSshProxy || !"UDP".equalsIgnoreCase(profile.protocol) ? "tcp-client" : "udp").append("\n");
        }
        if (!hasRemote && profile.remoteHost != null && !profile.remoteHost.trim().isEmpty()) {
            out.append("remote ").append(profile.remoteHost.trim()).append(" ").append(profile.remotePort).append("\n");
        }

        if (useSshProxy) {
            int safePort = (localSocksPort >= 1 && localSocksPort <= 65535) ? localSocksPort : 1080;
            out.append("\n# --- SSH SOCKS5 Tunnel Chaining ---\n");
            out.append("socks-proxy 127.0.0.1 ").append(safePort).append("\n");
            out.append("socks-proxy-retry\n");
            if (sshServerHost != null && IPV4_PATTERN.matcher(sshServerHost.trim()).matches()) {
                out.append("route ").append(sshServerHost.trim()).append(" 255.255.255.255 net_gateway\n");
            }
        }

        return out.toString();
    }

    public static ProbeResult probeOpenVpnServer(
            String host,
            int port,
            String protocol,
            boolean viaSocks,
            String socksHost,
            int socksPort,
            int timeoutMs
    ) {
        if (host == null || host.trim().isEmpty()) {
            return new ProbeResult(false, -1, "ไม่ได้ระบุ OpenVPN Host / IP", "Missing host");
        }
        if (port < 1 || port > 65535) {
            return new ProbeResult(false, -1, "พอร์ต OpenVPN ไม่ถูกต้อง (" + port + ")", "Invalid port");
        }

        String targetHost = host.trim();
        int safeTimeout = Math.max(1500, Math.min(timeoutMs, 15000));

        if (viaSocks) {
            return probeViaSocks5(socksHost, socksPort, targetHost, port, safeTimeout);
        }

        if ("UDP".equalsIgnoreCase(protocol)) {
            return probeUdpHardReset(targetHost, port, safeTimeout);
        } else {
            return probeTcpDirect(targetHost, port, safeTimeout);
        }
    }

    private static ProbeResult probeTcpDirect(String host, int port, int timeoutMs) {
        long start = System.currentTimeMillis();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            long elapsed = System.currentTimeMillis() - start;
            return new ProbeResult(
                    true,
                    elapsed,
                    "เชื่อมต่อ OpenVPN TCP สำเร็จ (" + host + ":" + port + " • " + elapsed + " ms)",
                    "TCP socket connected"
            );
        } catch (UnknownHostException e) {
            return new ProbeResult(false, -1, "ไม่พบโฮสต์ OpenVPN \"" + host + "\" (DNS ล้มเหลว)", e.toString());
        } catch (SocketTimeoutException e) {
            return new ProbeResult(false, -1, "หมดเวลาเชื่อมต่อ OpenVPN TCP (" + host + ":" + port + ")", e.toString());
        } catch (IOException e) {
            return new ProbeResult(false, -1, "ไม่สามารถเชื่อมต่อ OpenVPN TCP ได้: " + e.getMessage(), e.toString());
        }
    }

    private static ProbeResult probeViaSocks5(String socksHost, int socksPort, String targetHost, int targetPort, int timeoutMs) {
        long start = System.currentTimeMillis();
        String sHost = (socksHost == null || socksHost.trim().isEmpty()) ? "127.0.0.1" : socksHost.trim();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(sHost, socksPort), timeoutMs);
            socket.setSoTimeout(timeoutMs);

            OutputStream out = socket.getOutputStream();
            DataInputStream in = new DataInputStream(socket.getInputStream());

            // 1. SOCKS5 Greeting: VER=5, NMETHODS=1, NO_AUTH=0
            out.write(new byte[]{0x05, 0x01, 0x00});
            out.flush();
            byte[] greetingResp = new byte[2];
            in.readFully(greetingResp);
            if (greetingResp[0] != 0x05 || greetingResp[1] != 0x00) {
                return new ProbeResult(false, -1, "SSH SOCKS5 Proxy ปฏิเสธการเชื่อมต่อ", "SOCKS greeting=" + greetingResp[1]);
            }

            // 2. SOCKS5 CONNECT request with domain name (ATYP=0x03)
            byte[] hostBytes = targetHost.getBytes(StandardCharsets.UTF_8);
            if (hostBytes.length > 255) {
                return new ProbeResult(false, -1, "ชื่อโฮสต์ OpenVPN ยาวเกินกำหนด", "Host too long");
            }
            byte[] req = new byte[7 + hostBytes.length];
            req[0] = 0x05; // VER
            req[1] = 0x01; // CMD = CONNECT
            req[2] = 0x00; // RSV
            req[3] = 0x03; // ATYP = DOMAINNAME
            req[4] = (byte) hostBytes.length;
            System.arraycopy(hostBytes, 0, req, 5, hostBytes.length);
            req[5 + hostBytes.length] = (byte) ((targetPort >> 8) & 0xFF);
            req[6 + hostBytes.length] = (byte) (targetPort & 0xFF);
            out.write(req);
            out.flush();

            // 3. Read SOCKS5 reply
            byte[] header = new byte[4];
            in.readFully(header);
            if (header[0] != 0x05 || header[1] != 0x00) {
                String reason = socksReplyToThai(header[1] & 0xFF);
                return new ProbeResult(false, -1, "เชื่อมต่อ OpenVPN ผ่าน SSH SOCKS5 ไม่สำเร็จ: " + reason, "REP=" + (header[1] & 0xFF));
            }
            // Drain bound address to leave stream clean
            int atyp = header[3] & 0xFF;
            if (atyp == 0x01) {
                in.skipBytes(6);
            } else if (atyp == 0x03) {
                int len = in.readUnsignedByte();
                in.skipBytes(len + 2);
            } else if (atyp == 0x04) {
                in.skipBytes(18);
            }

            long elapsed = System.currentTimeMillis() - start;
            return new ProbeResult(
                    true,
                    elapsed,
                    "เชื่อม OpenVPN ผ่าน SSH SOCKS5 สำเร็จ! (" + targetHost + ":" + targetPort + " • " + elapsed + " ms)",
                    "SOCKS5 CONNECT succeeded via " + sHost + ":" + socksPort
            );
        } catch (SocketTimeoutException e) {
            return new ProbeResult(false, -1, "หมดเวลาติดต่อ OpenVPN ผ่าน SSH SOCKS5 (" + sHost + ":" + socksPort + ")", e.toString());
        } catch (IOException e) {
            return new ProbeResult(false, -1, "SSH SOCKS5 ยังไม่พร้อมหรือเชื่อมปลายทางไม่ได้: " + e.getMessage(), e.toString());
        }
    }

    private static ProbeResult probeUdpHardReset(String host, int port, int timeoutMs) {
        long start = System.currentTimeMillis();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(timeoutMs);
            InetAddress address = InetAddress.getByName(host);

            // OpenVPN P_CONTROL_HARD_RESET_CLIENT_V2 packet (14 bytes)
            byte[] packet = new byte[14];
            packet[0] = (byte) ((7 << 3) | 0); // opcode 7 (HARD_RESET_CLIENT_V2), key_id 0
            byte[] sid = new byte[8];
            new SecureRandom().nextBytes(sid);
            System.arraycopy(sid, 0, packet, 1, 8);
            // bytes 9..13 remain 0 (hmac-less probe, msg_packet_id_array_len=0, msg_packet_id=0)

            DatagramPacket sendPkt = new DatagramPacket(packet, packet.length, address, port);
            socket.send(sendPkt);

            byte[] buf = new byte[1500];
            DatagramPacket recvPkt = new DatagramPacket(buf, buf.length);
            socket.receive(recvPkt);
            long elapsed = System.currentTimeMillis() - start;
            int opcode = (buf[0] & 0xFF) >> 3;
            return new ProbeResult(
                    true,
                    elapsed,
                    "เซิร์ฟเวอร์ OpenVPN UDP ตอบสนอง! (" + host + ":" + port + " • " + elapsed + " ms)",
                    "UDP opcode=" + opcode + ", bytes=" + recvPkt.getLength()
            );
        } catch (UnknownHostException e) {
            return new ProbeResult(false, -1, "ไม่พบโฮสต์ OpenVPN \"" + host + "\" (DNS ล้มเหลว)", e.toString());
        } catch (SocketTimeoutException e) {
            return new ProbeResult(false, -1, "OpenVPN UDP ไม่ตอบกลับ (อาจเปิด tls-auth/tls-crypt หรือถูกบล็อกพอร์ต)", e.toString());
        } catch (IOException e) {
            return new ProbeResult(false, -1, "ไม่สามารถทดสอบ OpenVPN UDP ได้: " + e.getMessage(), e.toString());
        }
    }

    private static String socksReplyToThai(int code) {
        switch (code) {
            case 1: return "ข้อผิดพลาดเซิร์ฟเวอร์ SOCKS";
            case 2: return "ถูกปฏิเสธตามกฎการเชื่อมต่อ";
            case 3: return "เข้าถึงเครือข่ายปลายทางไม่ได้";
            case 4: return "ไม่พบโฮสต์ปลายทาง";
            case 5: return "ปลายทางปฏิเสธการเชื่อมต่อ (พอร์ตอาจปิด)";
            case 6: return "TTL หมดอายุ";
            default: return "รหัสข้อผิดพลาด " + code;
        }
    }
}
