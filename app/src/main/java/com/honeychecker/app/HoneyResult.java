package com.honeychecker.app;

public class HoneyResult {
    public int score;            // 0-100
    public String grade;         // A, B, C, Fail
    public int gradeColor;       // UI colour
    public String colorGrade;    // Water White ... Dark Amber
    public int alertLevel;       // 0 = ok, 1 = caution, 2 = danger
    public String alertText = "";
    public String shelfLife;     // "18-24 months"
    public String adviceEn, adviceSi;
}
