package com.honeychecker.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;


public class MainActivity extends AppCompatActivity implements BleManager.Listener {

    private static final long SAMPLE_INTERVAL_MS = 4000;

    private BleManager ble;
    private SharedViewModel vm;
    private TextView tvStatus, tvHeaderTitle, tvHeaderSub;
    private boolean connected = false, sampleOn = false;
    private String lastStatus = "Not connected";

    private final List<BluetoothDevice> devices = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private ArrayAdapter<String> scanAdapter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();

    private double sM = 18.0, sPh = 3.9, sTds = 180, sTemp = 27;
    private final int sR = 210, sG = 150, sB = 50;

    private final Runnable sampleTick = new Runnable() {
        @Override public void run() {
            if (!sampleOn) return;
            publish(nextSample());
            handler.postDelayed(this, SAMPLE_INTERVAL_MS);
        }
    };

    private final ActivityResultLauncher<String[]> permLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), r -> {
                if (hasPerms()) showScanDialog();
                else Toast.makeText(this, "Bluetooth permission is required", Toast.LENGTH_LONG).show();
            });

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        vm = new ViewModelProvider(this).get(SharedViewModel.class);
        ble = new BleManager(this, this);

        tvStatus = findViewById(R.id.tvStatus);
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle);
        tvHeaderSub = findViewById(R.id.tvHeaderSub);
        View header = findViewById(R.id.header);
        BottomNavigationView nav = findViewById(R.id.bottomNav);

        final int padTop = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(header.getPaddingLeft(), padTop + bars.top, header.getPaddingRight(), header.getPaddingBottom());
            return insets;
        });

        tvStatus.setOnClickListener(v -> onConnectClicked());
        updateChip();

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment f; String t, s;
            if (id == R.id.nav_home)         { f = new HomeFragment();     t = "HoneyChecker";        s = "Your honey quality overview"; }
            else if (id == R.id.nav_quality) { f = new QualityFragment();  t = "Quality Monitoring";  s = "Latest sensor readings"; }
            else if (id == R.id.nav_history) { f = new HistoryFragment();  t = "Batch History";       s = "Saved honey samples"; }
            else                             { f = new SettingsFragment(); t = "Settings";            s = "Device connection"; }
            tvHeaderTitle.setText(t);
            tvHeaderSub.setText(s);
            getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
            return true;
        });
        if (savedInstanceState == null) nav.setSelectedItemId(R.id.nav_home);

        startSample();
    }

    private void updateChip() {
        String t;
        if (connected) t = "● Connected";
        else if (lastStatus.startsWith("Scanning") || lastStatus.startsWith("Connecting")
                || lastStatus.startsWith("Connected")) t = "○ " + lastStatus;
        else if (sampleOn) t = "● Sample data";
        else t = "○ " + lastStatus;
        tvStatus.setText(t);
    }

    public void onConnectClicked() {
        if (connected) { ble.disconnect(); return; }
        if (!ble.isBluetoothOn()) {
            Toast.makeText(this, "Please turn on Bluetooth", Toast.LENGTH_SHORT).show();
            return;
        }
        if (hasPerms()) showScanDialog(); else permLauncher.launch(requiredPerms());
    }

    public void saveBatch() {
        final HoneyReading r = vm.reading.getValue();
        final HoneyResult res = vm.result.getValue();
        if (r == null || res == null) {
            Toast.makeText(this, "No reading yet", Toast.LENGTH_SHORT).show();
            return;
        }
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_save, null);
        EditText etHive = v.findViewById(R.id.etHive);
        EditText etLoc = v.findViewById(R.id.etLocation);
        new AlertDialog.Builder(this).setTitle("Save batch").setView(v)
                .setPositiveButton("Save", (d, w) -> {
                    String hive = etHive.getText().toString().trim();
                    if (hive.isEmpty()) hive = "Unnamed hive";
                    BatchRepo.save(r, res, hive, etLoc.getText().toString().trim(), task ->
                            Toast.makeText(this, task.isSuccessful() ? "Saved ✔" : "Save failed: " + task.getException(),
                                    Toast.LENGTH_LONG).show());
                })
                .setNegativeButton("Cancel", null).show();
    }


    private void publish(HoneyReading r) {
        vm.result.setValue(HoneyAnalyzer.analyze(r));
        vm.reading.setValue(r);
    }

    private void startSample() {
        if (sampleOn) return;
        sampleOn = true;
        vm.demo.setValue(true);
        updateChip();
        handler.post(sampleTick);
    }

    private void stopSample() {
        if (!sampleOn) return;
        sampleOn = false;
        vm.demo.setValue(false);
        handler.removeCallbacks(sampleTick);
        updateChip();
    }

    private double clampD(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    private int clampI(int v) { return Math.max(0, Math.min(255, v)); }

    private HoneyReading nextSample() {
        sM    = clampD(sM    + (rnd.nextDouble() - 0.5) * 0.6, 16, 22);
        sPh   = clampD(sPh   + (rnd.nextDouble() - 0.5) * 0.12, 3.4, 4.6);
        sTds  = clampD(sTds  + (rnd.nextDouble() - 0.5) * 20, 90, 350);
        sTemp = clampD(sTemp + (rnd.nextDouble() - 0.5) * 0.6, 24, 30);
        HoneyReading r = new HoneyReading();
        r.moisture = sM;
        r.ph = sPh;
        r.tds = sTds;
        r.temp = sTemp;
        r.r = clampI(sR + rnd.nextInt(5) - 2);
        r.g = clampI(sG + rnd.nextInt(5) - 2);
        r.b = clampI(sB + rnd.nextInt(5) - 2);
        return r;
    }

    @Override public void onStatus(String status, boolean isConnected) {
        connected = isConnected;
        lastStatus = status;
        vm.status.setValue(status);
        vm.connected.setValue(isConnected);
        if (isConnected) stopSample(); else startSample();
        updateChip();
    }

    @Override public void onReading(HoneyReading r) {

        publish(r);

        vm.result.setValue(HoneyAnalyzer.analyze(r));
        vm.reading.setValue(r);

    }

    @SuppressLint("MissingPermission")
    @Override public void onDeviceFound(BluetoothDevice dev) {
        if (devices.contains(dev) || scanAdapter == null) return;
        devices.add(dev);
        names.add(dev.getName() + "\n" + dev.getAddress());
        scanAdapter.notifyDataSetChanged();
    }

    // ---------- Permissions & scan dialog ----------
    private String[] requiredPerms() {
        if (Build.VERSION.SDK_INT >= 31)
            return new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT};
        return new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    private boolean hasPerms() {
        for (String p : requiredPerms())
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }

    private void showScanDialog() {
        devices.clear();
        names.clear();
        scanAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names);
        new AlertDialog.Builder(this).setTitle("Select HoneyCheck device")
                .setAdapter(scanAdapter, (d, which) -> ble.connect(devices.get(which)))
                .setNegativeButton("Cancel", (d, w) -> ble.stopScan())
                .show();
        ble.startScan();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(sampleTick);
        ble.disconnect();
    }
}