package com.robotcontrol.app;

import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RobotConnectionClient {
    public interface Listener {
        void onConnectionChanged(boolean connected, String message);
        void onTelemetry(Telemetry telemetry);
        void onError(String message);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private Socket tcpSocket;
    private PrintWriter tcpWriter;
    private DatagramSocket udpSocket;
    private InetAddress udpAddress;
    private int udpPort;
    private boolean connected;
    private Telemetry lastTelemetry = new Telemetry();

    public RobotConnectionClient(Listener listener) {
        this.listener = listener;
    }

    public void connect(String host, int port, String protocol) {
        disconnect();
        executor.execute(() -> {
            try {
                if ("UDP".equalsIgnoreCase(protocol)) {
                    udpAddress = InetAddress.getByName(host);
                    udpPort = port;
                    udpSocket = new DatagramSocket();
                    connected = true;
                    postConnection(true, "UDP готов к отправке команд");
                    return;
                }

                tcpSocket = new Socket();
                tcpSocket.connect(new InetSocketAddress(host, port), 3500);
                tcpWriter = new PrintWriter(tcpSocket.getOutputStream(), true);
                connected = true;
                postConnection(true, "TCP соединение установлено");
                readTelemetryLoop();
            } catch (IOException exception) {
                connected = false;
                closeQuietly();
                postError("Не удалось подключиться: " + exception.getMessage());
                postConnection(false, "Соединение не установлено");
            }
        });
    }

    public void sendMove(float x, float y, int maxSpeedPercent) {
        String command = String.format(Locale.US, "MOVE %.2f %.2f %d", x, y, maxSpeedPercent);
        sendCommand(command);
    }

    public void sendCommand(String command) {
        executor.execute(() -> {
            if (!connected) {
                postError("Робот не подключен");
                return;
            }
            try {
                String payload = command.endsWith("\n") ? command : command + "\n";
                if (tcpWriter != null) {
                    tcpWriter.print(payload);
                    tcpWriter.flush();
                } else if (udpSocket != null && udpAddress != null) {
                    byte[] data = payload.getBytes(StandardCharsets.UTF_8);
                    DatagramPacket packet = new DatagramPacket(data, data.length, udpAddress, udpPort);
                    udpSocket.send(packet);
                }
            } catch (IOException exception) {
                postError("Команда не отправлена: " + exception.getMessage());
            }
        });
    }

    public void disconnect() {
        connected = false;
        closeQuietly();
    }

    public boolean isConnected() {
        return connected;
    }

    private void readTelemetryLoop() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(tcpSocket.getInputStream()))) {
            String line;
            while (connected && (line = reader.readLine()) != null) {
                lastTelemetry = Telemetry.fromLine(line, lastTelemetry);
                Telemetry snapshot = lastTelemetry.copy();
                mainHandler.post(() -> listener.onTelemetry(snapshot));
            }
        } catch (IOException exception) {
            if (connected) {
                postError("Связь потеряна: " + exception.getMessage());
            }
        } finally {
            connected = false;
            closeQuietly();
            postConnection(false, "Отключено");
        }
    }

    private void postConnection(boolean isConnected, String message) {
        mainHandler.post(() -> listener.onConnectionChanged(isConnected, message));
    }

    private void postError(String message) {
        mainHandler.post(() -> listener.onError(message));
    }

    private void closeQuietly() {
        try {
            if (tcpWriter != null) {
                tcpWriter.close();
            }
            if (tcpSocket != null) {
                tcpSocket.close();
            }
            if (udpSocket != null) {
                udpSocket.close();
            }
        } catch (IOException ignored) {
        } finally {
            tcpWriter = null;
            tcpSocket = null;
            udpSocket = null;
        }
    }
}
