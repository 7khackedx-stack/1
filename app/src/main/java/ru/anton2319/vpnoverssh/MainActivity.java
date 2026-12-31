package ru.anton2319.vpnoverssh;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.VpnService;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.preference.PreferenceManager;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import ru.anton2319.vpnoverssh.data.OpenVpnProfile;
import ru.anton2319.vpnoverssh.data.PayloadProfile;
import ru.anton2319.vpnoverssh.data.SSHConnectionProfile;
import ru.anton2319.vpnoverssh.data.singleton.PortForward;
import ru.anton2319.vpnoverssh.data.singleton.SocksPersistent;
import ru.anton2319.vpnoverssh.data.singleton.StatusInfo;
import ru.anton2319.vpnoverssh.data.utils.OpenVpnProfileManager;
import ru.anton2319.vpnoverssh.data.utils.PayloadProfileManager;
import ru.anton2319.vpnoverssh.data.utils.SSHConnectionProfileManager;
import ru.anton2319.vpnoverssh.services.OpenVpnHelper;
import ru.anton2319.vpnoverssh.services.SocksProxyService;
import ru.anton2319.vpnoverssh.services.SshService;
import ru.anton2319.vpnoverssh.utils.ConnectionLogger;
import ru.anton2319.vpnoverssh.utils.OpenVpnConfigParser;
import ru.anton2319.vpnoverssh.utils.ServerConfigImporter;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "MainActivity";

    private DrawerLayout drawerLayout;
    private View viewScreenHome;
    private View viewScreenSsh;
    private View viewScreenPayloadList;
    private View viewScreenPayloadEdit;
    private View viewScreenConnecting;
    private View viewScreenSettings;
    private View viewScreenLogs;
    private View viewScreenOpenVpnEdit;

    private ImageView btnHeaderLeft;
    private TextView tvHeaderTitle;
    private ImageView btnHeaderShare;
    private ImageView btnHeaderTheme;
    private ImageView btnHeaderLog;
    private ImageView btnHeaderAdd;
    private ImageView btnHeaderSave;

    // Logging console views
    private TextView tvLogsCountBadge;
    private Button btnLogCopy;
    private Button btnLogClear;
    private android.widget.ScrollView scrollLogsConsole;
    private TextView tvLogsTerminalContent;
    private Button btnConnectingViewLog;

    // Bottom Navigation
    private LinearLayout navItemHome;
    private LinearLayout navItemPayload;
    private LinearLayout navItemSettings;
    private LinearLayout navItemMenu;
    private ImageView ivNavHome, ivNavPayload, ivNavSettings, ivNavMenu;
    private TextView tvNavHome, tvNavPayload, tvNavSettings, tvNavMenu;

    // Home views & Mode selector
    private static final String MODE_SSH_DIRECT = "SSH_DIRECT";
    private static final String MODE_SSH_PAYLOAD = "SSH_PAYLOAD";
    private static final String MODE_OPENVPN = "OPENVPN";
    private static final String MODE_SSH_OPENVPN = "SSH_OPENVPN";
    private static final String PREF_CONNECTION_MODE = "active_connection_mode";
    private static final String PREF_SSH_OVPN_PAYLOAD = "ssh_ovpn_use_payload";
    private static final String PREF_SELECTED_OVPN_UUID = "selected_openvpn_uuid";

    private View cardHomeServer;
    private View cardHomePayload;
    private View cardHomeOpenVpn;
    private TextView tabModeSshDirect;
    private TextView tabModeSshPayload;
    private TextView tabModeOpenVpn;
    private TextView tabModeSshOpenVpn;
    private android.widget.CheckBox cbSshOvpnUsePayload;
    private TextView tvHomeServerName;
    private TextView tvHomePayloadName;
    private TextView tvHomeOvpnBadge;
    private TextView tvHomeOvpnName;
    private TextView tvHomeOvpnSubtitle;
    private TextView tvSummaryProtocol;
    private TextView tvSummarySocks;
    private TextView tvSummaryOvpnEngine;
    private View layoutHomeOvpnQuickActions;
    private Button btnHomeOpenOvpnApp;
    private Button btnHomeViewOvpnConfig;
    private ImageView ivStatusIcon;
    private TextView tvStatusTitle;
    private TextView tvStatusDesc;
    private Button btnHomeConnect;

    // SSH screen views
    private TextView tvSshServerName;
    private TextView tvSshPayloadName;
    private TextView tvSshPayloadProxyDesc;
    private ImageView ivDirectSshRadio;
    private Button btnSshConnect;
    private boolean isDirectSsh = false;

    // Payload manager views
    private LinearLayout layoutPayloadItemsContainer;

    // Payload edit views
    private EditText etPayloadName;
    private EditText etPayloadDesc;
    private EditText etPayloadBody;
    private EditText etProxyHost;
    private EditText etProxyPort;
    private Button btnPayloadClear;
    private Button btnPayloadSave;
    private PayloadProfile currentEditingProfile = null;

    private static final int REQUEST_CODE_VPN_PREPARE = 0;
    private static final int REQUEST_CODE_IMPORT_JSON = 101;
    private static final int REQUEST_CODE_IMPORT_QR_IMAGE = 102;
    private static final int REQUEST_CODE_IMPORT_OVPN = 103;
    private static final int REQUEST_CODE_IMPORT_OVPN_TO_EDITOR = 104;

    // Server edit views
    private View viewScreenServerEdit;
    private EditText etServerName;
    private EditText etServerHost;
    private EditText etServerPort;
    private EditText etServerUser;
    private EditText etServerPassword;
    private LinearLayout rowServerModeDirect;
    private LinearLayout rowServerModePayload;
    private ImageView ivModeDirectRadio;
    private ImageView ivModePayloadRadio;
    private android.widget.Spinner spinnerServerPayloadChoice;
    private Button btnServerTestConnection;
    private TextView tvServerTestResult;
    private Button btnServerSave;
    private Button btnServerSaveAsNew;
    private Button btnServerClear;
    private Button btnServerDelete;
    private SSHConnectionProfile currentEditingServer = null;
    private boolean serverEditIsDirect = true;

    // OpenVPN edit views
    private Button btnOvpnEditImportFile;
    private Button btnOvpnEditPaste;
    private EditText etOvpnName;
    private EditText etOvpnRemote;
    private EditText etOvpnPort;
    private TextView btnOvpnProtoTcp;
    private TextView btnOvpnProtoUdp;
    private EditText etOvpnUser;
    private EditText etOvpnPassword;
    private android.widget.CheckBox cbOvpnUseSshProxy;
    private EditText etOvpnConfig;
    private Button btnOvpnTestConnection;
    private TextView tvOvpnTestResult;
    private Button btnOvpnSave;
    private Button btnOvpnExport;
    private Button btnOvpnOpenApp;
    private Button btnOvpnDelete;
    private OpenVpnProfile currentEditingOpenVpn = null;
    private String openVpnEditProtocol = "TCP";

    private Runnable connectionMonitorRunnable;
    private int connectionMonitorTicks = 0;

    // Connecting views
    private TextView tvConnectingHeading;
    private ImageView ivStepProxyStatus;
    private TextView tvStepProxyText;
    private ImageView ivStepSshStatus;
    private TextView tvStepSshText;
    private ImageView ivStepRoutingStatus;
    private TextView tvStepRoutingText;
    private Button btnConnectingCancel;

    // Settings views
    private EditText etSettingsDns;
    private EditText etSettingsForwarderPort;
    private Button btnSettingsApps;
    private Button btnSettingsSave;

    // Managers & State
    private SSHConnectionProfileManager sshManager;
    private PayloadProfileManager payloadManager;
    private OpenVpnProfileManager openVpnManager;
    private List<SSHConnectionProfile> sshProfileList = new ArrayList<>();
    private List<PayloadProfile> payloadProfileList = new ArrayList<>();
    private List<OpenVpnProfile> openVpnProfileList = new ArrayList<>();
    private SSHConnectionProfile selectedSshProfile;
    private PayloadProfile selectedPayloadProfile;
    private OpenVpnProfile selectedOpenVpnProfile;
    private String activeConnectionMode = MODE_SSH_DIRECT;
    private boolean sshOvpnUsePayload = false;

    private SharedPreferences sharedPreferences;
    private Intent vpnIntent;
    private Intent sshIntent;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int currentTab = 0; // 0: Home, 1: Payload, 2: Settings

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        sshManager = new SSHConnectionProfileManager(this);
        payloadManager = new PayloadProfileManager(this);
        openVpnManager = new OpenVpnProfileManager(this);
        activeConnectionMode = sharedPreferences.getString(PREF_CONNECTION_MODE, MODE_SSH_DIRECT);
        sshOvpnUsePayload = sharedPreferences.getBoolean(PREF_SSH_OVPN_PAYLOAD, false);
        isDirectSsh = MODE_SSH_DIRECT.equals(activeConnectionMode);

        if (StatusInfo.getInstance().getVpnIntent() == null) {
            StatusInfo.getInstance().setVpnIntent(new Intent(this, SocksProxyService.class));
        }
        if (StatusInfo.getInstance().getSshIntent() == null) {
            StatusInfo.getInstance().setSshIntent(new Intent(this, SshService.class));
        }
        vpnIntent = StatusInfo.getInstance().getVpnIntent();
        sshIntent = StatusInfo.getInstance().getSshIntent();

        initViews();
        loadData();
        setupNavigation();
        setupHomeEvents();
        setupSshEvents();
        setupPayloadEditEvents();
        setupServerEditEvents();
        setupOpenVpnEditEvents();
        setupConnectingEvents();
        setupSettingsEvents();
        setupDrawerEvents();
        setupLogEvents();
    }

    private void initViews() {
        drawerLayout = findViewById(R.id.drawer_layout);

        viewScreenHome = findViewById(R.id.view_screen_home);
        viewScreenSsh = findViewById(R.id.view_screen_ssh);
        viewScreenPayloadList = findViewById(R.id.view_screen_payload_list);
        viewScreenPayloadEdit = findViewById(R.id.view_screen_payload_edit);
        viewScreenServerEdit = findViewById(R.id.view_screen_server_edit);
        viewScreenConnecting = findViewById(R.id.view_screen_connecting);
        viewScreenSettings = findViewById(R.id.view_screen_settings);
        viewScreenLogs = findViewById(R.id.view_screen_logs);
        viewScreenOpenVpnEdit = findViewById(R.id.view_screen_openvpn_edit);

        btnHeaderLeft = findViewById(R.id.btn_header_left);
        tvHeaderTitle = findViewById(R.id.tv_header_title);
        btnHeaderShare = findViewById(R.id.btn_header_share);
        btnHeaderTheme = findViewById(R.id.btn_header_theme);
        btnHeaderLog = findViewById(R.id.btn_header_log);
        btnHeaderAdd = findViewById(R.id.btn_header_add);
        btnHeaderSave = findViewById(R.id.btn_header_save);

        // Logging console
        tvLogsCountBadge = findViewById(R.id.tv_logs_count_badge);
        btnLogCopy = findViewById(R.id.btn_log_copy);
        btnLogClear = findViewById(R.id.btn_log_clear);
        scrollLogsConsole = findViewById(R.id.scroll_logs_console);
        tvLogsTerminalContent = findViewById(R.id.tv_logs_terminal_content);
        btnConnectingViewLog = findViewById(R.id.btn_connecting_view_log);

        navItemHome = findViewById(R.id.nav_item_home);
        navItemPayload = findViewById(R.id.nav_item_payload);
        navItemSettings = findViewById(R.id.nav_item_settings);
        navItemMenu = findViewById(R.id.nav_item_menu);

        ivNavHome = findViewById(R.id.iv_nav_home);
        ivNavPayload = findViewById(R.id.iv_nav_payload);
        ivNavSettings = findViewById(R.id.iv_nav_settings);
        ivNavMenu = findViewById(R.id.iv_nav_menu);

        tvNavHome = findViewById(R.id.tv_nav_home);
        tvNavPayload = findViewById(R.id.tv_nav_payload);
        tvNavSettings = findViewById(R.id.tv_nav_settings);
        tvNavMenu = findViewById(R.id.tv_nav_menu);

        // Home
        cardHomeServer = findViewById(R.id.card_home_server);
        cardHomePayload = findViewById(R.id.card_home_payload);
        cardHomeOpenVpn = findViewById(R.id.card_home_openvpn);
        tabModeSshDirect = findViewById(R.id.tab_mode_ssh_direct);
        tabModeSshPayload = findViewById(R.id.tab_mode_ssh_payload);
        tabModeOpenVpn = findViewById(R.id.tab_mode_openvpn);
        tabModeSshOpenVpn = findViewById(R.id.tab_mode_ssh_openvpn);
        cbSshOvpnUsePayload = findViewById(R.id.cb_ssh_ovpn_use_payload);
        tvHomeServerName = findViewById(R.id.tv_home_server_name);
        tvHomePayloadName = findViewById(R.id.tv_home_payload_name);
        tvHomeOvpnBadge = findViewById(R.id.tv_home_ovpn_badge);
        tvHomeOvpnName = findViewById(R.id.tv_home_ovpn_name);
        tvHomeOvpnSubtitle = findViewById(R.id.tv_home_ovpn_subtitle);
        tvSummaryProtocol = findViewById(R.id.tv_summary_protocol);
        tvSummarySocks = findViewById(R.id.tv_summary_socks);
        tvSummaryOvpnEngine = findViewById(R.id.tv_summary_ovpn_engine);
        layoutHomeOvpnQuickActions = findViewById(R.id.layout_home_ovpn_quick_actions);
        btnHomeOpenOvpnApp = findViewById(R.id.btn_home_open_ovpn_app);
        btnHomeViewOvpnConfig = findViewById(R.id.btn_home_view_ovpn_config);
        ivStatusIcon = findViewById(R.id.iv_status_icon);
        tvStatusTitle = findViewById(R.id.tv_status_title);
        tvStatusDesc = findViewById(R.id.tv_status_desc);
        btnHomeConnect = findViewById(R.id.btn_home_connect);

        // SSH
        tvSshServerName = findViewById(R.id.tv_ssh_server_name);
        tvSshPayloadName = findViewById(R.id.tv_ssh_payload_name);
        tvSshPayloadProxyDesc = findViewById(R.id.tv_ssh_payload_proxy_desc);
        ivDirectSshRadio = findViewById(R.id.iv_direct_ssh_radio);
        btnSshConnect = findViewById(R.id.btn_ssh_connect);

        // Payload
        layoutPayloadItemsContainer = findViewById(R.id.layout_payload_items_container);
        etPayloadName = findViewById(R.id.et_payload_name);
        etPayloadDesc = findViewById(R.id.et_payload_desc);
        etPayloadBody = findViewById(R.id.et_payload_body);
        etProxyHost = findViewById(R.id.et_proxy_host);
        etProxyPort = findViewById(R.id.et_proxy_port);
        btnPayloadClear = findViewById(R.id.btn_payload_clear);
        btnPayloadSave = findViewById(R.id.btn_payload_save);

        // Server edit views
        etServerName = findViewById(R.id.et_server_name);
        etServerHost = findViewById(R.id.et_server_host);
        etServerPort = findViewById(R.id.et_server_port);
        etServerUser = findViewById(R.id.et_server_user);
        etServerPassword = findViewById(R.id.et_server_password);
        rowServerModeDirect = findViewById(R.id.row_server_mode_direct);
        rowServerModePayload = findViewById(R.id.row_server_mode_payload);
        ivModeDirectRadio = findViewById(R.id.iv_mode_direct_radio);
        ivModePayloadRadio = findViewById(R.id.iv_mode_payload_radio);
        spinnerServerPayloadChoice = findViewById(R.id.spinner_server_payload_choice);
        btnServerSave = findViewById(R.id.btn_server_save);
        btnServerSaveAsNew = findViewById(R.id.btn_server_save_as_new);
        btnServerClear = findViewById(R.id.btn_server_clear);
        btnServerDelete = findViewById(R.id.btn_server_delete);
        btnServerTestConnection = findViewById(R.id.btn_server_test_connection);
        tvServerTestResult = findViewById(R.id.tv_server_test_result);

        // OpenVPN edit views
        btnOvpnEditImportFile = findViewById(R.id.btn_ovpn_edit_import_file);
        btnOvpnEditPaste = findViewById(R.id.btn_ovpn_edit_paste);
        etOvpnName = findViewById(R.id.et_ovpn_name);
        etOvpnRemote = findViewById(R.id.et_ovpn_remote);
        etOvpnPort = findViewById(R.id.et_ovpn_port);
        btnOvpnProtoTcp = findViewById(R.id.btn_ovpn_proto_tcp);
        btnOvpnProtoUdp = findViewById(R.id.btn_ovpn_proto_udp);
        etOvpnUser = findViewById(R.id.et_ovpn_user);
        etOvpnPassword = findViewById(R.id.et_ovpn_password);
        cbOvpnUseSshProxy = findViewById(R.id.cb_ovpn_use_ssh_proxy);
        etOvpnConfig = findViewById(R.id.et_ovpn_config);
        btnOvpnTestConnection = findViewById(R.id.btn_ovpn_test_connection);
        tvOvpnTestResult = findViewById(R.id.tv_ovpn_test_result);
        btnOvpnSave = findViewById(R.id.btn_ovpn_save);
        btnOvpnExport = findViewById(R.id.btn_ovpn_export);
        btnOvpnOpenApp = findViewById(R.id.btn_ovpn_open_app);
        btnOvpnDelete = findViewById(R.id.btn_ovpn_delete);

        // Connecting
        tvConnectingHeading = findViewById(R.id.tv_connecting_heading);
        ivStepProxyStatus = findViewById(R.id.iv_step_proxy_status);
        tvStepProxyText = findViewById(R.id.tv_step_proxy_text);
        ivStepSshStatus = findViewById(R.id.iv_step_ssh_status);
        tvStepSshText = findViewById(R.id.tv_step_ssh_text);
        ivStepRoutingStatus = findViewById(R.id.iv_step_routing_status);
        tvStepRoutingText = findViewById(R.id.tv_step_routing_text);
        btnConnectingCancel = findViewById(R.id.btn_connecting_cancel);

        // Settings
        etSettingsDns = findViewById(R.id.et_settings_dns);
        etSettingsForwarderPort = findViewById(R.id.et_settings_forwarder_port);
        btnSettingsApps = findViewById(R.id.btn_settings_apps);
        btnSettingsSave = findViewById(R.id.btn_settings_save);
    }

    private void loadData() {
        sshProfileList = sshManager.loadProfiles();
        payloadProfileList = payloadManager.loadProfiles();
        openVpnProfileList = openVpnManager.loadProfiles();

        if (!sshProfileList.isEmpty() && selectedSshProfile == null) {
            selectedSshProfile = sshProfileList.get(0);
        } else if (!sshProfileList.isEmpty()) {
            boolean stillExists = false;
            for (SSHConnectionProfile p : sshProfileList) {
                if (p != null && selectedSshProfile.uuid.equals(p.uuid)) {
                    selectedSshProfile = p;
                    stillExists = true;
                    break;
                }
            }
            if (!stillExists) selectedSshProfile = sshProfileList.get(0);
        }

        if (!payloadProfileList.isEmpty() && selectedPayloadProfile == null) {
            selectedPayloadProfile = payloadProfileList.get(0);
        }

        String savedOvpnUuid = sharedPreferences.getString(PREF_SELECTED_OVPN_UUID, "");
        if (!openVpnProfileList.isEmpty()) {
            OpenVpnProfile matched = null;
            for (OpenVpnProfile p : openVpnProfileList) {
                if (p != null && savedOvpnUuid.equals(p.uuid)) {
                    matched = p;
                    break;
                }
            }
            selectedOpenVpnProfile = matched != null ? matched : openVpnProfileList.get(0);
        } else {
            selectedOpenVpnProfile = null;
        }

        updateHomeDisplays();
        updateSshDisplays();
        populatePayloadList();
        loadSettingsValues();
    }

    private int getForwarderPort() {
        try {
            int p = Integer.parseInt(sharedPreferences.getString("forwarder_port", "1080"));
            return (p >= 1 && p <= 65535) ? p : 1080;
        } catch (Exception e) {
            return 1080;
        }
    }

    private void applyConnectionMode(String mode) {
        activeConnectionMode = mode;
        isDirectSsh = MODE_SSH_DIRECT.equals(mode);
        sharedPreferences.edit().putString(PREF_CONNECTION_MODE, mode).apply();
        updateHomeDisplays();
    }

    private void styleModeTab(TextView tab, boolean active) {
        if (tab == null) return;
        tab.setBackgroundResource(active ? R.drawable.bg_mode_tab_active : R.drawable.bg_mode_tab_inactive);
        tab.setTextColor(getColor(active ? R.color.black : R.color.text_muted));
    }

    private void updateHomeDisplays() {
        if (selectedSshProfile != null) {
            tvHomeServerName.setText(selectedSshProfile.getProfileName());
            tvSshServerName.setText(selectedSshProfile.getProfileName());
        }
        if (selectedPayloadProfile != null) {
            tvHomePayloadName.setText(selectedPayloadProfile.name);
            tvSshPayloadName.setText(selectedPayloadProfile.name);
            tvSshPayloadProxyDesc.setText("Proxy: " + selectedPayloadProfile.proxyHost + ":" + selectedPayloadProfile.proxyPort);
        }

        // Update Mode Tabs
        boolean isSshDirect = MODE_SSH_DIRECT.equals(activeConnectionMode);
        boolean isSshPayload = MODE_SSH_PAYLOAD.equals(activeConnectionMode);
        boolean isOpenVpn = MODE_OPENVPN.equals(activeConnectionMode);
        boolean isSshOpenVpn = MODE_SSH_OPENVPN.equals(activeConnectionMode);

        styleModeTab(tabModeSshDirect, isSshDirect);
        styleModeTab(tabModeSshPayload, isSshPayload);
        styleModeTab(tabModeOpenVpn, isOpenVpn);
        styleModeTab(tabModeSshOpenVpn, isSshOpenVpn);

        if (cbSshOvpnUsePayload != null) {
            cbSshOvpnUsePayload.setVisibility(isSshOpenVpn ? View.VISIBLE : View.GONE);
            cbSshOvpnUsePayload.setChecked(sshOvpnUsePayload);
        }

        // Dynamic Card Visibility
        if (cardHomeServer != null) {
            cardHomeServer.setVisibility(isOpenVpn ? View.GONE : View.VISIBLE);
        }
        if (cardHomePayload != null) {
            boolean showPayload = isSshPayload || (isSshOpenVpn && sshOvpnUsePayload);
            cardHomePayload.setVisibility(showPayload ? View.VISIBLE : View.GONE);
        }
        if (cardHomeOpenVpn != null) {
            cardHomeOpenVpn.setVisibility((isOpenVpn || isSshOpenVpn) ? View.VISIBLE : View.GONE);
        }
        if (layoutHomeOvpnQuickActions != null) {
            layoutHomeOvpnQuickActions.setVisibility((isOpenVpn || isSshOpenVpn) ? View.VISIBLE : View.GONE);
        }

        // OpenVPN card content
        if (selectedOpenVpnProfile != null) {
            if (tvHomeOvpnName != null) tvHomeOvpnName.setText(selectedOpenVpnProfile.getDisplayName());
            if (tvHomeOvpnBadge != null) {
                tvHomeOvpnBadge.setText(isSshOpenVpn ? "TCP via SSH" : selectedOpenVpnProfile.protocol);
            }
            if (tvHomeOvpnSubtitle != null) {
                String sub = (selectedOpenVpnProfile.remoteHost != null ? selectedOpenVpnProfile.remoteHost : "?")
                        + ":" + selectedOpenVpnProfile.remotePort
                        + (isSshOpenVpn ? " • ผ่าน SOCKS5 :" + getForwarderPort() : " • เชื่อมตรง");
                tvHomeOvpnSubtitle.setText(sub);
            }
        } else {
            if (tvHomeOvpnName != null) tvHomeOvpnName.setText(R.string.openvpn_empty_select);
            if (tvHomeOvpnBadge != null) tvHomeOvpnBadge.setText(".OVPN");
            if (tvHomeOvpnSubtitle != null) tvHomeOvpnSubtitle.setText("รองรับนำเข้าไฟล์ .ovpn และเชื่อมผ่าน SSH SOCKS5");
        }

        // Summary panel below Connect button
        if (tvSummaryProtocol != null) {
            if (isSshDirect) tvSummaryProtocol.setText("SSH ตรง");
            else if (isSshPayload) tvSummaryProtocol.setText("SSH + Payload");
            else if (isOpenVpn) tvSummaryProtocol.setText("OpenVPN");
            else tvSummaryProtocol.setText(sshOvpnUsePayload ? "SSH+Payload+OVPN" : "SSH + OpenVPN");
        }
        if (tvSummarySocks != null) {
            tvSummarySocks.setText("127.0.0.1:" + getForwarderPort());
        }
        if (tvSummaryOvpnEngine != null) {
            String pkg = OpenVpnHelper.findInstalledOpenVpnPackage(this);
            if (pkg != null) {
                tvSummaryOvpnEngine.setText("ติดตั้งแล้ว");
                tvSummaryOvpnEngine.setTextColor(getColor(R.color.neon_green));
            } else {
                tvSummaryOvpnEngine.setText("โหมดตรวจเช็ก");
                tvSummaryOvpnEngine.setTextColor(getColor(R.color.text_muted));
            }
        }

        int state = StatusInfo.getInstance().getState();
        if (state == StatusInfo.STATE_OPENVPN_READY) {
            ivStatusIcon.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
            ivStatusIcon.setColorFilter(getColor(R.color.neon_green));
            tvStatusTitle.setText("OpenVPN พร้อมเชื่อมต่อ");
            tvStatusTitle.setTextColor(getColor(R.color.neon_green));
            tvStatusDesc.setText(isSshOpenVpn
                    ? "SSH Tunnel เปิดแล้ว • กด \"เปิดใน OpenVPN App\" เพื่อเริ่มอุโมงค์"
                    : "ตรวจสอบเซิร์ฟเวอร์ผ่านแล้ว • กด \"เปิดใน OpenVPN App\" เพื่อใช้งาน");
            btnHomeConnect.setText(R.string.btn_disconnect);
            btnSshConnect.setText(R.string.btn_disconnect);
        } else if (StatusInfo.getInstance().isActive() || state == StatusInfo.STATE_CONNECTED) {
            ivStatusIcon.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
            ivStatusIcon.setColorFilter(getColor(R.color.neon_green));
            tvStatusTitle.setText(R.string.status_connected);
            tvStatusTitle.setTextColor(getColor(R.color.neon_green));
            tvStatusDesc.setText(R.string.status_connected_desc);
            btnHomeConnect.setText(R.string.btn_disconnect);
            btnSshConnect.setText(R.string.btn_disconnect);
        } else if (state == StatusInfo.STATE_FAILED) {
            ivStatusIcon.setImageResource(R.drawable.ic_info_circle);
            ivStatusIcon.setColorFilter(0xFFFF4D4D);
            tvStatusTitle.setText("การเชื่อมต่อล้มเหลว");
            tvStatusTitle.setTextColor(0xFFFF4D4D);
            String err = StatusInfo.getInstance().getLastErrorMessage();
            tvStatusDesc.setText(!err.isEmpty() ? err : "เซิร์ฟเวอร์ไม่ตอบสนอง แตะเพื่อดูสาเหตุหรือแก้ไข");
            btnHomeConnect.setText("ลองใหม่อีกครั้ง / แก้ไข");
            btnSshConnect.setText("ลองใหม่อีกครั้ง / แก้ไข");
        } else {
            ivStatusIcon.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
            ivStatusIcon.setColorFilter(getColor(R.color.neon_green));
            tvStatusTitle.setText(R.string.status_ready);
            tvStatusTitle.setTextColor(getColor(R.color.neon_green));
            tvStatusDesc.setText(isOpenVpn
                    ? "พร้อมตรวจสอบและเชื่อมต่อโปรไฟล์ OpenVPN"
                    : (isSshOpenVpn ? "พร้อมเปิด SSH Tunnel และส่งต่อ OpenVPN" : getString(R.string.status_ready_desc)));
            btnHomeConnect.setText(R.string.btn_connect);
            btnSshConnect.setText(R.string.btn_connect);
        }
    }

    private void updateSshDisplays() {
        isDirectSsh = MODE_SSH_DIRECT.equals(activeConnectionMode);
        if (ivDirectSshRadio != null) {
            ivDirectSshRadio.setImageResource(isDirectSsh ? R.drawable.bg_radio_checked : R.drawable.bg_radio_unchecked);
        }
    }

    private void setupNavigation() {
        navItemHome.setOnClickListener(v -> showScreen(0));
        navItemPayload.setOnClickListener(v -> showScreen(1));
        navItemSettings.setOnClickListener(v -> showScreen(2));
        navItemMenu.setOnClickListener(v -> {
            if (drawerLayout.isDrawerOpen(GravityCompat.END)) {
                drawerLayout.closeDrawer(GravityCompat.END);
            } else {
                drawerLayout.openDrawer(GravityCompat.END);
            }
        });

        btnHeaderLeft.setOnClickListener(v -> {
            if (viewScreenServerEdit.getVisibility() == View.VISIBLE || viewScreenOpenVpnEdit.getVisibility() == View.VISIBLE) {
                showScreen(0); // Return to Home
            } else if (viewScreenPayloadEdit.getVisibility() == View.VISIBLE) {
                showScreen(1); // Return to Payload list
            } else if (viewScreenSsh.getVisibility() == View.VISIBLE || viewScreenConnecting.getVisibility() == View.VISIBLE) {
                showScreen(0); // Return to Home
            } else {
                showScreen(0);
            }
        });

        btnHeaderShare.setOnClickListener(v -> {
            Intent sendIntent = new Intent();
            sendIntent.setAction(Intent.ACTION_SEND);
            sendIntent.putExtra(Intent.EXTRA_TEXT, "godarmxvpn - VPN over SSH, Payload & OpenVPN Client");
            sendIntent.setType("text/plain");
            startActivity(Intent.createChooser(sendIntent, "แชร์ godarmxvpn"));
        });

        btnHeaderTheme.setOnClickListener(v -> {
            Toast.makeText(this, "ธีม Cyber Neon ปรับปรุงสีอัตโนมัติแล้ว", Toast.LENGTH_SHORT).show();
        });

        btnHeaderLog.setOnClickListener(v -> showScreen(6));

        btnHeaderAdd.setOnClickListener(v -> openPayloadEditor(null));
        btnHeaderSave.setOnClickListener(v -> {
            if (currentTab == 7) {
                saveServer(false);
            } else if (currentTab == 4) {
                saveCurrentPayload();
            } else if (currentTab == 8) {
                saveOpenVpnProfile();
            }
        });
    }

    private void showScreen(int screenIndex) {
        currentTab = screenIndex;
        viewScreenHome.setVisibility(screenIndex == 0 ? View.VISIBLE : View.GONE);
        viewScreenSsh.setVisibility(screenIndex == 3 ? View.VISIBLE : View.GONE);
        viewScreenPayloadList.setVisibility(screenIndex == 1 ? View.VISIBLE : View.GONE);
        viewScreenPayloadEdit.setVisibility(screenIndex == 4 ? View.VISIBLE : View.GONE);
        viewScreenConnecting.setVisibility(screenIndex == 5 ? View.VISIBLE : View.GONE);
        viewScreenSettings.setVisibility(screenIndex == 2 ? View.VISIBLE : View.GONE);
        viewScreenLogs.setVisibility(screenIndex == 6 ? View.VISIBLE : View.GONE);
        viewScreenServerEdit.setVisibility(screenIndex == 7 ? View.VISIBLE : View.GONE);
        viewScreenOpenVpnEdit.setVisibility(screenIndex == 8 ? View.VISIBLE : View.GONE);

        // Header actions visibility
        btnHeaderShare.setVisibility(screenIndex == 0 || screenIndex == 3 ? View.VISIBLE : View.GONE);
        btnHeaderTheme.setVisibility(screenIndex == 0 || screenIndex == 3 ? View.VISIBLE : View.GONE);
        btnHeaderLog.setVisibility(screenIndex == 6 ? View.GONE : View.VISIBLE);
        btnHeaderAdd.setVisibility(screenIndex == 1 ? View.VISIBLE : View.GONE);
        btnHeaderSave.setVisibility((screenIndex == 4 || screenIndex == 7 || screenIndex == 8) ? View.VISIBLE : View.GONE);

        // Reset bottom nav highlights
        int activeColor = getColor(R.color.neon_green);
        int inactiveColor = getColor(R.color.text_muted);

        ivNavHome.setColorFilter(screenIndex == 0 ? activeColor : inactiveColor);
        tvNavHome.setTextColor(screenIndex == 0 ? activeColor : inactiveColor);

        ivNavPayload.setColorFilter((screenIndex == 1 || screenIndex == 4) ? activeColor : inactiveColor);
        tvNavPayload.setTextColor((screenIndex == 1 || screenIndex == 4) ? activeColor : inactiveColor);

        ivNavSettings.setColorFilter(screenIndex == 2 ? activeColor : inactiveColor);
        tvNavSettings.setTextColor(screenIndex == 2 ? activeColor : inactiveColor);

        ivNavMenu.setColorFilter(inactiveColor);
        tvNavMenu.setTextColor(inactiveColor);

        switch (screenIndex) {
            case 0:
                tvHeaderTitle.setText(R.string.nav_home);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                updateHomeDisplays();
                break;
            case 1:
                tvHeaderTitle.setText(R.string.payload_manage_title);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                populatePayloadList();
                break;
            case 2:
                tvHeaderTitle.setText(R.string.nav_settings);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                break;
            case 3:
                tvHeaderTitle.setText(R.string.ssh_header_title);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                updateSshDisplays();
                break;
            case 4:
                tvHeaderTitle.setText(currentEditingProfile != null ? R.string.payload_edit_title : R.string.payload_add_title);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                break;
            case 5:
                tvHeaderTitle.setText(R.string.connecting_title);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                break;
            case 6:
                tvHeaderTitle.setText(R.string.log_view_title);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                renderAllLogs();
                break;
            case 7:
                tvHeaderTitle.setText(currentEditingServer != null ? R.string.server_edit_title : R.string.server_add_title);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                break;
            case 8:
                tvHeaderTitle.setText(currentEditingOpenVpn != null ? R.string.openvpn_edit_title : R.string.openvpn_add_title);
                btnHeaderLeft.setImageResource(R.drawable.ic_home_nav);
                break;
        }
    }

    private void setupHomeEvents() {
        cardHomeServer.setOnClickListener(v -> showServerPicker());
        cardHomePayload.setOnClickListener(v -> showPayloadPicker());
        cardHomeOpenVpn.setOnClickListener(v -> showOpenVpnPicker());

        tabModeSshDirect.setOnClickListener(v -> applyConnectionMode(MODE_SSH_DIRECT));
        tabModeSshPayload.setOnClickListener(v -> applyConnectionMode(MODE_SSH_PAYLOAD));
        tabModeOpenVpn.setOnClickListener(v -> applyConnectionMode(MODE_OPENVPN));
        tabModeSshOpenVpn.setOnClickListener(v -> applyConnectionMode(MODE_SSH_OPENVPN));

        cbSshOvpnUsePayload.setOnCheckedChangeListener((buttonView, isChecked) -> {
            sshOvpnUsePayload = isChecked;
            sharedPreferences.edit().putBoolean(PREF_SSH_OVPN_PAYLOAD, isChecked).apply();
            updateHomeDisplays();
        });

        btnHomeOpenOvpnApp.setOnClickListener(v -> launchSelectedOpenVpnExternal());
        btnHomeViewOvpnConfig.setOnClickListener(v -> showGeneratedOvpnConfigDialog());

        findViewById(R.id.card_home_status).setOnClickListener(v -> {
            if (StatusInfo.getInstance().getState() == StatusInfo.STATE_FAILED) {
                showConnectionFailedDialog(StatusInfo.getInstance().getLastErrorMessage());
            } else if (StatusInfo.getInstance().getState() == StatusInfo.STATE_OPENVPN_READY) {
                showOpenVpnReadyDialog(MODE_SSH_OPENVPN.equals(activeConnectionMode));
            }
        });

        btnHomeConnect.setOnClickListener(v -> {
            if (StatusInfo.getInstance().isActive()) {
                disconnectVpn();
            } else if (StatusInfo.getInstance().getState() == StatusInfo.STATE_FAILED) {
                boolean ovpnMode = MODE_OPENVPN.equals(activeConnectionMode);
                new AlertDialog.Builder(this)
                        .setTitle("สถานะการเชื่อมต่อ")
                        .setMessage("การเชื่อมต่อครั้งก่อนหน้าล้มเหลว: " + StatusInfo.getInstance().getLastErrorMessage() + "\n\nต้องการดำเนินการอย่างไร?")
                        .setPositiveButton("ลองเชื่อมต่อใหม่", (dialog, which) -> startConnectSequence())
                        .setNeutralButton(ovpnMode ? "แก้ไข OpenVPN" : "แก้ไขเซิร์ฟเวอร์", (dialog, which) -> {
                            if (ovpnMode) {
                                openOpenVpnEditor(selectedOpenVpnProfile);
                            } else if (selectedSshProfile != null) {
                                openServerEditor(selectedSshProfile);
                            } else {
                                showServerPicker();
                            }
                        })
                        .setNegativeButton("ยกเลิก", null)
                        .show();
            } else {
                startConnectSequence();
            }
        });
    }

    private void setupSshEvents() {
        findViewById(R.id.card_ssh_server).setOnClickListener(v -> showServerPicker());
        findViewById(R.id.card_ssh_payload).setOnClickListener(v -> showPayloadPicker());

        findViewById(R.id.row_direct_ssh_option).setOnClickListener(v -> {
            isDirectSsh = !isDirectSsh;
            ivDirectSshRadio.setImageResource(isDirectSsh ? R.drawable.bg_radio_checked : R.drawable.bg_radio_unchecked);
            if (selectedSshProfile != null) {
                selectedSshProfile.setConnectionMode(isDirectSsh ? "DIRECT" : "PAYLOAD");
                sshManager.saveProfile(selectedSshProfile);
            }
        });

        btnSshConnect.setOnClickListener(v -> {
            if (StatusInfo.getInstance().isActive()) {
                disconnectVpn();
            } else {
                startConnectSequence();
            }
        });
    }

    private void showServerPicker() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_select_server, null);
        dialog.setContentView(dialogView);

        LinearLayout itemsContainer = dialogView.findViewById(R.id.server_dialog_items_container);
        Button btnAddServer = dialogView.findViewById(R.id.btn_dialog_add_server);
        Button btnImportServer = dialogView.findViewById(R.id.btn_dialog_import_server);
        Button btnExportServer = dialogView.findViewById(R.id.btn_dialog_export_server);

        btnAddServer.setOnClickListener(v -> {
            dialog.dismiss();
            openServerEditor(null);
        });

        if (btnImportServer != null) {
            btnImportServer.setOnClickListener(v -> {
                dialog.dismiss();
                showImportOptionsDialog();
            });
        }

        if (btnExportServer != null) {
            btnExportServer.setOnClickListener(v -> {
                dialog.dismiss();
                showExportDialog();
            });
        }

        itemsContainer.removeAllViews();
        for (SSHConnectionProfile profile : sshProfileList) {
            View itemView = LayoutInflater.from(this).inflate(R.layout.item_server_card, itemsContainer, false);
            ImageView ivRadio = itemView.findViewById(R.id.iv_server_radio);
            ImageView ivFlag = itemView.findViewById(R.id.iv_server_flag);
            TextView tvName = itemView.findViewById(R.id.tv_server_item_name);
            TextView tvDetails = itemView.findViewById(R.id.tv_server_item_details);
            ImageView btnEdit = itemView.findViewById(R.id.btn_server_item_edit);
            ImageView btnDelete = itemView.findViewById(R.id.btn_server_item_delete);

            tvName.setText(profile.getProfileName());
            tvDetails.setText(profile.getServerIP() + ":" + profile.getServerPort() + " (" + profile.getUsername() + ")");

            boolean isSelected = selectedSshProfile != null && profile.uuid.equals(selectedSshProfile.uuid);
            ivRadio.setImageResource(isSelected ? R.drawable.bg_radio_checked : R.drawable.bg_radio_unchecked);

            itemView.setOnClickListener(v -> {
                selectedSshProfile = profile;
                updateHomeDisplays();
                updateSshDisplays();
                dialog.dismiss();
                Toast.makeText(MainActivity.this, "เลือกเซิร์ฟเวอร์: " + profile.getProfileName(), Toast.LENGTH_SHORT).show();
            });

            btnEdit.setOnClickListener(v -> {
                dialog.dismiss();
                openServerEditor(profile);
            });

            btnDelete.setOnClickListener(v -> {
                confirmDeleteServer(profile, dialog);
            });

            itemsContainer.addView(itemView);
        }

        dialog.show();
    }

    private void setupServerEditEvents() {
        rowServerModeDirect.setOnClickListener(v -> {
            serverEditIsDirect = true;
            ivModeDirectRadio.setImageResource(R.drawable.bg_radio_checked);
            ivModePayloadRadio.setImageResource(R.drawable.bg_radio_unchecked);
            spinnerServerPayloadChoice.setVisibility(View.GONE);
        });

        rowServerModePayload.setOnClickListener(v -> {
            serverEditIsDirect = false;
            ivModeDirectRadio.setImageResource(R.drawable.bg_radio_unchecked);
            ivModePayloadRadio.setImageResource(R.drawable.bg_radio_checked);
            spinnerServerPayloadChoice.setVisibility(View.VISIBLE);
        });

        if (btnServerTestConnection != null) {
            btnServerTestConnection.setOnClickListener(v -> testServerConnection());
        }
        btnServerSave.setOnClickListener(v -> saveServer(false));
        btnServerSaveAsNew.setOnClickListener(v -> saveServer(true));

        btnServerClear.setOnClickListener(v -> {
            etServerName.setText("");
            etServerHost.setText("");
            etServerPort.setText("22");
            etServerUser.setText("");
            etServerPassword.setText("");
            if (tvServerTestResult != null) tvServerTestResult.setVisibility(View.GONE);
        });

        btnServerDelete.setOnClickListener(v -> {
            if (currentEditingServer != null) {
                confirmDeleteServer(currentEditingServer, null);
            }
        });
    }

    private void openServerEditor(SSHConnectionProfile profile) {
        currentEditingServer = profile;
        payloadProfileList = payloadManager.loadProfiles();

        // Setup payload choice options
        List<String> payloadNames = new ArrayList<>();
        int selectedPayloadIndex = 0;
        for (int i = 0; i < payloadProfileList.size(); i++) {
            PayloadProfile p = payloadProfileList.get(i);
            payloadNames.add(p.name + " (" + p.proxyHost + ":" + p.proxyPort + ")");
            if (profile != null && profile.getPayloadUuid() != null && profile.getPayloadUuid().equals(p.uuid)) {
                selectedPayloadIndex = i;
            }
        }
        if (payloadNames.isEmpty()) {
            payloadNames.add("ไม่มี Payload (กรุณาสร้างในแท็บ Payload)");
        }
        android.widget.ArrayAdapter<String> spinnerAdapter = new android.widget.ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, payloadNames
        );
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerServerPayloadChoice.setAdapter(spinnerAdapter);
        if (selectedPayloadIndex < payloadNames.size()) {
            spinnerServerPayloadChoice.setSelection(selectedPayloadIndex);
        }

        if (profile != null) {
            etServerName.setText(profile.getProfileName());
            etServerHost.setText(profile.getServerIP());
            etServerPort.setText(String.valueOf(profile.getServerPort()));
            etServerUser.setText(profile.getUsername());
            etServerPassword.setText(profile.getPassword() != null ? profile.getPassword() : "");

            serverEditIsDirect = "DIRECT".equalsIgnoreCase(profile.getConnectionMode());
            ivModeDirectRadio.setImageResource(serverEditIsDirect ? R.drawable.bg_radio_checked : R.drawable.bg_radio_unchecked);
            ivModePayloadRadio.setImageResource(serverEditIsDirect ? R.drawable.bg_radio_unchecked : R.drawable.bg_radio_checked);
            spinnerServerPayloadChoice.setVisibility(serverEditIsDirect ? View.GONE : View.VISIBLE);

            btnServerDelete.setVisibility(View.VISIBLE);
            btnServerSave.setText(R.string.btn_save_changes);
        } else {
            etServerName.setText("");
            etServerHost.setText("");
            etServerPort.setText("22");
            etServerUser.setText("");
            etServerPassword.setText("");

            serverEditIsDirect = true;
            ivModeDirectRadio.setImageResource(R.drawable.bg_radio_checked);
            ivModePayloadRadio.setImageResource(R.drawable.bg_radio_unchecked);
            spinnerServerPayloadChoice.setVisibility(View.GONE);

            btnServerDelete.setVisibility(View.GONE);
            btnServerSave.setText(R.string.btn_save);
        }

        if (tvServerTestResult != null) {
            tvServerTestResult.setVisibility(View.GONE);
        }

        showScreen(7);
    }

    private void saveServer(boolean saveAsNew) {
        String name = etServerName.getText().toString().trim();
        String host = etServerHost.getText().toString().trim();
        String portStr = etServerPort.getText().toString().trim();
        String user = etServerUser.getText().toString().trim();
        String password = etServerPassword.getText().toString().trim();

        if (host.isEmpty()) {
            etServerHost.setError("กรุณากรอก SSH Host / IP");
            etServerHost.requestFocus();
            return;
        }

        if (user.isEmpty()) {
            etServerUser.setError("กรุณากรอก Username");
            etServerUser.requestFocus();
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portStr);
            if (port < 1 || port > 65535) port = 22;
        } catch (Exception e) {
            port = 22;
        }

        if (name.isEmpty()) {
            name = host;
        }

        String payloadUuid = null;
        if (!serverEditIsDirect && !payloadProfileList.isEmpty()) {
            int selectedIdx = spinnerServerPayloadChoice.getSelectedItemPosition();
            if (selectedIdx >= 0 && selectedIdx < payloadProfileList.size()) {
                payloadUuid = payloadProfileList.get(selectedIdx).uuid;
            }
        }

        SSHConnectionProfile target;
        if (saveAsNew || currentEditingServer == null) {
            target = new SSHConnectionProfile();
            target.uuid = UUID.randomUUID();
            if (saveAsNew && currentEditingServer != null && name.equals(currentEditingServer.getProfileName())) {
                name = name + " (ใหม่)";
            }
            target.setProfileName(name);
            target.setServerIP(host);
            target.setServerPort(port);
            target.setUsername(user);
            target.setPassword(password);
            target.setConnectionMode(serverEditIsDirect ? "DIRECT" : "PAYLOAD");
            target.setPayloadUuid(payloadUuid);
            target.setAuthenticationType(SSHConnectionProfile.AuthenticationType.PASSWORD);

            sshManager.saveProfile(target);
            selectedSshProfile = target;
            Toast.makeText(this, R.string.server_saved_as_new_toast, Toast.LENGTH_SHORT).show();
        } else {
            target = currentEditingServer;
            target.setProfileName(name);
            target.setServerIP(host);
            target.setServerPort(port);
            target.setUsername(user);
            target.setPassword(password);
            target.setConnectionMode(serverEditIsDirect ? "DIRECT" : "PAYLOAD");
            target.setPayloadUuid(payloadUuid);
            target.setAuthenticationType(SSHConnectionProfile.AuthenticationType.PASSWORD);

            sshManager.saveProfile(target);
            selectedSshProfile = target;
            Toast.makeText(this, R.string.server_saved_toast, Toast.LENGTH_SHORT).show();
        }

        sshProfileList = sshManager.loadProfiles();
        updateHomeDisplays();
        updateSshDisplays();
        showScreen(0);
    }

    private void confirmDeleteServer(SSHConnectionProfile profile, BottomSheetDialog parentDialog) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.btn_delete_server)
                .setMessage("ต้องการลบ \"" + profile.getProfileName() + "\" หรือไม่?")
                .setNegativeButton("ยกเลิก", null)
                .setPositiveButton("ลบ", (dialog, which) -> {
                    sshManager.deleteProfile(profile.uuid);
                    sshProfileList = sshManager.loadProfiles();

                    if (selectedSshProfile != null && profile.uuid.equals(selectedSshProfile.uuid)) {
                        selectedSshProfile = !sshProfileList.isEmpty() ? sshProfileList.get(0) : null;
                    }

                    updateHomeDisplays();
                    updateSshDisplays();

                    if (parentDialog != null) {
                        parentDialog.dismiss();
                        showServerPicker();
                    }

                    if (currentTab == 7) {
                        showScreen(0);
                    }

                    Toast.makeText(this, R.string.server_deleted_toast, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showPayloadPicker() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(0xFF0F1B13);
        content.setPadding(dp(20), dp(20), dp(20), dp(24));

        RelativeLayout header = new RelativeLayout(this);
        TextView title = new TextView(this);
        title.setText(R.string.payload_list);
        title.setTextColor(getColor(R.color.white));
        title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        header.addView(title);

        Button btnManage = new Button(this);
        btnManage.setText("จัดการ Payload");
        btnManage.setBackgroundResource(R.drawable.bg_button_connect);
        btnManage.setTextColor(getColor(R.color.white));
        btnManage.setTextSize(13);
        btnManage.setAllCaps(false);
        RelativeLayout.LayoutParams btnLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        btnLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        btnManage.setLayoutParams(btnLp);
        btnManage.setOnClickListener(v -> {
            dialog.dismiss();
            showScreen(1);
        });
        header.addView(btnManage);
        content.addView(header);

        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(1, dp(16)));
        content.addView(gap);

        for (PayloadProfile profile : payloadProfileList) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(16), dp(14), dp(16), dp(14));
            row.setBackgroundResource(R.drawable.bg_neon_card_subtle);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            row.setLayoutParams(lp);

            ImageView cube = new ImageView(this);
            cube.setImageResource(R.drawable.ic_cube_3d);
            cube.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
            row.addView(cube);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            infoLp.setMarginStart(dp(14));
            info.setLayoutParams(infoLp);

            TextView name = new TextView(this);
            name.setText(profile.name);
            name.setTextColor(getColor(R.color.white));
            name.setTextSize(16);
            name.setTypeface(null, android.graphics.Typeface.BOLD);
            info.addView(name);

            TextView proxy = new TextView(this);
            proxy.setText("Proxy: " + profile.proxyHost + ":" + profile.proxyPort);
            proxy.setTextColor(getColor(R.color.text_muted));
            proxy.setTextSize(13);
            info.addView(proxy);

            row.addView(info);

            ImageView radio = new ImageView(this);
            boolean isSelected = selectedPayloadProfile != null && profile.uuid.equals(selectedPayloadProfile.uuid);
            radio.setImageResource(isSelected ? R.drawable.bg_radio_checked : R.drawable.bg_radio_unchecked);
            radio.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
            row.addView(radio);

            row.setOnClickListener(v -> {
                selectedPayloadProfile = profile;
                if (selectedSshProfile != null) {
                    selectedSshProfile.setPayloadUuid(profile.uuid);
                    sshManager.saveProfile(selectedSshProfile);
                }
                updateHomeDisplays();
                updateSshDisplays();
                dialog.dismiss();
            });

            content.addView(row);
        }

        dialog.setContentView(content);
        dialog.show();
    }

    private void populatePayloadList() {
        layoutPayloadItemsContainer.removeAllViews();
        payloadProfileList = payloadManager.loadProfiles();

        for (PayloadProfile profile : payloadProfileList) {
            View itemView = LayoutInflater.from(this).inflate(R.layout.item_payload_card, layoutPayloadItemsContainer, false);
            ImageView ivRadio = itemView.findViewById(R.id.iv_payload_radio);
            TextView tvName = itemView.findViewById(R.id.tv_payload_item_name);
            TextView tvProxy = itemView.findViewById(R.id.tv_payload_item_proxy);
            ImageView btnEdit = itemView.findViewById(R.id.btn_payload_item_edit);
            ImageView btnDelete = itemView.findViewById(R.id.btn_payload_item_delete);

            tvName.setText(profile.name);
            tvProxy.setText("Proxy: " + profile.proxyHost + ":" + profile.proxyPort);

            boolean isSelected = selectedPayloadProfile != null && profile.uuid.equals(selectedPayloadProfile.uuid);
            ivRadio.setImageResource(isSelected ? R.drawable.bg_radio_checked : R.drawable.bg_radio_unchecked);

            itemView.setOnClickListener(v -> {
                selectedPayloadProfile = profile;
                if (selectedSshProfile != null) {
                    selectedSshProfile.setPayloadUuid(profile.uuid);
                    sshManager.saveProfile(selectedSshProfile);
                }
                updateHomeDisplays();
                populatePayloadList();
            });

            btnEdit.setOnClickListener(v -> openPayloadEditor(profile));

            btnDelete.setOnClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("ลบ Payload")
                        .setMessage("ต้องการลบ \"" + profile.name + "\" หรือไม่?")
                        .setNegativeButton("ยกเลิก", null)
                        .setPositiveButton("ลบ", (dialog, which) -> {
                            payloadManager.deleteProfile(profile.uuid);
                            if (selectedPayloadProfile != null && profile.uuid.equals(selectedPayloadProfile.uuid)) {
                                selectedPayloadProfile = null;
                            }
                            populatePayloadList();
                            updateHomeDisplays();
                        })
                        .show();
            });

            layoutPayloadItemsContainer.addView(itemView);
        }
    }

    private void openPayloadEditor(PayloadProfile profile) {
        currentEditingProfile = profile;
        if (profile != null) {
            etPayloadName.setText(profile.name);
            etPayloadDesc.setText(profile.description);
            etPayloadBody.setText(profile.payload);
            etProxyHost.setText(profile.proxyHost);
            etProxyPort.setText(String.valueOf(profile.proxyPort));
        } else {
            etPayloadName.setText("");
            etPayloadDesc.setText("");
            etPayloadBody.setText("CONNECT [host_port] HTTP/1.1[crlf]Host: [host_port][crlf]User-Agent: [ua][crlf]Connection: keep-alive[crlf][crlf]");
            etProxyHost.setText("");
            etProxyPort.setText("8080");
        }
        showScreen(4);
    }

    private void setupPayloadEditEvents() {
        btnPayloadClear.setOnClickListener(v -> {
            etPayloadName.setText("");
            etPayloadDesc.setText("");
            etPayloadBody.setText("");
            etProxyHost.setText("");
            etProxyPort.setText("");
        });

        btnPayloadSave.setOnClickListener(v -> saveCurrentPayload());
    }

    private void saveCurrentPayload() {
        String name = etPayloadName.getText().toString().trim();
        String desc = etPayloadDesc.getText().toString().trim();
        String body = etPayloadBody.getText().toString().trim();
        String host = etProxyHost.getText().toString().trim();
        String portStr = etProxyPort.getText().toString().trim();

        int port;
        try {
            port = Integer.parseInt(portStr);
        } catch (Exception e) {
            port = -1;
        }

        if (name.isEmpty() || body.isEmpty() || host.isEmpty() || port < 1 || port > 65535) {
            Toast.makeText(this, "กรุณากรอกชื่อ Payload, Body, Proxy Host และ Port ให้ถูกต้อง", Toast.LENGTH_LONG).show();
            return;
        }

        PayloadProfile profile = currentEditingProfile != null ? currentEditingProfile : new PayloadProfile();
        profile.name = name;
        profile.description = desc;
        profile.payload = body;
        profile.proxyHost = host;
        profile.proxyPort = port;

        if (payloadManager.saveProfile(profile)) {
            selectedPayloadProfile = profile;
            Toast.makeText(this, "บันทึก Payload สำเร็จแล้ว", Toast.LENGTH_SHORT).show();
            showScreen(1); // Return to Payload list
        } else {
            Toast.makeText(this, "บันทึกไม่สำเร็จ", Toast.LENGTH_LONG).show();
        }
    }

    private void setupConnectingEvents() {
        btnConnectingCancel.setOnClickListener(v -> {
            disconnectVpn();
            showScreen(0);
        });
        if (btnConnectingViewLog != null) {
            btnConnectingViewLog.setOnClickListener(v -> showScreen(6));
        }
    }

    private void testServerConnection() {
        String host = etServerHost.getText().toString().trim();
        String portStr = etServerPort.getText().toString().trim();
        if (host.isEmpty()) {
            etServerHost.setError("กรุณากรอก SSH Host / IP");
            etServerHost.requestFocus();
            return;
        }
        int parsedPort;
        try {
            parsedPort = Integer.parseInt(portStr);
            if (parsedPort < 1 || parsedPort > 65535) parsedPort = 22;
        } catch (Exception e) {
            parsedPort = 22;
        }
        final String targetHost = host;
        final int targetPort = parsedPort;

        tvServerTestResult.setVisibility(View.VISIBLE);
        tvServerTestResult.setTextColor(getColor(R.color.neon_green));
        tvServerTestResult.setText("⚡ กำลังทดสอบการเชื่อมต่อไปยัง " + targetHost + ":" + targetPort + "...");
        btnServerTestConnection.setEnabled(false);

        new Thread(() -> {
            long startTime = System.currentTimeMillis();
            String resultText;
            int resultColor;
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(targetHost, targetPort), 4000);
                long elapsed = System.currentTimeMillis() - startTime;
                resultText = "✅ เชื่อมต่อสำเร็จ! โฮสต์และพอร์ต " + targetPort + " เปิดให้บริการ (เวลา: " + elapsed + " ms)";
                resultColor = 0xFF00FF66;
            } catch (java.net.UnknownHostException e) {
                resultText = "❌ ไม่พบโฮสต์ \"" + targetHost + "\" (DNS Lookup ไม่พบชื่อนี้): ตรวจสอบชื่อโดเมนหรือ IP";
                resultColor = 0xFFFF4D4D;
            } catch (java.net.ConnectException e) {
                resultText = "⚠️ เซิร์ฟเวอร์ปฏิเสธการเชื่อมต่อ (Port " + targetPort + " ปิดหรือไม่ได้เปิด SSH): " + e.getMessage();
                resultColor = 0xFFFFB300;
            } catch (java.net.SocketTimeoutException e) {
                resultText = "⏱️ หมดเวลาเชื่อมต่อ (Timeout 4s): เซิร์ฟเวอร์ไม่ตอบสนอง";
                resultColor = 0xFFFFB300;
            } catch (Exception e) {
                resultText = "❌ การเชื่อมต่อล้มเหลว: " + e.getMessage();
                resultColor = 0xFFFF4D4D;
            }

            final String fText = resultText;
            final int fColor = resultColor;
            handler.post(() -> {
                btnServerTestConnection.setEnabled(true);
                tvServerTestResult.setText(fText);
                tvServerTestResult.setTextColor(fColor);
            });
        }).start();
    }

    private void showImportOptionsDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_import_server, null);
        dialog.setContentView(view);

        view.findViewById(R.id.btn_import_option_file).setOnClickListener(v -> {
            dialog.dismiss();
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            String[] mimeTypes = {"application/json", "text/plain", "text/*"};
            intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
            startActivityForResult(intent, REQUEST_CODE_IMPORT_JSON);
        });

        view.findViewById(R.id.btn_import_option_qr).setOnClickListener(v -> {
            dialog.dismiss();
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            startActivityForResult(intent, REQUEST_CODE_IMPORT_QR_IMAGE);
        });

        view.findViewById(R.id.btn_import_option_paste).setOnClickListener(v -> {
            dialog.dismiss();
            showPasteDialog();
        });

        dialog.show();
    }

    private void showPasteDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_paste_config, null);
        dialog.setContentView(view);

        EditText etContent = view.findViewById(R.id.et_paste_config_content);
        Button btnPaste = view.findViewById(R.id.btn_paste_from_clipboard);
        Button btnConfirm = view.findViewById(R.id.btn_paste_confirm_import);

        btnPaste.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClip().getItemCount() > 0) {
                CharSequence text = clipboard.getPrimaryClip().getItemAt(0).getText();
                if (text != null) {
                    etContent.setText(text.toString());
                    Toast.makeText(this, "วางข้อมูลจากคลิปบอร์ดแล้ว", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "คลิปบอร์ดว่างเปล่า", Toast.LENGTH_SHORT).show();
            }
        });

        btnConfirm.setOnClickListener(v -> {
            String raw = etContent.getText().toString().trim();
            if (raw.isEmpty()) {
                Toast.makeText(this, "กรุณากรอกหรือวางข้อมูลการตั้งค่าเซิร์ฟเวอร์", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            importServersFromRawText(raw);
        });

        dialog.show();
    }

    private void showExportDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_export_servers, null);
        dialog.setContentView(view);

        EditText etExport = view.findViewById(R.id.et_export_config_content);
        Button btnCopy = view.findViewById(R.id.btn_export_copy);
        Button btnShare = view.findViewById(R.id.btn_export_share);

        String json = ServerConfigImporter.exportProfilesToJson(sshProfileList);
        etExport.setText(json);

        btnCopy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                ClipData clip = ClipData.newPlainText("VPNoverSSH_Servers", json);
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, "คัดลอก JSON การตั้งค่าเซิร์ฟเวอร์แล้ว", Toast.LENGTH_SHORT).show();
            }
        });

        btnShare.setOnClickListener(v -> {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_SUBJECT, "godarmxvpn SSH Server Configurations");
            share.putExtra(Intent.EXTRA_TEXT, json);
            startActivity(Intent.createChooser(share, "แชร์การตั้งค่าเซิร์ฟเวอร์"));
        });

        dialog.show();
    }

    private void importServersFromRawText(String raw) {
        List<SSHConnectionProfile> imported = ServerConfigImporter.parseConfig(raw);
        if (imported.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("นำเข้าไม่สำเร็จ")
                    .setMessage("ไม่พบรูปแบบการตั้งค่าเซิร์ฟเวอร์ที่ถูกต้องในข้อมูลที่ระบุ\n\nรองรับ:\n• ไฟล์ JSON เซิร์ฟเวอร์\n• ลิงก์ ssh://user:password@host:port#Name\n• โค้ด QR ที่มี JSON หรือ SSH URL")
                    .setPositiveButton("ตกลง", null)
                    .show();
            return;
        }

        for (SSHConnectionProfile p : imported) {
            sshManager.saveProfile(p);
        }
        sshProfileList = sshManager.loadProfiles();
        selectedSshProfile = imported.get(0);
        updateHomeDisplays();
        updateSshDisplays();

        Toast.makeText(this, "นำเข้าเซิร์ฟเวอร์สำเร็จ " + imported.size() + " รายการ!", Toast.LENGTH_LONG).show();
        showServerPicker();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) return;

        if (requestCode == REQUEST_CODE_VPN_PREPARE) {
            startConnectSequence();
        } else if (requestCode == REQUEST_CODE_IMPORT_JSON && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                try (InputStream is = getContentResolver().openInputStream(uri);
                     BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    importServersFromRawText(sb.toString());
                } catch (Exception e) {
                    Log.e(TAG, "Error reading JSON file: " + e.getMessage());
                    Toast.makeText(this, "ไม่สามารถอ่านไฟล์ JSON ได้: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        } else if (requestCode == REQUEST_CODE_IMPORT_QR_IMAGE && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    Bitmap bitmap = BitmapFactory.decodeStream(is);
                    String decoded = ServerConfigImporter.decodeQrFromBitmap(bitmap);
                    if (decoded != null && !decoded.trim().isEmpty()) {
                        importServersFromRawText(decoded);
                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle("ไม่พบ QR Code")
                                .setMessage("ไม่สามารถถอดรหัส QR Code จากรูปภาพนี้ได้ กรุณาใช้รูปภาพที่คมชัด หรือใช้ฟังก์ชัน 'วางข้อความ' แทน")
                                .setPositiveButton("ตกลง", null)
                                .show();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error reading QR image: " + e.getMessage());
                    Toast.makeText(this, "ไม่สามารถประมวลผลรูปภาพได้: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        } else if ((requestCode == REQUEST_CODE_IMPORT_OVPN || requestCode == REQUEST_CODE_IMPORT_OVPN_TO_EDITOR) && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                try (InputStream is = getContentResolver().openInputStream(uri);
                     BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    String fileName = queryDisplayName(uri);
                    String rawOvpn = sb.toString();
                    if (requestCode == REQUEST_CODE_IMPORT_OVPN_TO_EDITOR) {
                        populateOpenVpnEditorFromRaw(rawOvpn, fileName);
                    } else {
                        importOpenVpnFromRaw(rawOvpn, fileName);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error reading .ovpn file: " + e.getMessage());
                    Toast.makeText(this, "ไม่สามารถอ่านไฟล์ .ovpn ได้: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        }
    }

    private void stopMonitoringConnection() {
        if (connectionMonitorRunnable != null) {
            handler.removeCallbacks(connectionMonitorRunnable);
            connectionMonitorRunnable = null;
        }
    }

    private void startConnectSequence() {
        if (MODE_OPENVPN.equals(activeConnectionMode)) {
            startOpenVpnConnectSequence(false);
            return;
        }
        if (MODE_SSH_OPENVPN.equals(activeConnectionMode)) {
            startOpenVpnConnectSequence(true);
            return;
        }

        if (selectedSshProfile == null) {
            Toast.makeText(this, "กรุณาเลือกหรือเพิ่มเซิร์ฟเวอร์ SSH ก่อน", Toast.LENGTH_LONG).show();
            showServerPicker();
            return;
        }

        String host = selectedSshProfile.getServerIP();
        if (host == null || host.trim().isEmpty()) {
            Toast.makeText(this, "เซิร์ฟเวอร์ไม่มี Host/IP กรุณาแก้ไขก่อนเชื่อมต่อ", Toast.LENGTH_LONG).show();
            openServerEditor(selectedSshProfile);
            return;
        }

        boolean usePayload = MODE_SSH_PAYLOAD.equals(activeConnectionMode);
        if (usePayload && selectedPayloadProfile == null) {
            Toast.makeText(this, "กรุณาเลือก Payload ก่อนเชื่อมต่อ", Toast.LENGTH_LONG).show();
            showPayloadPicker();
            return;
        }

        // Prepare VPN
        Intent intentPrepare = VpnService.prepare(this);
        if (intentPrepare != null) {
            startActivityForResult(intentPrepare, REQUEST_CODE_VPN_PREPARE);
            return;
        }

        // Reset state
        isDirectSsh = !usePayload;
        StatusInfo.getInstance().setActiveMode(activeConnectionMode);
        StatusInfo.getInstance().setLastError("", "");
        StatusInfo.getInstance().setState(usePayload ? StatusInfo.STATE_CONNECTING_PROXY : StatusInfo.STATE_CONNECTING_SSH);

        // Show Screen 5 Connecting UI
        showScreen(5);

        tvConnectingHeading.setText("กำลังเชื่อมต่อ SSH...");
        ivStepProxyStatus.setImageResource(R.drawable.bg_radio_unchecked);
        ivStepProxyStatus.setColorFilter(getColor(R.color.text_muted));
        tvStepProxyText.setTextColor(getColor(R.color.text_muted));
        if (!usePayload) {
            tvStepProxyText.setText("โหมด: SSH เชื่อมตรง (ไม่ใช้ Proxy)");
            ivStepProxyStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
            ivStepProxyStatus.setColorFilter(getColor(R.color.neon_green));
            tvStepProxyText.setTextColor(getColor(R.color.white));
        } else {
            tvStepProxyText.setText("กำลังเชื่อมต่อ HTTP Proxy Payload...");
        }

        ivStepSshStatus.setImageResource(R.drawable.bg_radio_unchecked);
        ivStepSshStatus.setColorFilter(getColor(R.color.text_muted));
        tvStepSshText.setText("กำลังเชื่อมต่อ SSH Server (" + selectedSshProfile.getServerIP() + ":" + selectedSshProfile.getServerPort() + ")...");
        tvStepSshText.setTextColor(getColor(R.color.text_muted));

        ivStepRoutingStatus.setImageResource(R.drawable.bg_radio_unchecked);
        ivStepRoutingStatus.setColorFilter(getColor(R.color.text_muted));
        tvStepRoutingText.setText("กำลังตั้งค่าอุโมงค์เครือข่าย VPN...");
        tvStepRoutingText.setTextColor(getColor(R.color.text_muted));

        // Launch backend services
        launchBackendVpn(usePayload, true);

        // Monitor progress in real-time
        stopMonitoringConnection();
        connectionMonitorTicks = 0;
        connectionMonitorRunnable = new Runnable() {
            @Override
            public void run() {
                int state = StatusInfo.getInstance().getState();
                boolean active = StatusInfo.getInstance().isActive();

                if (state == StatusInfo.STATE_CONNECTING_PROXY) {
                    tvConnectingHeading.setText("กำลังเชื่อมต่อ HTTP Proxy...");
                    tvStepProxyText.setTextColor(getColor(R.color.white));
                } else if (state == StatusInfo.STATE_CONNECTING_SSH) {
                    tvConnectingHeading.setText("กำลังเจรจา SSH Handshake...");
                    ivStepProxyStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                    ivStepProxyStatus.setColorFilter(getColor(R.color.neon_green));
                    tvStepProxyText.setTextColor(getColor(R.color.white));
                    tvStepSshText.setTextColor(getColor(R.color.white));
                } else if (state == StatusInfo.STATE_CONFIGURING_VPN) {
                    tvConnectingHeading.setText("กำลังตั้งค่าอุโมงค์ VPN...");
                    ivStepProxyStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                    ivStepProxyStatus.setColorFilter(getColor(R.color.neon_green));
                    ivStepSshStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                    ivStepSshStatus.setColorFilter(getColor(R.color.neon_green));
                    tvStepRoutingText.setTextColor(getColor(R.color.white));
                } else if (state == StatusInfo.STATE_CONNECTED && active) {
                    ivStepProxyStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                    ivStepProxyStatus.setColorFilter(getColor(R.color.neon_green));
                    ivStepSshStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                    ivStepSshStatus.setColorFilter(getColor(R.color.neon_green));
                    ivStepRoutingStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                    ivStepRoutingStatus.setColorFilter(getColor(R.color.neon_green));

                    stopMonitoringConnection();
                    handler.postDelayed(() -> {
                        showScreen(0);
                        updateHomeDisplays();
                        Toast.makeText(MainActivity.this, "เชื่อมต่อ SSH สำเร็จแล้ว!", Toast.LENGTH_SHORT).show();
                    }, 500);
                    return;
                } else if (state == StatusInfo.STATE_FAILED) {
                    stopMonitoringConnection();
                    showScreen(0);
                    updateHomeDisplays();
                    showConnectionFailedDialog(StatusInfo.getInstance().getLastErrorMessage());
                    return;
                }

                connectionMonitorTicks++;
                if (connectionMonitorTicks > 120) {
                    stopMonitoringConnection();
                    StatusInfo.getInstance().setState(StatusInfo.STATE_FAILED);
                    StatusInfo.getInstance().setLastError("หมดเวลาเชื่อมต่อ: เซิร์ฟเวอร์ไม่ตอบสนองภายใน 30 วินาที", "Timeout");
                    disconnectVpn();
                    showScreen(0);
                    updateHomeDisplays();
                    showConnectionFailedDialog("การเชื่อมต่อหมดเวลา (Timeout): ไม่สามารถติดต่อเซิร์ฟเวอร์ SSH ได้ กรุณาตรวจสอบว่าเซิร์ฟเวอร์ออนไลน์และพอร์ตถูกต้อง หรือทดสอบ Ping ในหน้าแก้ไขเซิร์ฟเวอร์");
                    return;
                }

                handler.postDelayed(this, 250);
            }
        };
        handler.post(connectionMonitorRunnable);
    }

    private void startOpenVpnConnectSequence(boolean chainWithSsh) {
        if (selectedOpenVpnProfile == null) {
            Toast.makeText(this, "กรุณานำเข้าหรือเลือกโปรไฟล์ OpenVPN (.ovpn) ก่อน", Toast.LENGTH_LONG).show();
            showOpenVpnPicker();
            return;
        }
        List<String> issues = OpenVpnConfigParser.validate(selectedOpenVpnProfile, chainWithSsh);
        if (!issues.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("คอนฟิก OpenVPN ไม่สมบูรณ์")
                    .setMessage(android.text.TextUtils.join("\n• ", issues))
                    .setPositiveButton("แก้ไขโปรไฟล์", (d, w) -> openOpenVpnEditor(selectedOpenVpnProfile))
                    .setNegativeButton("ปิด", null)
                    .show();
            return;
        }

        if (chainWithSsh) {
            if (selectedSshProfile == null) {
                Toast.makeText(this, "กรุณาเลือกเซิร์ฟเวอร์ SSH สำหรับเชื่อมกับ OpenVPN", Toast.LENGTH_LONG).show();
                showServerPicker();
                return;
            }
            if (sshOvpnUsePayload && selectedPayloadProfile == null) {
                Toast.makeText(this, "กรุณาเลือก Payload ก่อนเชื่อมต่อ", Toast.LENGTH_LONG).show();
                showPayloadPicker();
                return;
            }
        }

        final int socksPort = getForwarderPort();
        StatusInfo.getInstance().setActiveMode(chainWithSsh ? MODE_SSH_OPENVPN : MODE_OPENVPN);
        StatusInfo.getInstance().setLastError("", "");
        showScreen(5);

        ivStepProxyStatus.setImageResource(R.drawable.bg_radio_unchecked);
        ivStepProxyStatus.setColorFilter(getColor(R.color.text_muted));
        ivStepSshStatus.setImageResource(R.drawable.bg_radio_unchecked);
        ivStepSshStatus.setColorFilter(getColor(R.color.text_muted));
        ivStepRoutingStatus.setImageResource(R.drawable.bg_radio_unchecked);
        ivStepRoutingStatus.setColorFilter(getColor(R.color.text_muted));

        if (!chainWithSsh) {
            tvConnectingHeading.setText("กำลังตรวจสอบ OpenVPN...");
            tvStepProxyText.setText("ตรวจสอบคอนฟิก .ovpn: " + selectedOpenVpnProfile.getDisplayName());
            tvStepProxyText.setTextColor(getColor(R.color.white));
            ivStepProxyStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
            ivStepProxyStatus.setColorFilter(getColor(R.color.neon_green));

            tvStepSshText.setText("กำลังทดสอบ Handshake ไปยัง " + selectedOpenVpnProfile.remoteHost + ":" + selectedOpenVpnProfile.remotePort + " (" + selectedOpenVpnProfile.protocol + ")...");
            tvStepSshText.setTextColor(getColor(R.color.white));
            tvStepRoutingText.setText("เตรียมไฟล์ .ovpn สำหรับเปิดในแอป OpenVPN");
            tvStepRoutingText.setTextColor(getColor(R.color.text_muted));

            StatusInfo.getInstance().setState(StatusInfo.STATE_CONNECTING_OPENVPN);
            ConnectionLogger.getInstance().info("เริ่มตรวจสอบ OpenVPN: " + selectedOpenVpnProfile.remoteHost + ":" + selectedOpenVpnProfile.remotePort + " (" + selectedOpenVpnProfile.protocol + ")");

            new Thread(() -> {
                OpenVpnConfigParser.ProbeResult probe = OpenVpnConfigParser.probeOpenVpnServer(
                        selectedOpenVpnProfile.remoteHost,
                        selectedOpenVpnProfile.remotePort,
                        selectedOpenVpnProfile.protocol,
                        false,
                        "127.0.0.1",
                        socksPort,
                        6000
                );
                handler.post(() -> {
                    if (StatusInfo.getInstance().getState() == StatusInfo.STATE_DISCONNECTED) return;
                    if (probe.reachable) {
                        ConnectionLogger.getInstance().success(probe.message);
                        ivStepSshStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                        ivStepSshStatus.setColorFilter(getColor(R.color.neon_green));
                        ivStepRoutingStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                        ivStepRoutingStatus.setColorFilter(getColor(R.color.neon_green));
                        tvStepRoutingText.setTextColor(getColor(R.color.white));

                        StatusInfo.getInstance().setState(StatusInfo.STATE_OPENVPN_READY);
                        showScreen(0);
                        updateHomeDisplays();
                        showOpenVpnReadyDialog(false);
                    } else {
                        ConnectionLogger.getInstance().error(probe.message);
                        StatusInfo.getInstance().setLastError(probe.message, probe.detail);
                        StatusInfo.getInstance().setState(StatusInfo.STATE_FAILED);
                        showScreen(0);
                        updateHomeDisplays();
                        showConnectionFailedDialog(probe.message);
                    }
                });
            }, "OpenVPN-Probe").start();
            return;
        }

        // SSH + OpenVPN Chaining Flow
        tvConnectingHeading.setText("กำลังเชื่อมต่อ SSH + OpenVPN...");
        tvStepProxyText.setText("ขั้นที่ 1: เชื่อมต่อ SSH Tunnel (" + selectedSshProfile.getServerIP() + ":" + selectedSshProfile.getServerPort() + ")");
        tvStepProxyText.setTextColor(getColor(R.color.white));
        tvStepSshText.setText("ขั้นที่ 2: ทดสอบเชื่อม OpenVPN ผ่าน SSH SOCKS5 (:" + socksPort + ")");
        tvStepSshText.setTextColor(getColor(R.color.text_muted));
        tvStepRoutingText.setText("ขั้นที่ 3: สร้างคอนฟิก OpenVPN Chained พร้อมใช้งาน");
        tvStepRoutingText.setTextColor(getColor(R.color.text_muted));

        StatusInfo.getInstance().setState(sshOvpnUsePayload ? StatusInfo.STATE_CONNECTING_PROXY : StatusInfo.STATE_CONNECTING_SSH);
        ConnectionLogger.getInstance().info("เริ่มโหมด SSH + OpenVPN Chaining (Local SOCKS5 :" + socksPort + ")");

        // Start only SshService (do NOT start tun2socks VpnService so OpenVPN app can own the TUN interface)
        launchBackendVpn(sshOvpnUsePayload, false);

        stopMonitoringConnection();
        connectionMonitorTicks = 0;
        connectionMonitorRunnable = new Runnable() {
            @Override
            public void run() {
                int state = StatusInfo.getInstance().getState();
                if (state == StatusInfo.STATE_CONNECTED) {
                    stopMonitoringConnection();
                    ivStepProxyStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                    ivStepProxyStatus.setColorFilter(getColor(R.color.neon_green));
                    tvStepSshText.setTextColor(getColor(R.color.white));
                    tvConnectingHeading.setText("กำลังทดสอบ OpenVPN ผ่าน SSH...");
                    StatusInfo.getInstance().setState(StatusInfo.STATE_CONNECTING_OPENVPN);

                    new Thread(() -> {
                        OpenVpnConfigParser.ProbeResult probe = OpenVpnConfigParser.probeOpenVpnServer(
                                selectedOpenVpnProfile.remoteHost,
                                selectedOpenVpnProfile.remotePort,
                                "TCP",
                                true,
                                "127.0.0.1",
                                socksPort,
                                7000
                        );
                        handler.post(() -> {
                            if (StatusInfo.getInstance().getState() == StatusInfo.STATE_DISCONNECTED) return;
                            if (probe.reachable) {
                                ConnectionLogger.getInstance().success(probe.message);
                                ivStepSshStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                                ivStepSshStatus.setColorFilter(getColor(R.color.neon_green));
                                ivStepRoutingStatus.setImageResource(R.drawable.check_circle_fill0_wght400_grad0_opsz24);
                                ivStepRoutingStatus.setColorFilter(getColor(R.color.neon_green));
                                tvStepRoutingText.setTextColor(getColor(R.color.white));

                                StatusInfo.getInstance().setState(StatusInfo.STATE_OPENVPN_READY);
                                showScreen(0);
                                updateHomeDisplays();
                                showOpenVpnReadyDialog(true);
                            } else {
                                ConnectionLogger.getInstance().warn(probe.message);
                                StatusInfo.getInstance().setLastError(probe.message, probe.detail);
                                StatusInfo.getInstance().setState(StatusInfo.STATE_OPENVPN_READY);
                                showScreen(0);
                                updateHomeDisplays();
                                new AlertDialog.Builder(MainActivity.this)
                                        .setTitle("SSH Tunnel เชื่อมต่อแล้ว แต่ OpenVPN ยังไม่ตอบกลับ")
                                        .setMessage(probe.message + "\n\nคุณยังสามารถกด \"เปิดใน OpenVPN App\" เพื่อทดลองเชื่อมไฟล์ .ovpn Chained ได้ หรือเช็กพอร์ต/โฮสต์ OpenVPN อีกครั้ง")
                                        .setPositiveButton("เปิดใน OpenVPN App", (d, w) -> launchSelectedOpenVpnExternal())
                                        .setNeutralButton("ดูบันทึก Log", (d, w) -> showScreen(6))
                                        .setNegativeButton("ปิด", null)
                                        .show();
                            }
                        });
                    }, "SSH-OVPN-Probe").start();
                    return;
                } else if (state == StatusInfo.STATE_FAILED) {
                    stopMonitoringConnection();
                    showScreen(0);
                    updateHomeDisplays();
                    showConnectionFailedDialog(StatusInfo.getInstance().getLastErrorMessage());
                    return;
                }

                connectionMonitorTicks++;
                if (connectionMonitorTicks > 120) {
                    stopMonitoringConnection();
                    StatusInfo.getInstance().setState(StatusInfo.STATE_FAILED);
                    StatusInfo.getInstance().setLastError("หมดเวลาเชื่อมต่อ SSH Tunnel สำหรับ OpenVPN", "Timeout");
                    disconnectVpn();
                    showScreen(0);
                    updateHomeDisplays();
                    showConnectionFailedDialog("หมดเวลาเชื่อมต่อ SSH Tunnel กรุณาตรวจสอบเซิร์ฟเวอร์ SSH");
                    return;
                }

                handler.postDelayed(this, 250);
            }
        };
        handler.post(connectionMonitorRunnable);
    }

    private void showConnectionFailedDialog(String errorMessage) {
        boolean isOpenVpnOnly = MODE_OPENVPN.equals(activeConnectionMode);
        new AlertDialog.Builder(this)
                .setTitle(isOpenVpnOnly ? "การตรวจสอบ OpenVPN ล้มเหลว" : "การเชื่อมต่อล้มเหลว")
                .setMessage(errorMessage + (isOpenVpnOnly
                        ? "\n\n💡 คำแนะนำ: ตรวจสอบไฟล์ .ovpn, Remote Host/Port, หรือเปลี่ยนเป็นโหมด SSH+OVPN เพื่อเชื่อมผ่านอุโมงค์ SSH"
                        : "\n\n💡 คำแนะนำ: แก้ไขเซิร์ฟเวอร์เพื่อใส่ IP/Host และ Port ที่เปิดใช้งานจริง หรือนำเข้าการตั้งค่าจากไฟล์ JSON / QR Code"))
                .setPositiveButton(isOpenVpnOnly ? "แก้ไข OpenVPN" : "แก้ไขเซิร์ฟเวอร์", (dialog, which) -> {
                    if (isOpenVpnOnly) {
                        openOpenVpnEditor(selectedOpenVpnProfile);
                    } else if (selectedSshProfile != null) {
                        openServerEditor(selectedSshProfile);
                    } else {
                        showServerPicker();
                    }
                })
                .setNeutralButton("ดูบันทึก Log", (dialog, which) -> showScreen(6))
                .setNegativeButton("ปิด", null)
                .show();
    }

    private void launchBackendVpn(boolean usePayload, boolean startTunVpnService) {
        try {
            sshIntent.putExtra("user", selectedSshProfile.getUsername());
            sshIntent.putExtra("password", selectedSshProfile.getPassword());
            if (selectedSshProfile.getPrivateKey() != null && !selectedSshProfile.getPrivateKey().isEmpty()) {
                sshIntent.putExtra("privateKey", selectedSshProfile.getPrivateKey());
            }
            sshIntent.putExtra("connectionMode", usePayload ? "PAYLOAD" : "DIRECT");
            sshIntent.putExtra("payloadUuid", usePayload && selectedPayloadProfile != null ? selectedPayloadProfile.uuid : null);
            sshIntent.putExtra("hostname", selectedSshProfile.getServerIP());
            sshIntent.putExtra("port", String.valueOf(selectedSshProfile.getServerPort()));
            startService(sshIntent);

            if (startTunVpnService) {
                vpnIntent.putExtra("socksPort", getForwarderPort());
                startService(vpnIntent);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error starting VPN: ", e);
            StatusInfo.getInstance().setActive(false);
            StatusInfo.getInstance().setState(StatusInfo.STATE_FAILED);
            StatusInfo.getInstance().setLastError("ไม่สามารถเริ่มการทำงานของ Service: " + e.getMessage(), e.toString());
            updateHomeDisplays();
        }
    }

    private void disconnectVpn() {
        stopMonitoringConnection();
        StatusInfo.getInstance().setActive(false);
        StatusInfo.getInstance().setState(StatusInfo.STATE_DISCONNECTED);
        Thread vpnThread = SocksPersistent.getInstance().getVpnThread();
        if (vpnThread != null) {
            vpnThread.interrupt();
        }
        stopService(sshIntent);
        stopService(vpnIntent);
        updateHomeDisplays();
        Toast.makeText(this, "ยกเลิกการเชื่อมต่อแล้ว", Toast.LENGTH_SHORT).show();
    }

    private void setupSettingsEvents() {
        btnSettingsApps.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, SettingsActivity.class));
        });

        btnSettingsSave.setOnClickListener(v -> {
            String dns = etSettingsDns.getText().toString().trim();
            String port = etSettingsForwarderPort.getText().toString().trim();

            sharedPreferences.edit()
                    .putString("dns_resolver_ip", dns.isEmpty() ? "1.1.1.1" : dns)
                    .putString("forwarder_port", port.isEmpty() ? "1080" : port)
                    .apply();

            Toast.makeText(this, "บันทึกการตั้งค่าแล้ว", Toast.LENGTH_SHORT).show();
            showScreen(0);
        });
    }

    private void loadSettingsValues() {
        etSettingsDns.setText(sharedPreferences.getString("dns_resolver_ip", "1.1.1.1"));
        etSettingsForwarderPort.setText(sharedPreferences.getString("forwarder_port", "1080"));
    }

    private void setupDrawerEvents() {
        findViewById(R.id.drawer_item_home).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            showScreen(0);
        });

        findViewById(R.id.drawer_item_servers).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            showServerPicker();
        });

        View drawerOpenVpn = findViewById(R.id.drawer_item_openvpn);
        if (drawerOpenVpn != null) {
            drawerOpenVpn.setOnClickListener(v -> {
                drawerLayout.closeDrawer(GravityCompat.END);
                showOpenVpnPicker();
            });
        }

        findViewById(R.id.drawer_item_payload).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            showScreen(1);
        });

        findViewById(R.id.drawer_item_settings).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            showScreen(2);
        });

        findViewById(R.id.drawer_item_logs).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            showScreen(6);
        });

        findViewById(R.id.drawer_item_guide).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            showUserGuideDialog();
        });

        findViewById(R.id.drawer_item_about).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            showAboutDialog();
        });

        findViewById(R.id.drawer_item_exit).setOnClickListener(v -> {
            drawerLayout.closeDrawer(GravityCompat.END);
            if (StatusInfo.getInstance().isActive()) {
                disconnectVpn();
            }
            finishAffinity();
        });
    }

    private void setupLogEvents() {
        btnLogCopy.setOnClickListener(v -> {
            String all = ru.anton2319.vpnoverssh.utils.ConnectionLogger.getInstance().getAllLogsAsText();
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            android.content.ClipData clip = android.content.ClipData.newPlainText("godarmxvpn Logs", all);
            if (clipboard != null) {
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, R.string.log_copied_toast, Toast.LENGTH_SHORT).show();
            }
        });

        btnLogClear.setOnClickListener(v -> {
            ru.anton2319.vpnoverssh.utils.ConnectionLogger.getInstance().clear();
        });

        ru.anton2319.vpnoverssh.utils.ConnectionLogger.getInstance().addListener(new ru.anton2319.vpnoverssh.utils.ConnectionLogger.LogListener() {
            @Override
            public void onNewLog(ru.anton2319.vpnoverssh.utils.ConnectionLogger.LogEntry entry) {
                if (viewScreenLogs != null && viewScreenLogs.getVisibility() == View.VISIBLE) {
                    appendLogEntry(entry);
                }
            }

            @Override
            public void onLogsCleared() {
                if (viewScreenLogs != null && viewScreenLogs.getVisibility() == View.VISIBLE) {
                    renderAllLogs();
                }
            }
        });
    }

    private void renderAllLogs() {
        List<ru.anton2319.vpnoverssh.utils.ConnectionLogger.LogEntry> list = ru.anton2319.vpnoverssh.utils.ConnectionLogger.getInstance().getLogs();
        tvLogsCountBadge.setText(list.size() + " รายการ");
        if (list.isEmpty()) {
            tvLogsTerminalContent.setText(R.string.log_empty);
            return;
        }

        android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder();
        for (ru.anton2319.vpnoverssh.utils.ConnectionLogger.LogEntry e : list) {
            formatLogEntry(ssb, e);
        }
        tvLogsTerminalContent.setText(ssb);
        scrollLogsConsole.post(() -> scrollLogsConsole.fullScroll(View.FOCUS_DOWN));
    }

    private void appendLogEntry(ru.anton2319.vpnoverssh.utils.ConnectionLogger.LogEntry entry) {
        CharSequence current = tvLogsTerminalContent.getText();
        android.text.SpannableStringBuilder ssb;
        if (current.toString().equals(getString(R.string.log_empty))) {
            ssb = new android.text.SpannableStringBuilder();
        } else {
            ssb = new android.text.SpannableStringBuilder(current);
        }
        formatLogEntry(ssb, entry);
        tvLogsTerminalContent.setText(ssb);
        tvLogsCountBadge.setText(ru.anton2319.vpnoverssh.utils.ConnectionLogger.getInstance().getLogs().size() + " รายการ");
        scrollLogsConsole.post(() -> scrollLogsConsole.fullScroll(View.FOCUS_DOWN));
    }

    private void formatLogEntry(android.text.SpannableStringBuilder ssb, ru.anton2319.vpnoverssh.utils.ConnectionLogger.LogEntry entry) {
        int start = ssb.length();
        ssb.append("[").append(entry.timeString).append("] ");
        ssb.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.text_muted)), start, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        int tagStart = ssb.length();
        ssb.append("[").append(entry.level.name()).append("] ");
        int tagColor;
        switch (entry.level) {
            case SUCCESS:
                tagColor = getColor(R.color.neon_green);
                break;
            case WARN:
                tagColor = getColor(R.color.logo_gold);
                break;
            case ERROR:
                tagColor = 0xFFFF5252;
                break;
            case INFO:
            default:
                tagColor = 0xFF38BDF8;
                break;
        }
        ssb.setSpan(new android.text.style.ForegroundColorSpan(tagColor), tagStart, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ssb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), tagStart, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        int msgStart = ssb.length();
        ssb.append(entry.message).append("\n");
        int msgColor = (entry.level == ru.anton2319.vpnoverssh.utils.ConnectionLogger.Level.ERROR) ? 0xFFFF7070 : getColor(R.color.white);
        ssb.setSpan(new android.text.style.ForegroundColorSpan(msgColor), msgStart, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void showUserGuideDialog() {
        new AlertDialog.Builder(this)
                .setTitle("คู่มือการใช้งาน godarmxvpn")
                .setMessage("1. เซิร์ฟเวอร์ SSH:\n- เลือกเซิร์ฟเวอร์ที่ต้องการเชื่อมต่อ หรือกด + เพื่อเพิ่มโฮสต์และพอร์ต SSH\n\n"
                        + "2. Payload Injection:\n- รองรับ HTTP CONNECT Payload รูปแบบ [host_port], [host], [ua], [crlf]\n"
                        + "- กรอก Remote Proxy Host และ Port สำหรับเชื่อมต่อเครือข่าย\n\n"
                        + "3. Direct SSH:\n- หากไม่ต้องการใช้งาน Payload Proxy ให้เลือก Direct SSH\n\n"
                        + "4. การข้ามแอป:\n- เข้าไปที่ ตั้งค่า > Included Apps เพื่อเลือกแอปที่ต้องการให้ผ่าน VPN\n\n"
                        + "5. ตรวจสอบปัญหาการเชื่อมต่อ (Log):\n- กดปุ่มไอคอน Terminal บนมุมขวาบน หรือกดเมนู 'บันทึกการทำงาน' เพื่อดูสถานะการเชื่อมต่อและข้อผิดพลาดแบบสดๆ")
                .setPositiveButton("เข้าใจแล้ว", null)
                .show();
    }

    // ================= OPENVPN MANAGEMENT & CHAINING =================

    private void setupOpenVpnEditEvents() {
        btnOvpnEditImportFile.setOnClickListener(v -> launchOpenVpnFilePicker(REQUEST_CODE_IMPORT_OVPN_TO_EDITOR));
        btnOvpnEditPaste.setOnClickListener(v -> showPasteOpenVpnDialog(true));

        btnOvpnProtoTcp.setOnClickListener(v -> {
            openVpnEditProtocol = "TCP";
            styleOpenVpnProtoButtons();
        });
        btnOvpnProtoUdp.setOnClickListener(v -> {
            openVpnEditProtocol = "UDP";
            styleOpenVpnProtoButtons();
        });

        btnOvpnTestConnection.setOnClickListener(v -> testOpenVpnConnectionFromEditor());
        btnOvpnSave.setOnClickListener(v -> saveOpenVpnProfile());

        btnOvpnExport.setOnClickListener(v -> {
            OpenVpnProfile draft = buildDraftOpenVpnFromEditor();
            if (draft == null) return;
            String config = buildActiveOvpnConfig(draft, draft.useSshProxy);
            if (!OpenVpnHelper.shareOvpnFile(this, draft.getDisplayName(), config)) {
                Toast.makeText(this, "ไม่สามารถแชร์ไฟล์ .ovpn ได้", Toast.LENGTH_SHORT).show();
            }
        });

        btnOvpnOpenApp.setOnClickListener(v -> {
            OpenVpnProfile draft = buildDraftOpenVpnFromEditor();
            if (draft == null) return;
            String config = buildActiveOvpnConfig(draft, draft.useSshProxy);
            if (!OpenVpnHelper.launchExternalOpenVpn(this, draft.getDisplayName(), config)) {
                showOpenVpnAppMissingDialog();
            }
        });

        btnOvpnDelete.setOnClickListener(v -> {
            if (currentEditingOpenVpn != null) {
                confirmDeleteOpenVpn(currentEditingOpenVpn, null);
            }
        });
    }

    private void styleOpenVpnProtoButtons() {
        boolean isTcp = !"UDP".equalsIgnoreCase(openVpnEditProtocol);
        styleModeTab(btnOvpnProtoTcp, isTcp);
        styleModeTab(btnOvpnProtoUdp, !isTcp);
    }

    private void launchOpenVpnFilePicker(int requestCode) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/x-openvpn-profile", "text/plain", "*/*"});
        startActivityForResult(intent, requestCode);
    }

    private void showOpenVpnPicker() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_select_openvpn, null);
        dialog.setContentView(dialogView);

        LinearLayout container = dialogView.findViewById(R.id.ovpn_dialog_items_container);
        TextView tvEmpty = dialogView.findViewById(R.id.tv_ovpn_dialog_empty);
        Button btnAdd = dialogView.findViewById(R.id.btn_dialog_add_ovpn);
        Button btnImportFile = dialogView.findViewById(R.id.btn_dialog_import_ovpn_file);
        Button btnPaste = dialogView.findViewById(R.id.btn_dialog_paste_ovpn);

        btnAdd.setOnClickListener(v -> {
            dialog.dismiss();
            openOpenVpnEditor(null);
        });
        btnImportFile.setOnClickListener(v -> {
            dialog.dismiss();
            launchOpenVpnFilePicker(REQUEST_CODE_IMPORT_OVPN);
        });
        btnPaste.setOnClickListener(v -> {
            dialog.dismiss();
            showPasteOpenVpnDialog(false);
        });

        openVpnProfileList = openVpnManager.loadProfiles();
        container.removeAllViews();
        if (openVpnProfileList.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            for (OpenVpnProfile profile : openVpnProfileList) {
                View itemView = LayoutInflater.from(this).inflate(R.layout.item_openvpn_card, container, false);
                ImageView ivRadio = itemView.findViewById(R.id.iv_ovpn_radio);
                TextView tvName = itemView.findViewById(R.id.tv_ovpn_item_name);
                TextView tvDetails = itemView.findViewById(R.id.tv_ovpn_item_details);
                ImageView btnEdit = itemView.findViewById(R.id.btn_ovpn_item_edit);
                ImageView btnDelete = itemView.findViewById(R.id.btn_ovpn_item_delete);

                tvName.setText(profile.getDisplayName());
                tvDetails.setText(profile.getSummary());

                boolean selected = selectedOpenVpnProfile != null && profile.uuid.equals(selectedOpenVpnProfile.uuid);
                ivRadio.setImageResource(selected ? R.drawable.bg_radio_checked : R.drawable.bg_radio_unchecked);

                itemView.setOnClickListener(v -> {
                    selectedOpenVpnProfile = profile;
                    sharedPreferences.edit().putString(PREF_SELECTED_OVPN_UUID, profile.uuid).apply();
                    updateHomeDisplays();
                    dialog.dismiss();
                    Toast.makeText(MainActivity.this, "เลือก OpenVPN: " + profile.getDisplayName(), Toast.LENGTH_SHORT).show();
                });

                btnEdit.setOnClickListener(v -> {
                    dialog.dismiss();
                    openOpenVpnEditor(profile);
                });

                btnDelete.setOnClickListener(v -> confirmDeleteOpenVpn(profile, dialog));

                container.addView(itemView);
            }
        }

        dialog.show();
    }

    private void openOpenVpnEditor(OpenVpnProfile profile) {
        currentEditingOpenVpn = profile;
        if (profile != null) {
            etOvpnName.setText(profile.name != null ? profile.name : "");
            etOvpnRemote.setText(profile.remoteHost != null ? profile.remoteHost : "");
            etOvpnPort.setText(String.valueOf(profile.remotePort > 0 ? profile.remotePort : 1194));
            openVpnEditProtocol = profile.protocol != null ? profile.protocol.toUpperCase() : "TCP";
            etOvpnUser.setText(profile.username != null ? profile.username : "");
            etOvpnPassword.setText(profile.password != null ? profile.password : "");
            cbOvpnUseSshProxy.setChecked(profile.useSshProxy);
            etOvpnConfig.setText(profile.ovpnConfig != null ? profile.ovpnConfig : "");
            btnOvpnDelete.setVisibility(View.VISIBLE);
            btnOvpnSave.setText(R.string.btn_save_changes);
        } else {
            etOvpnName.setText("");
            etOvpnRemote.setText("");
            etOvpnPort.setText("1194");
            openVpnEditProtocol = "TCP";
            etOvpnUser.setText("");
            etOvpnPassword.setText("");
            cbOvpnUseSshProxy.setChecked(MODE_SSH_OPENVPN.equals(activeConnectionMode));
            etOvpnConfig.setText("");
            btnOvpnDelete.setVisibility(View.GONE);
            btnOvpnSave.setText(R.string.btn_save);
        }
        cbOvpnUseSshProxy.setText("ส่งผ่าน SSH SOCKS5 Proxy (127.0.0.1:" + getForwarderPort() + ")");
        styleOpenVpnProtoButtons();
        tvOvpnTestResult.setVisibility(View.GONE);
        showScreen(8);
    }

    private void populateOpenVpnEditorFromRaw(String raw, String fileName) {
        OpenVpnProfile parsed = OpenVpnConfigParser.parse(raw, fileName);
        if (etOvpnName.getText().toString().trim().isEmpty()) {
            etOvpnName.setText(parsed.getDisplayName());
        }
        if (parsed.remoteHost != null && !parsed.remoteHost.isEmpty()) {
            etOvpnRemote.setText(parsed.remoteHost);
        }
        if (parsed.remotePort > 0) {
            etOvpnPort.setText(String.valueOf(parsed.remotePort));
        }
        openVpnEditProtocol = parsed.protocol != null ? parsed.protocol : "TCP";
        styleOpenVpnProtoButtons();
        etOvpnConfig.setText(parsed.ovpnConfig);
        Toast.makeText(this, "นำเข้าคอนฟิก .ovpn สำเร็จ — กรุณาตรวจสอบและกดบันทึก", Toast.LENGTH_SHORT).show();
    }

    private void importOpenVpnFromRaw(String raw, String fileName) {
        OpenVpnProfile parsed = OpenVpnConfigParser.parse(raw, fileName);
        if (parsed.remoteHost == null || parsed.remoteHost.trim().isEmpty()) {
            Toast.makeText(this, "ไม่พบ remote host ในไฟล์ .ovpn — เปิดหน้าแก้ไขเพื่อตรวจสอบ", Toast.LENGTH_LONG).show();
            openOpenVpnEditor(null);
            populateOpenVpnEditorFromRaw(raw, fileName);
            return;
        }
        parsed.useSshProxy = MODE_SSH_OPENVPN.equals(activeConnectionMode);
        openVpnManager.saveProfile(parsed);
        openVpnProfileList = openVpnManager.loadProfiles();
        selectedOpenVpnProfile = parsed;
        sharedPreferences.edit().putString(PREF_SELECTED_OVPN_UUID, parsed.uuid).apply();
        updateHomeDisplays();
        Toast.makeText(this, "นำเข้าโปรไฟล์ OpenVPN \"" + parsed.getDisplayName() + "\" เรียบร้อยแล้ว!", Toast.LENGTH_LONG).show();
    }

    private void showPasteOpenVpnDialog(boolean intoEditor) {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_paste_config, null);
        dialog.setContentView(view);

        EditText etContent = view.findViewById(R.id.et_paste_config_content);
        etContent.setHint("วางเนื้อหาไฟล์ .ovpn (เช่น client, dev tun, proto tcp, remote ...) ที่นี่...");
        Button btnPaste = view.findViewById(R.id.btn_paste_from_clipboard);
        Button btnConfirm = view.findViewById(R.id.btn_paste_confirm_import);

        btnPaste.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClip().getItemCount() > 0) {
                CharSequence text = clipboard.getPrimaryClip().getItemAt(0).getText();
                if (text != null) {
                    etContent.setText(text.toString());
                    Toast.makeText(this, "วางคอนฟิกจากคลิปบอร์ดแล้ว", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "คลิปบอร์ดว่างเปล่า", Toast.LENGTH_SHORT).show();
            }
        });

        btnConfirm.setOnClickListener(v -> {
            String raw = etContent.getText().toString().trim();
            if (raw.isEmpty()) {
                Toast.makeText(this, "กรุณาวางเนื้อหาไฟล์ .ovpn", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            if (intoEditor) {
                populateOpenVpnEditorFromRaw(raw, null);
            } else {
                importOpenVpnFromRaw(raw, null);
            }
        });

        dialog.show();
    }

    private OpenVpnProfile buildDraftOpenVpnFromEditor() {
        String name = etOvpnName.getText().toString().trim();
        String host = etOvpnRemote.getText().toString().trim();
        String portStr = etOvpnPort.getText().toString().trim();
        String rawConfig = etOvpnConfig.getText().toString().trim();

        if (host.isEmpty() && !rawConfig.isEmpty()) {
            OpenVpnProfile parsed = OpenVpnConfigParser.parse(rawConfig, name);
            if (parsed.remoteHost != null && !parsed.remoteHost.isEmpty()) {
                host = parsed.remoteHost;
                etOvpnRemote.setText(host);
            }
            if (portStr.isEmpty() && parsed.remotePort > 0) {
                portStr = String.valueOf(parsed.remotePort);
                etOvpnPort.setText(portStr);
            }
        }

        if (host.isEmpty()) {
            etOvpnRemote.setError("กรุณากรอก Remote Host หรือนำเข้าไฟล์ .ovpn");
            etOvpnRemote.requestFocus();
            return null;
        }

        int port = 1194;
        try {
            port = Integer.parseInt(portStr);
            if (port < 1 || port > 65535) port = 1194;
        } catch (Exception ignored) {}

        OpenVpnProfile target = currentEditingOpenVpn != null ? currentEditingOpenVpn : new OpenVpnProfile();
        OpenVpnProfile parsedMeta = OpenVpnConfigParser.parse(rawConfig, name.isEmpty() ? host : name);
        target.name = name.isEmpty() ? ("OVPN-" + host) : name;
        target.remoteHost = host;
        target.remotePort = port;
        target.protocol = openVpnEditProtocol != null ? openVpnEditProtocol : "TCP";
        target.username = etOvpnUser.getText().toString().trim();
        target.password = etOvpnPassword.getText().toString();
        target.useSshProxy = cbOvpnUseSshProxy.isChecked();
        target.ovpnConfig = rawConfig;
        target.hasInlineCa = parsedMeta.hasInlineCa;
        target.hasInlineCert = parsedMeta.hasInlineCert;
        target.hasInlineKey = parsedMeta.hasInlineKey;
        target.hasTlsAuth = parsedMeta.hasTlsAuth;
        target.requiresAuthUserPass = parsedMeta.requiresAuthUserPass;
        target.cipher = parsedMeta.cipher;
        target.authDigest = parsedMeta.authDigest;
        return target;
    }

    private void saveOpenVpnProfile() {
        OpenVpnProfile target = buildDraftOpenVpnFromEditor();
        if (target == null) return;
        openVpnManager.saveProfile(target);
        openVpnProfileList = openVpnManager.loadProfiles();
        selectedOpenVpnProfile = target;
        sharedPreferences.edit().putString(PREF_SELECTED_OVPN_UUID, target.uuid).apply();
        updateHomeDisplays();
        Toast.makeText(this, R.string.openvpn_saved_toast, Toast.LENGTH_SHORT).show();
        showScreen(0);
    }

    private void confirmDeleteOpenVpn(OpenVpnProfile profile, BottomSheetDialog parentDialog) {
        new AlertDialog.Builder(this)
                .setTitle("ลบโปรไฟล์ OpenVPN")
                .setMessage("ต้องการลบ \"" + profile.getDisplayName() + "\" หรือไม่?")
                .setNegativeButton("ยกเลิก", null)
                .setPositiveButton("ลบ", (dialog, which) -> {
                    openVpnManager.deleteProfile(profile.uuid);
                    openVpnProfileList = openVpnManager.loadProfiles();
                    if (selectedOpenVpnProfile != null && profile.uuid.equals(selectedOpenVpnProfile.uuid)) {
                        selectedOpenVpnProfile = !openVpnProfileList.isEmpty() ? openVpnProfileList.get(0) : null;
                        sharedPreferences.edit().putString(
                                PREF_SELECTED_OVPN_UUID,
                                selectedOpenVpnProfile != null ? selectedOpenVpnProfile.uuid : ""
                        ).apply();
                    }
                    updateHomeDisplays();
                    Toast.makeText(this, R.string.openvpn_deleted_toast, Toast.LENGTH_SHORT).show();
                    if (parentDialog != null) {
                        parentDialog.dismiss();
                        showOpenVpnPicker();
                    } else {
                        showScreen(0);
                    }
                })
                .show();
    }

    private void testOpenVpnConnectionFromEditor() {
        String host = etOvpnRemote.getText().toString().trim();
        String portStr = etOvpnPort.getText().toString().trim();
        if (host.isEmpty()) {
            etOvpnRemote.setError("กรุณากรอก Remote Host / IP");
            etOvpnRemote.requestFocus();
            return;
        }
        int parsedPort = 1194;
        try {
            parsedPort = Integer.parseInt(portStr);
            if (parsedPort < 1 || parsedPort > 65535) parsedPort = 1194;
        } catch (Exception ignored) {}

        final String targetHost = host;
        final int targetPort = parsedPort;
        final String targetProto = openVpnEditProtocol;
        final boolean testViaSsh = cbOvpnUseSshProxy.isChecked() && StatusInfo.getInstance().isActive();
        final int socksPort = getForwarderPort();

        tvOvpnTestResult.setVisibility(View.VISIBLE);
        tvOvpnTestResult.setTextColor(getColor(R.color.neon_green));
        tvOvpnTestResult.setText(testViaSsh
                ? "กำลังทดสอบ OpenVPN ผ่าน SSH SOCKS5 (127.0.0.1:" + socksPort + ")..."
                : "กำลังทดสอบ OpenVPN " + targetProto + " ไปยัง " + targetHost + ":" + targetPort + "...");
        btnOvpnTestConnection.setEnabled(false);

        new Thread(() -> {
            OpenVpnConfigParser.ProbeResult result = OpenVpnConfigParser.probeOpenVpnServer(
                    targetHost, targetPort, targetProto, testViaSsh, "127.0.0.1", socksPort, 5000
            );
            handler.post(() -> {
                btnOvpnTestConnection.setEnabled(true);
                tvOvpnTestResult.setText(result.message);
                tvOvpnTestResult.setTextColor(result.reachable ? 0xFF00FF66 : 0xFFFFB300);
            });
        }, "OVPN-Editor-Probe").start();
    }

    private String buildActiveOvpnConfig(OpenVpnProfile profile, boolean useSshProxy) {
        String sshHost = selectedSshProfile != null ? selectedSshProfile.getServerIP() : null;
        return OpenVpnConfigParser.buildChainedConfig(profile, sshHost, getForwarderPort(), useSshProxy);
    }

    private void launchSelectedOpenVpnExternal() {
        if (selectedOpenVpnProfile == null) {
            Toast.makeText(this, "กรุณานำเข้าหรือเลือกโปรไฟล์ OpenVPN ก่อน", Toast.LENGTH_SHORT).show();
            showOpenVpnPicker();
            return;
        }
        boolean chained = MODE_SSH_OPENVPN.equals(activeConnectionMode);
        String config = buildActiveOvpnConfig(selectedOpenVpnProfile, chained);
        String fileTitle = selectedOpenVpnProfile.getDisplayName() + (chained ? "_ssh_chained" : "");
        if (!OpenVpnHelper.launchExternalOpenVpn(this, fileTitle, config)) {
            showOpenVpnAppMissingDialog();
        }
    }

    private void showGeneratedOvpnConfigDialog() {
        if (selectedOpenVpnProfile == null) {
            Toast.makeText(this, "กรุณานำเข้าหรือเลือกโปรไฟล์ OpenVPN ก่อน", Toast.LENGTH_SHORT).show();
            showOpenVpnPicker();
            return;
        }
        boolean chained = MODE_SSH_OPENVPN.equals(activeConnectionMode);
        String config = buildActiveOvpnConfig(selectedOpenVpnProfile, chained);
        new AlertDialog.Builder(this)
                .setTitle(chained ? "คอนฟิก OpenVPN + SSH SOCKS5" : "คอนฟิก OpenVPN (.ovpn)")
                .setMessage(config.length() > 3500 ? config.substring(0, 3500) + "\n\n... (แสดงบางส่วน)" : config)
                .setPositiveButton("คัดลอก", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("OpenVPN Config", config));
                        Toast.makeText(this, "คัดลอกคอนฟิก .ovpn แล้ว", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("แชร์ไฟล์ .ovpn", (d, w) ->
                        OpenVpnHelper.shareOvpnFile(this, selectedOpenVpnProfile.getDisplayName() + (chained ? "_ssh" : ""), config))
                .setNegativeButton("ปิด", null)
                .show();
    }

    private void showOpenVpnReadyDialog(boolean chainedWithSsh) {
        String installed = OpenVpnHelper.findInstalledOpenVpnPackage(this);
        String body = chainedWithSsh
                ? "SSH Tunnel ทำงานอยู่บน 127.0.0.1:" + getForwarderPort()
                + " และคอนฟิก OpenVPN แบบ Chained (socks-proxy) ถูกสร้างเรียบร้อยแล้ว\n\n"
                + (installed != null
                ? "กด \"เปิดใน OpenVPN App\" เพื่อเริ่มอุโมงค์ OpenVPN ผ่าน SSH ได้ทันที"
                : "ยังไม่ได้ติดตั้ง OpenVPN Connect / OpenVPN for Android บนเครื่องนี้ สามารถกด \"แชร์ / ส่งออก .ovpn\" หรือติดตั้งแอป OpenVPN เพื่อเริ่มเชื่อมต่อจริง")
                : "เซิร์ฟเวอร์ OpenVPN ตอบสนองปกติ\n\n"
                + (installed != null
                ? "กด \"เปิดใน OpenVPN App\" เพื่อเชื่อมต่อจริงได้ทันที"
                : "ยังไม่ได้ติดตั้งแอป OpenVPN บนเครื่องนี้ สามารถส่งออกไฟล์ .ovpn ไปใช้งานกับ OpenVPN Connect ได้");

        new AlertDialog.Builder(this)
                .setTitle(chainedWithSsh ? "SSH + OpenVPN พร้อมใช้งาน" : "OpenVPN พร้อมใช้งาน")
                .setMessage(body)
                .setPositiveButton("เปิดใน OpenVPN App", (d, w) -> launchSelectedOpenVpnExternal())
                .setNeutralButton("ดูคอนฟิก", (d, w) -> showGeneratedOvpnConfigDialog())
                .setNegativeButton("ปิด", null)
                .show();
    }

    private void showOpenVpnAppMissingDialog() {
        new AlertDialog.Builder(this)
                .setTitle("ไม่พบแอป OpenVPN")
                .setMessage("กรุณาติดตั้งแอป OpenVPN Connect หรือ OpenVPN for Android เพื่อรันอุโมงค์ OpenVPN จริง หรือเลือกส่งออกไฟล์ .ovpn ไปใช้บนอุปกรณ์อื่น")
                .setPositiveButton("ส่งออกไฟล์ .ovpn", (d, w) -> {
                    if (selectedOpenVpnProfile != null) {
                        boolean chained = MODE_SSH_OPENVPN.equals(activeConnectionMode);
                        OpenVpnHelper.shareOvpnFile(this, selectedOpenVpnProfile.getDisplayName(), buildActiveOvpnConfig(selectedOpenVpnProfile, chained));
                    }
                })
                .setNegativeButton("ปิด", null)
                .show();
    }

    private String queryDisplayName(Uri uri) {
        if (uri == null) return null;
        try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return cursor.getString(idx);
            }
        } catch (Exception ignored) {}
        String last = uri.getLastPathSegment();
        return last != null ? last : "imported_profile.ovpn";
    }

    private void showAboutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("เกี่ยวกับ godarmxvpn")
                .setMessage("godarmxvpn v1.1.0\n\n"
                        + "แอปพลิเคชัน VPN over SSH Tunnel, HTTP Payload Proxy และ OpenVPN (.ovpn)\n\n"
                        + "• โหมด SSH Direct / SSH + Payload\n"
                        + "• โหมด OpenVPN (.ovpn) Import, Validate & Probe (TCP/UDP)\n"
                        + "• โหมด SSH + OpenVPN Chaining ผ่าน Local SOCKS5 Proxy\n"
                        + "• นำเข้า/ส่งออกเซิร์ฟเวอร์ JSON, QR Code และ .ovpn\n"
                        + "• มี Live Terminal Logging Console สำหรับตรวจสอบสถานะ")
                .setPositiveButton("ปิด", null)
                .show();
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.END)) {
            drawerLayout.closeDrawer(GravityCompat.END);
        } else if (viewScreenPayloadEdit.getVisibility() == View.VISIBLE) {
            showScreen(1);
        } else if (viewScreenOpenVpnEdit.getVisibility() == View.VISIBLE || viewScreenServerEdit.getVisibility() == View.VISIBLE) {
            showScreen(0);
        } else if (viewScreenLogs.getVisibility() == View.VISIBLE) {
            showScreen(0);
        } else if (viewScreenSsh.getVisibility() == View.VISIBLE || viewScreenConnecting.getVisibility() == View.VISIBLE
                || viewScreenPayloadList.getVisibility() == View.VISIBLE || viewScreenSettings.getVisibility() == View.VISIBLE) {
            showScreen(0);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    @Override
    protected void onDestroy() {
        stopMonitoringConnection();
        super.onDestroy();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}