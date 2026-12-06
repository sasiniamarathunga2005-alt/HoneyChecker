package com.honeychecker.app;

import org.json.JSONException;
import org.json.JSONObject;

/** Sensor 5 ema data tika. ESP32 yawanne JSON: {"m":18.2,"ph":3.9,"tds":150,"t":27.5,"r":210,"g":160,"b":60} */
public class HoneyReading {
    public double moisture, ph, tds, temp;
    public int r, g, b;

    public static HoneyReading fromJson(String s) throws JSONException {
        JSONObject o = new JSONObject(s);
        HoneyReading x = new HoneyReading();
        x.moisture = o.getDouble("m");
        x.ph = o.getDouble("ph");
        x.tds = o.getDouble("tds");
        x.temp = o.getDouble("t");
        x.r = o.getInt("r");
        x.g = o.getInt("g");
        x.b = o.getInt("b");
        return x;
    }
}
