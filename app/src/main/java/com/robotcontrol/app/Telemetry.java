package com.robotcontrol.app;

public class Telemetry {
    public int battery = 85;
    public int rssi = 0;
    public int ping = 0;
    public float speed = 0f;
    public int temperature = 0;
    public String state = "Отключено";

    public static Telemetry fromLine(String line, Telemetry previous) {
        Telemetry telemetry = previous == null ? new Telemetry() : previous.copy();
        if (line == null) {
            return telemetry;
        }

        String normalized = line.trim()
                .replace("{", "")
                .replace("}", "")
                .replace("\"", "")
                .replace(",", ";");

        String[] parts = normalized.split(";");
        for (String part : parts) {
            String[] pair = part.split("[:=]", 2);
            if (pair.length != 2) {
                continue;
            }
            String key = pair[0].trim().toUpperCase();
            String value = pair[1].trim();
            try {
                switch (key) {
                    case "BAT":
                    case "BATTERY":
                        telemetry.battery = Integer.parseInt(value);
                        break;
                    case "RSSI":
                    case "WIFI":
                        telemetry.rssi = Integer.parseInt(value);
                        break;
                    case "PING":
                        telemetry.ping = Integer.parseInt(value);
                        break;
                    case "SPEED":
                        telemetry.speed = Float.parseFloat(value);
                        break;
                    case "TEMP":
                    case "TEMPERATURE":
                        telemetry.temperature = Integer.parseInt(value);
                        break;
                    case "STATE":
                    case "STATUS":
                        telemetry.state = value;
                        break;
                    default:
                        break;
                }
            } catch (NumberFormatException ignored) {
                // Robot firmware can send partial packets while reconnecting.
            }
        }
        return telemetry;
    }

    public Telemetry copy() {
        Telemetry telemetry = new Telemetry();
        telemetry.battery = battery;
        telemetry.rssi = rssi;
        telemetry.ping = ping;
        telemetry.speed = speed;
        telemetry.temperature = temperature;
        telemetry.state = state;
        return telemetry;
    }
}
