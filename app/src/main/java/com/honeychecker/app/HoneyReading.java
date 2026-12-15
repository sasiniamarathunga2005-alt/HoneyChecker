package com.honeychecker.app;

import org.json.JSONException;
import org.json.JSONObject;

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
