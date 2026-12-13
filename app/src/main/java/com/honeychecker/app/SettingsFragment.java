package com.honeychecker.app;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

public class SettingsFragment extends Fragment {

    public SettingsFragment() { super(R.layout.fragment_settings); }

    @Override public void onViewCreated(@NonNull View v, Bundle b) {
        SharedViewModel vm = new ViewModelProvider(requireActivity()).get(SharedViewModel.class);
        MainActivity act = (MainActivity) requireActivity();

        TextView tvConn = v.findViewById(R.id.tvConnStatus);
        TextView tvMode = v.findViewById(R.id.tvDataMode);
        Button btn = v.findViewById(R.id.btnConnect);

        btn.setOnClickListener(x -> act.onConnectClicked());

        vm.status.observe(getViewLifecycleOwner(), tvConn::setText);
        vm.connected.observe(getViewLifecycleOwner(), c -> btn.setText(c ? "Disconnect" : "Connect to device"));

        vm.demo.observe(getViewLifecycleOwner(), sample -> tvMode.setText(sample
                ? "Showing SAMPLE data (no device connected)"
                : "Showing LIVE data from the ESP32"));
    }
}