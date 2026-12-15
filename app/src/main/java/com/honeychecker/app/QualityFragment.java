package com.honeychecker.app;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.card.MaterialCardView;

public class QualityFragment extends Fragment
{

    public QualityFragment() { super(R.layout.fragment_quality);
    }

    @Override public void onViewCreated(@NonNull View v, Bundle b)
    {
        SharedViewModel vm = new ViewModelProvider(requireActivity()).get(SharedViewModel.class);

        GaugeView gMoisture = v.findViewById(R.id.gMoisture);
        GaugeView gPh = v.findViewById(R.id.gPh);
        GaugeView gTds = v.findViewById(R.id.gTds);
        GaugeView gTemp = v.findViewById(R.id.gTemp);
        MaterialCardView swatch = v.findViewById(R.id.swatch);
        TextView tvColor = v.findViewById(R.id.tvColor);

        // label, unit, min, max, okFrom, okTo
        gMoisture.setup("Moisture", "%", 10, 30, 14, 20);
        gPh.setup("pH", "", 2, 7, 3.4f, 4.5f);
        gTds.setup("TDS", "ppm", 0, 800, 60, 400);
        gTemp.setup("Temp", "°C", 0, 60, 20, 32);

        vm.reading.observe(getViewLifecycleOwner(), r ->
        {
            if (r == null) return;
            gMoisture.setValue((float) r.moisture);
            gPh.setValue((float) r.ph);
            gTds.setValue((float) r.tds);
            gTemp.setValue((float) r.temp);
            swatch.setCardBackgroundColor(Color.rgb(clamp(r.r), clamp(r.g), clamp(r.b)));
            tvColor.setText(HoneyAnalyzer.colorGrade(r.r, r.g, r.b));
        });
    }


    private int clamp(int x) { return Math.max(0, Math.min(255, x));
    }
}

    private int clamp(int x) { return Math.max(0, Math.min(255, x)); }
}

