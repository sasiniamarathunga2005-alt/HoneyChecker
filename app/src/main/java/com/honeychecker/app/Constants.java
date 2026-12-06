package com.honeychecker.app;

import java.util.UUID;

public class Constants {
    // ESP32 eke BLE device name & UUIDs (ESP32 sketch ekatath meka thamai danna ona)
    public static final String DEVICE_NAME = "HoneyCheck";
    public static final UUID SERVICE_UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b");
    public static final UUID CHAR_UUID    = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8");
    public static final UUID CCCD_UUID    = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
}
