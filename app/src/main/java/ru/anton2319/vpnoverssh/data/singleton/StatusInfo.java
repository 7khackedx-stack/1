package ru.anton2319.vpnoverssh.data.singleton;

import android.content.Intent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class StatusInfo {
    private static volatile StatusInfo instance = null;
    private static final Object lock = new Object();

    public static final int STATE_DISCONNECTED = 0;
    public static final int STATE_CONNECTING_PROXY = 1;
    public static final int STATE_CONNECTING_SSH = 2;
    public static final int STATE_CONFIGURING_VPN = 3;
    public static final int STATE_CONNECTED = 4;
    public static final int STATE_FAILED = 5;
    public static final int STATE_CONNECTING_OPENVPN = 6;
    public static final int STATE_OPENVPN_READY = 7;

    public interface StatusListener {
        void onStatusChanged(int state, boolean active, String errorMessage);
    }

    private volatile boolean active = false;
    private volatile int state = STATE_DISCONNECTED;
    private volatile String activeMode = "SSH_DIRECT";
    private volatile String lastErrorMessage = "";
    private volatile String lastErrorDetails = "";
    private final List<StatusListener> listeners = new CopyOnWriteArrayList<>();

    private Intent vpnIntent;
    private Intent sshIntent;

    private StatusInfo() {
        this.active = false;
        this.state = STATE_DISCONNECTED;
    }

    public static StatusInfo getInstance() {
        if (instance == null) {
            synchronized (lock) {
                if (instance == null) {
                    instance = new StatusInfo();
                }
            }
        }
        return instance;
    }

    public synchronized boolean isActive() {
        return this.active;
    }

    public synchronized void setActive(Boolean active) {
        this.active = active != null && active;
        if (!this.active && this.state == STATE_CONNECTED) {
            this.state = STATE_DISCONNECTED;
        }
        notifyListeners();
    }

    public synchronized int getState() {
        return this.state;
    }

    public synchronized String getActiveMode() {
        return this.activeMode != null ? this.activeMode : "SSH_DIRECT";
    }

    public synchronized void setActiveMode(String activeMode) {
        this.activeMode = activeMode != null ? activeMode : "SSH_DIRECT";
    }

    public synchronized void setState(int state) {
        this.state = state;
        if (state == STATE_CONNECTED || state == STATE_OPENVPN_READY) {
            this.active = true;
        } else if (state == STATE_DISCONNECTED || state == STATE_FAILED) {
            this.active = false;
        }
        notifyListeners();
    }

    public synchronized String getLastErrorMessage() {
        return this.lastErrorMessage != null ? this.lastErrorMessage : "";
    }

    public synchronized String getLastErrorDetails() {
        return this.lastErrorDetails != null ? this.lastErrorDetails : "";
    }

    public synchronized void setLastError(String message, String details) {
        this.lastErrorMessage = message != null ? message : "";
        this.lastErrorDetails = details != null ? details : "";
        notifyListeners();
    }

    public void addListener(StatusListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(StatusListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void notifyListeners() {
        int currentState = this.state;
        boolean currentActive = this.active;
        String currentMsg = this.lastErrorMessage;
        for (StatusListener l : listeners) {
            try {
                l.onStatusChanged(currentState, currentActive, currentMsg);
            } catch (Exception ignored) {}
        }
    }

    public Intent getVpnIntent() {
        return vpnIntent;
    }

    public void setVpnIntent(Intent vpnIntent) {
        this.vpnIntent = vpnIntent;
    }

    public Intent getSshIntent() {
        return sshIntent;
    }

    public void setSshIntent(Intent sshIntent) {
        this.sshIntent = sshIntent;
    }
}
