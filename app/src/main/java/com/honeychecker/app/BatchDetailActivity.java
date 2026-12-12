package com.honeychecker.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** History list eke batch ekak tap kalama open wena detail screen eka. */
public class BatchDetailActivity extends AppCompatActivity {

    static void start(Context c, HistoryFragment.Item it) {
        Intent i = new Intent(c, BatchDetailActivity.class);
        i.putExtra("id", it.id);
        i.putExtra("hive", it.hive);
        i.putExtra("location", it.location);
        i.putExtra("grade", it.grade);
        i.putExtra("colorGrade", it.colorGrade);
        i.putExtra("shelfLife", it.shelfLife);
        i.putExtra("ts", it.ts);
        i.putExtra("score", it.score);
        i.putExtra("moisture", it.moisture);
        i.putExtra("ph", it.ph);
        i.putExtra("tds", it.tds);
        i.putExtra("temp", it.temp);
        i.putExtra("adulterated", it.adulterated);
        i.putExtra("r", it.r);
        i.putExtra("g", it.g);
        i.putExtra("b", it.b);
        c.startActivity(i);
    }

    private static String nz(String s, String def) { return s == null || s.isEmpty() ? def : s; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_batch_detail);

        Intent in = getIntent();
        final String id = in.getStringExtra("id");
        final String hive = nz(in.getStringExtra("hive"), "Unnamed hive");
        final String location = nz(in.getStringExtra("location"), "-");
        final String grade = nz(in.getStringExtra("grade"), "-");
        final String colorGrade = nz(in.getStringExtra("colorGrade"), "-");
        final String shelfLife = nz(in.getStringExtra("shelfLife"), "-");
        final long ts = in.getLongExtra("ts", 0);
        final int score = in.getIntExtra("score", 0);
        final double moisture = in.getDoubleExtra("moisture", 0);
        final double ph = in.getDoubleExtra("ph", 0);
        final double tds = in.getDoubleExtra("tds", 0);
        final double temp = in.getDoubleExtra("temp", 0);
        final boolean adulterated = in.getBooleanExtra("adulterated", false);
        final int r = in.getIntExtra("r", -1), g = in.getIntExtra("g", -1), bl = in.getIntExtra("b", -1);
        final String date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(ts));

        // Edge-to-edge (Android 15+) walata status bar eka header ekata overlap wenna nethi wenna
        View header = findViewById(R.id.header);
        final int padTop = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(header.getPaddingLeft(), padTop + bars.top, header.getPaddingRight(), header.getPaddingBottom());
            return insets;
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tvTitle)).setText(hive);
        ((TextView) findViewById(R.id.tvSub)).setText(date + (location.equals("-") ? "" : "  •  " + location));

        // ---- Purity ring ----
        int gradeColor = Color.parseColor(score >= 90 ? "#2E7D32" : score >= 75 ? "#7CB342" : score >= 60 ? "#F9A825" : "#C62828");
        ((RingView) findViewById(R.id.ring)).set(score, "Grade " + grade, gradeColor);
        String verdict = score >= 90 ? "Excellent quality" : score >= 75 ? "Good quality"
                : score >= 60 ? "Average - re-check sample" : "Poor / suspect sample";
        ((TextView) findViewById(R.id.tvVerdict)).setText(verdict);
        ((TextView) findViewById(R.id.tvColorChip)).setText(colorGrade);

        // ---- Alert ----
        MaterialCardView cardAlert = findViewById(R.id.cardAlert);
        TextView tvAlert = findViewById(R.id.tvAlert);
        if (adulterated) {
            cardAlert.setVisibility(View.VISIBLE);
            cardAlert.setCardBackgroundColor(Color.parseColor("#C62828"));
            tvAlert.setText("⚠ " + (moisture > 20
                    ? "Warning: High Moisture / Possible Sugar Adulteration Detected"
                    : "Warning: Abnormal pH / TDS / Colour - Possible Sugar Adulteration Detected"));
        } else if (moisture > 20) {
            cardAlert.setVisibility(View.VISIBLE);
            cardAlert.setCardBackgroundColor(Color.parseColor("#F9A825"));
            tvAlert.setText("⚠ Caution: Moisture above 20% - fermentation risk");
        }

        // ---- Measurements ----
        LinearLayout rows = findViewById(R.id.rows);
        addRow(rows, "Moisture", String.format(Locale.US, "%.1f %%", moisture), "14 – 20 %", moisture >= 14 && moisture <= 20);
        addRow(rows, "pH value", String.format(Locale.US, "%.2f", ph), "3.4 – 4.5", ph >= 3.4 && ph <= 4.5);
        addRow(rows, "TDS", String.format(Locale.US, "%.0f ppm", tds), "60 – 400 ppm", tds >= 60 && tds <= 400);
        addRow(rows, "Temperature", String.format(Locale.US, "%.1f °C", temp), "20 – 32 °C", temp >= 20 && temp <= 32);

        // ---- Colour ----
        ((TextView) findViewById(R.id.tvColor)).setText(colorGrade);
        TextView tvRgb = findViewById(R.id.tvRgb);
        if (r >= 0 && g >= 0 && bl >= 0) {
            ((MaterialCardView) findViewById(R.id.swatch)).setCardBackgroundColor(
                    Color.rgb(Math.min(255, r), Math.min(255, g), Math.min(255, bl)));
            tvRgb.setText("RGB (" + r + ", " + g + ", " + bl + ")");
        } else {
            tvRgb.setText("Colour sample not saved for this batch");
        }

        // ---- Shelf-life (advice eka moisture eken anuwa) ----
        HoneyReading fake = new HoneyReading();
        fake.moisture = moisture; fake.ph = ph; fake.tds = tds; fake.temp = temp;
        fake.r = r >= 0 ? r : 180; fake.g = g >= 0 ? g : 130; fake.b = bl >= 0 ? bl : 50;
        HoneyResult res = HoneyAnalyzer.analyze(fake);
        ((TextView) findViewById(R.id.tvShelf)).setText(shelfLife);
        ((TextView) findViewById(R.id.tvAdvice)).setText(res.adviceEn + "\n" + res.adviceSi);

        // ---- Info ----
        ((TextView) findViewById(R.id.tvInfo)).setText(
                "Hive / Batch:  " + hive + "\nLocation:  " + location + "\nSaved on:  " + date
                        + "\nBatch ID:  " + (id == null ? "-" : id.substring(0, Math.min(8, id.length()))));

        // ---- Share ----
        final String report = "HoneyChecker report\n"
                + "Batch: " + hive + " (" + location + ")\nDate: " + date + "\n"
                + "Purity: " + score + "% (Grade " + grade + ")\n"
                + String.format(Locale.US, "Moisture %.1f%% | pH %.2f | TDS %.0f ppm | Temp %.1f C\n", moisture, ph, tds, temp)
                + "Colour: " + colorGrade + "\nShelf-life: " + shelfLife
                + (adulterated ? "\nWARNING: Possible adulteration" : "");
        findViewById(R.id.btnShare).setOnClickListener(v -> {
            Intent s = new Intent(Intent.ACTION_SEND);
            s.setType("text/plain");
            s.putExtra(Intent.EXTRA_TEXT, report);
            startActivity(Intent.createChooser(s, "Share report"));
        });

        // ---- Delete ----
        findViewById(R.id.btnDelete).setOnClickListener(v -> {
            if (id == null) return;
            new AlertDialog.Builder(this).setTitle("Delete this batch?")
                    .setPositiveButton("Delete", (d, w) ->
                            FirebaseFirestore.getInstance().collection("batches").document(id).delete()
                                    .addOnSuccessListener(x -> {
                                        Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show();
                                        finish();
                                    })
                                    .addOnFailureListener(e ->
                                            Toast.makeText(this, "Delete failed: " + e.getMessage(), Toast.LENGTH_LONG).show()))
                    .setNegativeButton("Cancel", null).show();
        });
    }

    private void addRow(LinearLayout parent, String label, String value, String range, boolean ok) {
        View row = getLayoutInflater().inflate(R.layout.row_param, parent, false);
        ((TextView) row.findViewById(R.id.tvLabel)).setText(label);
        ((TextView) row.findViewById(R.id.tvValue)).setText(value);
        ((TextView) row.findViewById(R.id.tvRange)).setText("Normal: " + range);
        TextView st = row.findViewById(R.id.tvOk);
        st.setText(ok ? "✔" : "⚠");
        st.setTextColor(Color.parseColor(ok ? "#2E7D32" : "#C62828"));
        parent.addView(row);
    }
}