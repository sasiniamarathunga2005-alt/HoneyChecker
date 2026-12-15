package com.honeychecker.app;

import android.graphics.Color;


public class HoneyAnalyzer {

    /** v<=a or v>=d -> 0 ; b..c -> 100 ; a..b & c..d linear ramp */
    private static double trap(double v, double a, double b, double c, double d) {
        if (v <= a || v >= d) return 0;
        if (v < b) return 100 * (v - a) / (b - a);
        if (v <= c) return 100;
        return 100 * (d - v) / (d - c);
    }

    public static String colorGrade(int r, int g, int b) {
        double lum = 0.299 * r + 0.587 * g + 0.114 * b;
        if (lum > 235) return "Water White";
        if (lum > 215) return "Extra White";
        if (lum > 195) return "White";
        if (lum > 170) return "Extra Light Amber";
        if (lum > 140) return "Light Amber";
        if (lum > 100) return "Amber";
        return "Dark Amber";
    }

    public static HoneyResult analyze(HoneyReading x) {
        HoneyResult res = new HoneyResult();
        double lum = 0.299 * x.r + 0.587 * x.g + 0.114 * x.b;

        // ---- Sub scores (0-100) ----
        double sMoist = trap(x.moisture, HoneyRanges.MOISTURE_MIN - 4, HoneyRanges.MOISTURE_MIN,
                HoneyRanges.MOISTURE_MAX - 1.5, HoneyRanges.MOISTURE_MAX + 3);
        double sPh    = trap(x.ph, HoneyRanges.PH_MIN - 0.4, HoneyRanges.PH_MIN,
                HoneyRanges.PH_MAX, HoneyRanges.PH_MAX + 0.6);
        double sTds   = trap(x.tds, HoneyRanges.TDS_MIN - 20, HoneyRanges.TDS_MIN,
                HoneyRanges.TDS_MAX, HoneyRanges.TDS_MAX + 300);
        double sColor = trap(lum, 20, 50, 200, 245);
        double sTemp  = trap(x.temp, HoneyRanges.TEMP_MIN - 10, HoneyRanges.TEMP_MIN,
                HoneyRanges.TEMP_MAX, HoneyRanges.TEMP_MAX + 10);

        int score = (int) Math.round(sMoist * 0.35 + sPh * 0.20 + sTds * 0.25 + sColor * 0.10 + sTemp * 0.10);

        // ---- Adulteration rules ----
        int flags = 0;
        if (x.ph < HoneyRanges.PH_MIN - 0.1 || x.ph > HoneyRanges.PH_MAX + 0.2) flags++;
        if (x.tds < HoneyRanges.TDS_MIN / 2 || x.tds > HoneyRanges.TDS_MAX * 2) flags++;
        if (lum > 240) flags++;   // too clear -> sugar syrup
        boolean danger = x.moisture > 21 || flags >= 2 || (x.moisture > 20 && flags >= 1);

        if (danger) {
            res.alertLevel = 2;
            res.alertText = x.moisture > 20
                    ? "Warning: High Moisture / Possible Sugar Adulteration Detected"
                    : "Warning: Abnormal pH / TDS / Colour - Possible Sugar Adulteration Detected";
            score = Math.min(score, 59);
        } else if (x.moisture > 20) {
            res.alertLevel = 1;
            res.alertText = "Caution: Moisture above 20% - fermentation risk";
        }

        res.score = Math.max(0, Math.min(100, score));
        if (res.score >= 90)      { res.grade = "A";    res.gradeColor = Color.parseColor("#2E7D32"); }
        else if (res.score >= 75) { res.grade = "B";    res.gradeColor = Color.parseColor("#7CB342"); }
        else if (res.score >= 60) { res.grade = "C";    res.gradeColor = Color.parseColor("#F9A825"); }
        else                      { res.grade = "Fail"; res.gradeColor = Color.parseColor("#C62828"); }

        res.colorGrade = colorGrade(x.r, x.g, x.b);

        // ---- Shelf life (moisture based) ----
        double m = x.moisture;
        if (m <= 17) {
            res.shelfLife = "24+ months";
            res.adviceEn = "Store in an airtight glass jar in a cool, dry place.";

        } else if (m <= 18) {
            res.shelfLife = "18-24 months";
            res.adviceEn = "Store in an airtight glass jar in a cool, dry place.";

        } else if (m <= 19) {
            res.shelfLife = "12-18 months";
            res.adviceEn = "Store in a cool dry place. Keep the lid tightly closed.";

        } else if (m <= 20) {
            res.shelfLife = "6-12 months";
            res.adviceEn = "Store in a cool dry place or refrigerate.";

        } else if (m <= 21) {
            res.shelfLife = "2-6 months";
            res.adviceEn = "Refrigerate and use soon. Fermentation risk.";

        } else {
            res.shelfLife = "Less than 2 months";
            res.adviceEn = "High fermentation risk. Do not store long; not suitable to sell as pure honey.";

        }
        return res;
    }
}