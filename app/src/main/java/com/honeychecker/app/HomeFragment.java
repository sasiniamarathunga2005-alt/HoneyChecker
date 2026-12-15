package com.honeychecker.app;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.card.MaterialCardView;

import java.util.Locale;

public class HomeFragment extends Fragment {

    public HomeFragment() { super(R.layout.fragment_home); }

    private String verdict(int s) {
        if (s >= 90) return "Excellent quality";
        if (s >= 75) return "Good quality";
        if (s >= 60) return "Average - re-check sample";
        return "Poor / suspect sample";
    }

    @Override public void onViewCreated(@NonNull View v, Bundle b) {
        SharedViewModel vm = new ViewModelProvider(requireActivity()).get(SharedViewModel.class);

        RingView ring = v.findViewById(R.id.ring);
        TextView tvVerdict = v.findViewById(R.id.tvVerdict);
        TextView tvColorChip = v.findViewById(R.id.tvColorChip);
        MaterialCardView cardAlert = v.findViewById(R.id.cardAlert);
        TextView tvAlert = v.findViewById(R.id.tvAlert);
        TextView tvMoisture = v.findViewById(R.id.tvMoisture);
        TextView tvPh = v.findViewById(R.id.tvPh);
        TextView tvTds = v.findViewById(R.id.tvTds);
        TextView tvTemp = v.findViewById(R.id.tvTemp);
        MaterialCardView swatch = v.findViewById(R.id.swatch);
        TextView tvColor = v.findViewById(R.id.tvColor);
        TextView tvShelf = v.findViewById(R.id.tvShelf);
        TextView tvAdvice = v.findViewById(R.id.tvAdvice);

        v.findViewById(R.id.btnSave).setOnClickListener(x -> ((MainActivity) requireActivity()).saveBatch());

        vm.reading.observe(getViewLifecycleOwner(), r ->
        {
            HoneyResult res = vm.result.getValue();
            if (r == null || res == null) return;

            ring.set(res.score, "Grade " + res.grade, res.gradeColor);
            tvVerdict.setText(verdict(res.score));
            tvColorChip.setText(res.colorGrade);

            tvMoisture.setText(String.format(Locale.US, "%.1f %%", r.moisture));
            tvPh.setText(String.format(Locale.US, "%.2f", r.ph));
            tvTds.setText(String.format(Locale.US, "%.0f ppm", r.tds));
            tvTemp.setText(String.format(Locale.US, "%.1f °C", r.temp));

            swatch.setCardBackgroundColor(Color.rgb(clamp(r.r), clamp(r.g), clamp(r.b)));
            tvColor.setText(res.colorGrade);

            if (res.alertLevel > 0) {
                cardAlert.setVisibility(View.VISIBLE);
                cardAlert.setCardBackgroundColor(Color.parseColor(res.alertLevel == 2 ? "#C62828" : "#F9A825"));
                tvAlert.setText("⚠ " + res.alertText);
            } else {
                cardAlert.setVisibility(View.GONE);
            }

            tvShelf.setText(res.shelfLife);
            tvAdvice.setText(res.adviceEn + "\n" + res.adviceSi);
        });
    }

    private int clamp(int x) { return Math.max(0, Math.min(255, x));
    }
}
