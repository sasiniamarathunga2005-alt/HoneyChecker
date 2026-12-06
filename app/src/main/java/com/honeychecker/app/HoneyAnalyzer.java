package com.honeychecker.app;

import android.graphics.Color;

/** Purity score, adulteration, colour grade, shelf-life. Thresholds okkoma methana - calibrate karanna puluwan. */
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
        double sMoist = trap(x.moisture, 10, 14, 18.5, 23);
        double sPh    = trap(x.ph, 3.0, 3.4, 4.5, 5.2);
        double sTds   = trap(x.tds, 20, 60, 400, 700);
        double sColor = trap(lum, 20, 50, 200, 245);
        double sTemp  = trap(x.temp, 10, 20, 32, 45);

        int score = (int) Math.round(sMoist * 0.35 + sPh * 0.20 + sTds * 0.25 + sColor * 0.10 + sTemp * 0.10);

        // ---- Adulteration rules ----
        int flags = 0;
        if (x.ph < 3.2 || x.ph > 4.8) flags++;
        if (x.tds < 30 || x.tds > 800) flags++;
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
            res.adviceSi = "වාතය රිංගීමට නොහැකි වීදුරු බඳුනක සිසිල්, වියළි තැනක තබන්න.";
        } else if (m <= 18) {
            res.shelfLife = "18-24 months";
            res.adviceEn = "Store in an airtight glass jar in a cool, dry place.";
            res.adviceSi = "වාතය රිංගීමට නොහැකි වීදුරු බඳුනක සිසිල්, වියළි තැනක තබන්න.";
        } else if (m <= 19) {
            res.shelfLife = "12-18 months";
            res.adviceEn = "Store in a cool dry place. Keep the lid tightly closed.";
            res.adviceSi = "සිසිල්, වියළි තැනක තබා පියන තදින් වසන්න.";
        } else if (m <= 20) {
            res.shelfLife = "6-12 months";
            res.adviceEn = "Store in a cool dry place or refrigerate.";
            res.adviceSi = "ශීතකරණයේ හෝ සිසිල්, වියළි තැනක තබන්න.";
        } else if (m <= 21) {
            res.shelfLife = "2-6 months";
            res.adviceEn = "Refrigerate and use soon. Fermentation risk.";
            res.adviceSi = "ශීතකරණයේ තබා ඉක්මනින් පරිභෝජනය කරන්න. පැසීමේ අවදානමක් ඇත.";
        } else {
            res.shelfLife = "Less than 2 months";
            res.adviceEn = "High fermentation risk. Do not store long; not suitable to sell as pure honey.";
            res.adviceSi = "පැසීමේ අධික අවදානමක්. දිගු කාලයක් තබා නොගන්න; පිරිසිදු මී පැණි ලෙස විකිණීමට සුදුසු නැත.";
        }
        return res;
    }
}
