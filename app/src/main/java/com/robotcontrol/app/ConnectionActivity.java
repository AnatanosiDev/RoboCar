package com.robotcontrol.app;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class ConnectionActivity extends AppCompatActivity implements RobotConnectionClient.Listener {
    private static final int REQUEST_WIFI_PERMISSIONS = 45;

    private WifiManager wifiManager;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private RobotConnectionClient testClient;
    private SharedPreferences prefs;
    private LinearLayout devicesList;
    private ProgressBar scanProgress;
    private EditText ipEdit;
    private EditText portEdit;
    private EditText passwordEdit;
    private TextView statusText;
    private TextView statusDetailsText;
    private Button tcpButton;
    private Button udpButton;
    private String selectedProtocol = "TCP";

    private final BroadcastReceiver scanReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            scanProgress.setVisibility(View.GONE);
            renderScanResults();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_connection);

        prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        wifiManager = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        testClient = new RobotConnectionClient(this);

        devicesList = findViewById(R.id.devicesList);
        scanProgress = findViewById(R.id.scanProgress);
        ipEdit = findViewById(R.id.ipEdit);
        portEdit = findViewById(R.id.portEdit);
        passwordEdit = findViewById(R.id.passwordEdit);
        statusText = findViewById(R.id.statusText);
        statusDetailsText = findViewById(R.id.statusDetailsText);
        tcpButton = findViewById(R.id.tcpButton);
        udpButton = findViewById(R.id.udpButton);

        loadSavedSettings();
        setupButtons();
        registerReceiver(scanReceiver, new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION));
        startWifiScan();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(scanReceiver);
        testClient.disconnect();
        if (networkCallback != null && connectivityManager != null) {
            connectivityManager.unregisterNetworkCallback(networkCallback);
        }
    }

    @Override
    public void onConnectionChanged(boolean connected, String message) {
        statusText.setText((connected ? "● Соединение установлено" : "○ " + message));
        statusText.setTextColor(getResources().getColor(connected ? R.color.green : R.color.muted, getTheme()));
        updateDetails();
    }

    @Override
    public void onTelemetry(Telemetry telemetry) {
    }

    @Override
    public void onError(String message) {
        statusText.setText("○ " + message);
        statusText.setTextColor(getResources().getColor(R.color.red, getTheme()));
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void setupButtons() {
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.refreshButton).setOnClickListener(v -> startWifiScan());
        findViewById(R.id.saveButton).setOnClickListener(v -> {
            saveSettings();
            Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.connectButton).setOnClickListener(v -> {
            saveSettings();
            testClient.connect(
                    ipEdit.getText().toString().trim(),
                    parsePort(),
                    selectedProtocol
            );
        });

        tcpButton.setOnClickListener(v -> setProtocol("TCP"));
        udpButton.setOnClickListener(v -> setProtocol("UDP"));
    }

    private void startWifiScan() {
        if (!hasWifiPermissions()) {
            requestWifiPermissions();
            return;
        }
        scanProgress.setVisibility(View.VISIBLE);
        devicesList.removeAllViews();
        addMessageRow("Идет поиск роботов...");
        try {
            boolean started = wifiManager != null && wifiManager.startScan();
            if (!started) {
                renderScanResults();
            }
        } catch (SecurityException exception) {
            scanProgress.setVisibility(View.GONE);
            addMessageRow("Нет разрешения на сканирование Wi-Fi");
        }
    }

    private void renderScanResults() {
        if (!hasWifiPermissions()) {
            return;
        }
        devicesList.removeAllViews();
        List<ScanResult> results = new ArrayList<>();
        try {
            if (wifiManager != null) {
                for (ScanResult result : wifiManager.getScanResults()) {
                    if (!TextUtils.isEmpty(result.SSID)) {
                        results.add(result);
                    }
                }
            }
        } catch (SecurityException exception) {
            addMessageRow("Нет доступа к списку Wi-Fi сетей");
            return;
        }

        results.sort(Comparator.comparingInt((ScanResult r) -> r.level).reversed());
        List<ScanResult> robotNetworks = new ArrayList<>();
        for (ScanResult result : results) {
            String ssid = result.SSID.toLowerCase(Locale.ROOT);
            if (ssid.contains("robo") || ssid.contains("robot") || ssid.contains("car")) {
                robotNetworks.add(result);
            }
        }
        if (robotNetworks.isEmpty()) {
            robotNetworks.addAll(results.size() > 5 ? results.subList(0, 5) : results);
        }

        if (robotNetworks.isEmpty()) {
            addMessageRow("Роботы не найдены. Проверьте питание и Wi-Fi точку робота.");
            return;
        }

        for (ScanResult result : robotNetworks) {
            devicesList.addView(createDeviceRow(result));
        }
    }

    private View createDeviceRow(ScanResult result) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        row.setBackgroundResource(R.drawable.bg_button);

        TextView info = new TextView(this);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        info.setText(result.SSID + "\n" + defaultRobotIp() + "  •  " + result.BSSID);
        info.setTextColor(getResources().getColor(R.color.ink, getTheme()));
        info.setTextSize(13f);

        TextView rssi = new TextView(this);
        rssi.setText(result.level + " dBm");
        rssi.setTextColor(getResources().getColor(R.color.muted, getTheme()));
        rssi.setGravity(Gravity.END);
        rssi.setTextSize(12f);

        row.addView(info);
        row.addView(rssi);
        row.setOnClickListener(v -> {
            ipEdit.setText(defaultRobotIp());
            statusText.setText("○ Выбрана сеть " + result.SSID);
            connectToWifiNetwork(result.SSID);
        });
        return row;
    }

    private void connectToWifiNetwork(String ssid) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(this, "На этой версии Android выберите сеть робота в настройках Wi-Fi", Toast.LENGTH_LONG).show();
            return;
        }
        if (!hasWifiPermissions()) {
            requestWifiPermissions();
            return;
        }

        WifiNetworkSpecifier.Builder builder = new WifiNetworkSpecifier.Builder().setSsid(ssid);
        String password = passwordEdit.getText().toString();
        if (!TextUtils.isEmpty(password)) {
            builder.setWpa2Passphrase(password);
        }

        NetworkRequest request = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .setNetworkSpecifier(builder.build())
                .build();

        if (networkCallback != null) {
            connectivityManager.unregisterNetworkCallback(networkCallback);
        }
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                connectivityManager.bindProcessToNetwork(network);
                runOnUiThread(() -> statusText.setText("● Wi-Fi сеть робота выбрана"));
            }

            @Override
            public void onUnavailable() {
                runOnUiThread(() -> statusText.setText("○ Не удалось подключиться к Wi-Fi сети"));
            }
        };
        connectivityManager.requestNetwork(request, networkCallback);
    }

    private void loadSavedSettings() {
        ipEdit.setText(prefs.getString(MainActivity.KEY_IP, defaultRobotIp()));
        portEdit.setText(String.valueOf(prefs.getInt(MainActivity.KEY_PORT, 8888)));
        setProtocol(prefs.getString(MainActivity.KEY_PROTOCOL, "TCP"));
        updateDetails();
    }

    private void saveSettings() {
        prefs.edit()
                .putString(MainActivity.KEY_IP, ipEdit.getText().toString().trim())
                .putInt(MainActivity.KEY_PORT, parsePort())
                .putString(MainActivity.KEY_PROTOCOL, selectedProtocol)
                .apply();
        updateDetails();
    }

    private void setProtocol(String protocol) {
        selectedProtocol = "UDP".equalsIgnoreCase(protocol) ? "UDP" : "TCP";
        tcpButton.setBackgroundResource("TCP".equals(selectedProtocol) ? R.drawable.bg_button_active : R.drawable.bg_button);
        udpButton.setBackgroundResource("UDP".equals(selectedProtocol) ? R.drawable.bg_button_active : R.drawable.bg_button);
        updateDetails();
    }

    private int parsePort() {
        try {
            return Integer.parseInt(portEdit.getText().toString().trim());
        } catch (NumberFormatException exception) {
            return 8888;
        }
    }

    private void updateDetails() {
        if (statusDetailsText == null || ipEdit == null || portEdit == null) {
            return;
        }
        statusDetailsText.setText("IP: " + ipEdit.getText().toString().trim()
                + "    Порт: " + parsePort()
                + "    Протокол: " + selectedProtocol);
    }

    private void addMessageRow(String text) {
        TextView message = new TextView(this);
        message.setText(text);
        message.setTextColor(getResources().getColor(R.color.muted, getTheme()));
        message.setTextSize(14f);
        message.setPadding(dp(10), dp(12), dp(10), dp(12));
        devicesList.addView(message);
    }

    private boolean hasWifiPermissions() {
        boolean hasLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            boolean hasNearby = ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES)
                    == PackageManager.PERMISSION_GRANTED;
            return hasLocation || hasNearby;
        }
        return hasLocation;
    }

    private void requestWifiPermissions() {
        List<String> permissions = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES)
                != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        }
        ActivityCompat.requestPermissions(this, permissions.toArray(new String[0]), REQUEST_WIFI_PERMISSIONS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_WIFI_PERMISSIONS) {
            startWifiScan();
        }
    }

    private String defaultRobotIp() {
        return "192.168.4.1";
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
