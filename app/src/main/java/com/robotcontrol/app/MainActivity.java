package com.robotcontrol.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class MainActivity extends AppCompatActivity implements RobotConnectionClient.Listener {
    public static final String PREFS = "robot_settings";
    public static final String KEY_IP = "ip";
    public static final String KEY_PORT = "port";
    public static final String KEY_PROTOCOL = "protocol";

    private RobotConnectionClient client;
    private SharedPreferences prefs;
    private TextView robotIpText;
    private TextView signalText;
    private TextView speedPercentText;
    private TextView batteryText;
    private TextView wifiText;
    private TextView pingText;
    private TextView robotSpeedText;
    private TextView stateText;
    private TextView tempText;
    private View connectionStatusDot;
    private int maxSpeed = 65;
    private boolean running;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        client = new RobotConnectionClient(this);

        robotIpText = findViewById(R.id.robotIpText);
        signalText = findViewById(R.id.signalText);
        speedPercentText = findViewById(R.id.speedPercentText);
        batteryText = findViewById(R.id.batteryText);
        wifiText = findViewById(R.id.wifiText);
        pingText = findViewById(R.id.pingText);
        robotSpeedText = findViewById(R.id.robotSpeedText);
        stateText = findViewById(R.id.stateText);
        tempText = findViewById(R.id.tempText);
        connectionStatusDot = findViewById(R.id.connectionStatusDot);

        findViewById(R.id.openConnectionButton).setOnClickListener(v -> openConnectionScreen());
        findViewById(R.id.menuButton).setOnClickListener(v ->
                Toast.makeText(this, "Профиль подключается через сервер регистрации из ТЗ", Toast.LENGTH_LONG).show());

        JoystickView joystickView = findViewById(R.id.joystickView);
        joystickView.setOnJoystickMoveListener((x, y, powerPercent) -> {
            int limitedPower = Math.round(powerPercent * (maxSpeed / 100f));
            speedPercentText.setText(limitedPower + "%");
            client.sendMove(x, y, maxSpeed);
        });

        SeekBar maxSpeedSeek = findViewById(R.id.maxSpeedSeek);
        maxSpeedSeek.setProgress(maxSpeed);
        maxSpeedSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                maxSpeed = Math.max(20, progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        setupModeButtons(maxSpeedSeek);
        setupActionButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();
        connectFromSettings();
    }

    @Override
    protected void onPause() {
        super.onPause();
        client.sendCommand("STOP");
        client.disconnect();
    }

    @Override
    public void onConnectionChanged(boolean connected, String message) {
        connectionStatusDot.setBackgroundResource(connected ? R.drawable.circle_green : R.drawable.circle_gray);
        stateText.setText("Состояние\n" + (connected ? "Подключено" : "Отключено"));
        if (!connected) {
            signalText.setText("-- dBm");
        }
    }

    @Override
    public void onTelemetry(Telemetry telemetry) {
        batteryText.setText("Аккумулятор\n" + telemetry.battery + "%");
        wifiText.setText("Wi-Fi\n" + formatRssi(telemetry.rssi));
        pingText.setText("Ping\n" + (telemetry.ping > 0 ? telemetry.ping + " ms" : "-- ms"));
        robotSpeedText.setText(String.format(Locale.US, "Скорость\n%.1f м/с", telemetry.speed));
        stateText.setText("Состояние\n" + telemetry.state);
        tempText.setText("Температура\n" + (telemetry.temperature > 0 ? telemetry.temperature + " °C" : "-- °C"));
        signalText.setText(formatRssi(telemetry.rssi));
    }

    @Override
    public void onError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void connectFromSettings() {
        String ip = prefs.getString(KEY_IP, "192.168.4.1");
        int port = prefs.getInt(KEY_PORT, 8888);
        String protocol = prefs.getString(KEY_PROTOCOL, "TCP");
        robotIpText.setText(ip);
        client.connect(ip, port, protocol);
    }

    private void setupModeButtons(SeekBar maxSpeedSeek) {
        Button slow = findViewById(R.id.modeSlowButton);
        Button normal = findViewById(R.id.modeNormalButton);
        Button fast = findViewById(R.id.modeFastButton);

        View.OnClickListener listener = v -> {
            slow.setBackgroundResource(R.drawable.bg_button);
            normal.setBackgroundResource(R.drawable.bg_button);
            fast.setBackgroundResource(R.drawable.bg_button);
            v.setBackgroundResource(R.drawable.bg_button_active);

            if (v == slow) {
                maxSpeed = 40;
            } else if (v == fast) {
                maxSpeed = 100;
            } else {
                maxSpeed = 65;
            }
            maxSpeedSeek.setProgress(maxSpeed);
        };

        slow.setOnClickListener(listener);
        normal.setOnClickListener(listener);
        fast.setOnClickListener(listener);
    }

    private void setupActionButtons() {
        Button startStop = findViewById(R.id.startStopButton);
        Button emergency = findViewById(R.id.emergencyButton);

        startStop.setOnClickListener(v -> {
            running = !running;
            startStop.setText(running ? "STOP" : "START");
            client.sendCommand(running ? "START" : "STOP");
        });

        emergency.setOnClickListener(v -> {
            running = false;
            startStop.setText("START");
            speedPercentText.setText("0%");
            client.sendCommand("ESTOP");
        });
    }

    private void openConnectionScreen() {
        startActivity(new Intent(this, ConnectionActivity.class));
    }

    private String formatRssi(int rssi) {
        return rssi == 0 ? "-- dBm" : rssi + " dBm";
    }
}
