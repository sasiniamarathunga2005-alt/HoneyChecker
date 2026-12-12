package com.honeychecker.app;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Kalin HistoryActivity eka thibba eka. Dan bottom nav tab ekak. */
public class HistoryFragment extends Fragment {

    static class Item {
        String id, hive, location, grade, colorGrade, shelfLife;
        long ts;
        int score;
        double moisture, ph, tds, temp;
        boolean adulterated;
        int r = -1, g = -1, b = -1;
    }

    private final List<Item> items = new ArrayList<>();
    private Adapter adapter;
    private TextView tvSummary;

    public HistoryFragment() { super(R.layout.fragment_history); }

    @Override
    public void onViewCreated(@NonNull View v, Bundle b) {
        tvSummary = v.findViewById(R.id.tvSummary);
        RecyclerView rv = v.findViewById(R.id.recycler);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new Adapter();
        rv.setAdapter(adapter);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (adapter != null) load();
    }

    private void load() {
        FirebaseFirestore.getInstance().collection("batches")
                .orderBy("ts", Query.Direction.DESCENDING).limit(200).get()
                .addOnSuccessListener(snap -> {
                    if (!isAdded()) return;
                    items.clear();
                    double sum = 0;
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Item it = new Item();
                        it.id = d.getId();
                        it.hive = d.getString("hive");
                        it.location = d.getString("location");
                        it.grade = d.getString("grade");
                        it.colorGrade = d.getString("colorGrade");
                        it.shelfLife = d.getString("shelfLife");
                        it.ts = d.getLong("ts") == null ? 0 : d.getLong("ts");
                        it.score = d.getLong("score") == null ? 0 : d.getLong("score").intValue();
                        it.moisture = d.getDouble("moisture") == null ? 0 : d.getDouble("moisture");
                        it.ph = d.getDouble("ph") == null ? 0 : d.getDouble("ph");
                        it.tds = d.getDouble("tds") == null ? 0 : d.getDouble("tds");
                        it.temp = d.getDouble("temp") == null ? 0 : d.getDouble("temp");
                        it.adulterated = Boolean.TRUE.equals(d.getBoolean("adulterated"));
                        it.r = d.getLong("r") == null ? -1 : d.getLong("r").intValue();
                        it.g = d.getLong("g") == null ? -1 : d.getLong("g").intValue();
                        it.b = d.getLong("b") == null ? -1 : d.getLong("b").intValue();
                        sum += it.score;
                        items.add(it);
                    }
                    tvSummary.setText(items.isEmpty() ? "No batches saved yet"
                            : String.format(Locale.US, "Batches: %d   |   Average purity: %.0f%%", items.size(), sum / items.size()));
                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) Toast.makeText(requireContext(), "Load failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void confirmDelete(Item it) {
        new AlertDialog.Builder(requireContext()).setTitle("Delete this batch?")
                .setPositiveButton("Delete", (d, w) ->
                        FirebaseFirestore.getInstance().collection("batches").document(it.id).delete()
                                .addOnSuccessListener(x -> { if (isAdded()) load(); }))
                .setNegativeButton("Cancel", null).show();
    }

    class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            TextView title, date, score, detail;
            VH(View v) {
                super(v);
                title = v.findViewById(R.id.tvTitle);
                date = v.findViewById(R.id.tvDate);
                score = v.findViewById(R.id.tvItemScore);
                detail = v.findViewById(R.id.tvDetail);
            }
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_batch, p, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int i) {
            Item it = items.get(i);
            h.title.setText(it.hive + (it.location == null || it.location.isEmpty() ? "" : "  •  " + it.location));
            h.date.setText(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(it.ts)));
            h.score.setText(it.score + "% (" + it.grade + ")");
            h.score.setTextColor(Color.parseColor(it.score >= 90 ? "#2E7D32" : it.score >= 75 ? "#7CB342" : it.score >= 60 ? "#F9A825" : "#C62828"));
            h.detail.setText(String.format(Locale.US, "Moisture %.1f%%  pH %.2f  TDS %.0f  %.1f°C\n%s  •  Shelf-life: %s%s",
                    it.moisture, it.ph, it.tds, it.temp, it.colorGrade, it.shelfLife,
                    it.adulterated ? "\n⚠ Possible adulteration" : ""));
            h.itemView.setOnClickListener(v -> BatchDetailActivity.start(requireContext(), it));
            h.itemView.setOnLongClickListener(v -> { confirmDelete(it); return true; });
        }

        @Override
        public int getItemCount() { return items.size(); }
    }
}