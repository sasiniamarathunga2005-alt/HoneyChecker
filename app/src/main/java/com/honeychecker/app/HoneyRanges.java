package com.honeychecker.app;


public final class HoneyRanges {
    private HoneyRanges() {}

    // Moisture (%): standard limit 20%
    public static final double MOISTURE_MIN = 14, MOISTURE_MAX = 20;

    // pH: reference honey 3.03 - 3.22
    public static final double PH_MIN = 2.9, PH_MAX = 4.6;

    // TDS (ppm): reference honey 42 - 61
    public static final double TDS_MIN = 30, TDS_MAX = 400;

    // Temperature (C): Sri Lanka  room temp (30-33)
    public static final double TEMP_MIN = 20, TEMP_MAX = 35;
}