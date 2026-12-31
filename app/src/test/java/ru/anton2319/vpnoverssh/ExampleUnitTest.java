package ru.anton2319.vpnoverssh;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import ru.anton2319.vpnoverssh.data.SSHConnectionProfile;
import ru.anton2319.vpnoverssh.data.singleton.StatusInfo;
import ru.anton2319.vpnoverssh.utils.ServerConfigImporter;

import static org.junit.Assert.*;

public class ExampleUnitTest {
    @Test
    public void addition_isCorrect() {
        assertEquals(4, 2 + 2);
    }

    @Test
    public void testSshProfileCopyAsNew() {
        SSHConnectionProfile original = new SSHConnectionProfile(
                "128.199.200.1", 22, "root", SSHConnectionProfile.AuthenticationType.PASSWORD
        );
        original.setProfileName("Main-Server");
        original.setPassword("secret123");
        original.setConnectionMode("PAYLOAD");
        original.setPayloadUuid("payload-abc");

        SSHConnectionProfile copied = original.copyAsNew("New-Server-Backup");

        assertNotNull(copied.uuid);
        assertNotEquals(original.uuid, copied.uuid);
        assertEquals("New-Server-Backup", copied.getProfileName());
        assertEquals("128.199.200.1", copied.getServerIP());
        assertEquals(22, copied.getServerPort());
        assertEquals("root", copied.getUsername());
        assertEquals("secret123", copied.getPassword());
        assertEquals("PAYLOAD", copied.getConnectionMode());
        assertEquals("payload-abc", copied.getPayloadUuid());
    }

    @Test
    public void testSshProfileDefaultName() {
        SSHConnectionProfile p = new SSHConnectionProfile();
        p.setServerIP("1.2.3.4");
        p.setProfileName("");
        assertEquals("1.2.3.4", p.getProfileName());
    }

    @Test
    public void testServerConfigImporterSingleJson() {
        String json = "{\n" +
                "  \"profileName\": \"Fast-SG-01\",\n" +
                "  \"serverIP\": \"sg.vpnserver.com\",\n" +
                "  \"serverPort\": 443,\n" +
                "  \"username\": \"vpnuser\",\n" +
                "  \"password\": \"pass1234\",\n" +
                "  \"connectionMode\": \"DIRECT\"\n" +
                "}";

        List<SSHConnectionProfile> profiles = ServerConfigImporter.parseConfig(json);
        assertEquals(1, profiles.size());
        SSHConnectionProfile p = profiles.get(0);
        assertEquals("Fast-SG-01", p.getProfileName());
        assertEquals("sg.vpnserver.com", p.getServerIP());
        assertEquals(443, p.getServerPort());
        assertEquals("vpnuser", p.getUsername());
        assertEquals("pass1234", p.getPassword());
        assertEquals("DIRECT", p.getConnectionMode());
    }

    @Test
    public void testServerConfigImporterJsonArray() {
        String json = "[\n" +
                "  {\n" +
                "    \"profileName\": \"Server-1\",\n" +
                "    \"serverIP\": \"1.1.1.2\",\n" +
                "    \"serverPort\": 22,\n" +
                "    \"username\": \"user1\",\n" +
                "    \"password\": \"pw1\"\n" +
                "  },\n" +
                "  {\n" +
                "    \"profileName\": \"Server-2\",\n" +
                "    \"serverIP\": \"1.1.1.3\",\n" +
                "    \"serverPort\": 2222,\n" +
                "    \"username\": \"user2\",\n" +
                "    \"password\": \"pw2\"\n" +
                "  }\n" +
                "]";

        List<SSHConnectionProfile> profiles = ServerConfigImporter.parseConfig(json);
        assertEquals(2, profiles.size());
        assertEquals("Server-1", profiles.get(0).getProfileName());
        assertEquals(22, profiles.get(0).getServerPort());
        assertEquals("Server-2", profiles.get(1).getProfileName());
        assertEquals(2222, profiles.get(1).getServerPort());
    }

    @Test
    public void testServerConfigImporterSshUri() {
        String uri = "ssh://myuser:mypassword@ssh.myserver.net:2222#Thailand%20VIP";
        List<SSHConnectionProfile> profiles = ServerConfigImporter.parseConfig(uri);
        assertEquals(1, profiles.size());
        SSHConnectionProfile p = profiles.get(0);
        assertEquals("Thailand VIP", p.getProfileName());
        assertEquals("ssh.myserver.net", p.getServerIP());
        assertEquals(2222, p.getServerPort());
        assertEquals("myuser", p.getUsername());
        assertEquals("mypassword", p.getPassword());
    }

    @Test
    public void testServerConfigExportAndReimport() {
        List<SSHConnectionProfile> originalList = new ArrayList<>();
        SSHConnectionProfile p1 = new SSHConnectionProfile("test1.com", 22, "u1", SSHConnectionProfile.AuthenticationType.PASSWORD);
        p1.setProfileName("Export-Server-1");
        p1.setPassword("p1");
        originalList.add(p1);

        SSHConnectionProfile p2 = new SSHConnectionProfile("test2.com", 80, "u2", SSHConnectionProfile.AuthenticationType.PASSWORD);
        p2.setProfileName("Export-Server-2");
        p2.setPassword("p2");
        originalList.add(p2);

        String exportedJson = ServerConfigImporter.exportProfilesToJson(originalList);
        assertNotNull(exportedJson);
        assertTrue(exportedJson.contains("Export-Server-1"));
        assertTrue(exportedJson.contains("Export-Server-2"));

        List<SSHConnectionProfile> reimported = ServerConfigImporter.parseConfig(exportedJson);
        assertEquals(2, reimported.size());
        assertEquals("Export-Server-1", reimported.get(0).getProfileName());
        assertEquals("test1.com", reimported.get(0).getServerIP());
        assertEquals("Export-Server-2", reimported.get(1).getProfileName());
        assertEquals(80, reimported.get(1).getServerPort());
    }

    @Test
    public void testStatusInfoStateTransitions() {
        StatusInfo info = StatusInfo.getInstance();
        info.setState(StatusInfo.STATE_CONNECTING_SSH);
        assertEquals(StatusInfo.STATE_CONNECTING_SSH, info.getState());

        info.setLastError("Connection failed to test server", "SocketTimeoutException");
        assertEquals("Connection failed to test server", info.getLastErrorMessage());
        assertEquals("SocketTimeoutException", info.getLastErrorDetails());

        info.setState(StatusInfo.STATE_FAILED);
        assertEquals(StatusInfo.STATE_FAILED, info.getState());
        assertFalse(info.isActive());

        info.setState(StatusInfo.STATE_CONNECTED);
        assertEquals(StatusInfo.STATE_CONNECTED, info.getState());
        assertTrue(info.isActive());
    }
}