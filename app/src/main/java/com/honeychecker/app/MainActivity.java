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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Host activity: header + fragment container + bottom navigation.
 * Device connect wela nethnam SAMPLE data (scenarios 3k) pennanawa.
 * ESP32 eken real data awama sample data nawathinawa, disconnect unama ayeth sample data enawa.
 */
public class MainActivity extends AppCompatActivity implements BleManager.Listener {

    // ---- Sample data: scenarios 3k ----
    private static final long SAMPLE_INTERVAL_MS = 4000;   // wenas wena welawa (ms). 4000 = sekan 4k
    private static final int TICKS_PER_SCENARIO = 4;       // scenario ekak tick 4k wage pennanawa

    // moisture, pH, TDS, temp, R, G, B
    private static final double[][] SCENARIOS = {
            {17.5, 3.9, 180, 27, 210, 150, 50},    // 1) Pure honey            -> Grade A
            {20.5, 4.4,  90, 28, 225, 175, 80},    // 2) Borderline            -> Grade B + yellow caution
            {22.5, 4.9,  35, 28, 245, 235, 200}    // 3) Adulterated / watery  -> Fail + red warning
    };
    private final double[] cur = SCENARIOS[0].clone();
    private int tick = 0;

    // ---- Real data smoothing: kalin readings 7k eke median (gauges jump wenna eka adu karanna) ----
    private static final int SMOOTH_N = 7;
    private final ArrayDeque<HoneyReading> window = new ArrayDeque<>();

    private BleManager ble;
    private SharedViewModel vm;
    private TextView tvStatus, tvHeaderTitle, tvHeaderSub;

    private boolean connected = false;     // BLE fully connected (notifications on)
    private boolean liveActive = false;    // real data mode (connected ho reading awa) -> sample data off
    private boolean gotLive = false;       // ESP32 eken real reading ekak awada
    private boolean sampleOn = false;
    private String lastStatus = "Not connected";

    private final List<BluetoothDevice> devices = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private ArrayAdapter<String> scanAdapter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();

    private final Runnable sampleTick = new Runnable() {
        @Override public void run() {
            if (!sampleOn || liveActive) return;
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

        // Android 15+ edge-to-edge walata status bar eka header ekata overlap wenna nethi wenna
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

        startSample();   // app eka open unama sample data pennanna patan gannawa
    }

    // ---------- Header chip ----------
    private void updateChip() {
        String t;
        if (connected && !gotLive) t = "● Waiting for data";
        else if (connected || liveActive) t = "● Connected";
        else if (lastStatus.startsWith("Scanning") || lastStatus.startsWith("Connecting")
                || lastStatus.startsWith("Connected")) t = "○ " + lastStatus;
        else if (sampleOn) t = "● Sample data";
        else t = "○ " + lastStatus;
        tvStatus.setText(t);
    }

    // ---------- Fragments walata call karanna puluwan methods ----------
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

    // ---------- Data publish ----------
    private void publish(HoneyReading r) {
        vm.result.setValue(HoneyAnalyzer.analyze(r));   // result mulin, passe reading
        vm.reading.setValue(r);
    }

    // ---------- Sample data (device nathi welawata) ----------
    private void startSample() {
        if (sampleOn || liveActive) return;      // real data thiyenakota sample patan ganna epa
        sampleOn = true;
        vm.demo.setValue(true);                  // "demo" LiveData = "sample data on"
        updateChip();
        handler.post(sampleTick);
    }

    private void stopSample() {
        handler.removeCallbacks(sampleTick);     // pending tick eka hari cancel karanna
        if (!sampleOn) return;
        sampleOn = false;
        vm.demo.setValue(false);
        updateChip();
    }

    private int clampI(int v) { return Math.max(0, Math.min(255, v)); }

    /** Scenario 3k athara wenas wenawa. Value eka podi podi target ekata yanawa. */
    private HoneyReading nextSample() {
        double[] target = SCENARIOS[(tick / TICKS_PER_SCENARIO) % SCENARIOS.length];
        tick++;
        double[] jitter = {0.25, 0.05, 8, 0.3, 3, 3, 3};
        for (int i = 0; i < cur.length; i++) {
            cur[i] += (target[i] - cur[i]) * 0.6 + (rnd.nextDouble() - 0.5) * jitter[i];
        }
        HoneyReading r = new HoneyReading();
        r.moisture = cur[0];
        r.ph = cur[1];
        r.tds = cur[2];
        r.temp = cur[3];
        r.r = clampI((int) Math.round(cur[4]));
        r.g = clampI((int) Math.round(cur[5]));
        r.b = clampI((int) Math.round(cur[6]));
        return r;
    }

    // ---------- Real data smoothing (median) ----------
    private double median(double[] v) {
        double[] c = v.clone();
        Arrays.sort(c);
        int k = c.length;
        return k % 2 == 1 ? c[k / 2] : (c[k / 2 - 1] + c[k / 2]) / 2;
    }

    private HoneyReading smooth(HoneyReading r) {
        window.addLast(r);
        if (window.size() > SMOOTH_N) window.removeFirst();
        int n = window.size();
        double[] m = new double[n], ph = new double[n], tds = new double[n], tp = new double[n];
        double[] rr = new double[n], gg = new double[n], bb = new double[n];
        int i = 0;
        for (HoneyReading x : window) {
            m[i] = x.moisture; ph[i] = x.ph; tds[i] = x.tds; tp[i] = x.temp;
            rr[i] = x.r; gg[i] = x.g; bb[i] = x.b; i++;
        }
        HoneyReading a = new HoneyReading();
        a.moisture = median(m);
        a.ph = median(ph);
        a.tds = median(tds);
        a.temp = median(tp);
        a.r = (int) Math.round(median(rr));
        a.g = (int) Math.round(median(gg));
        a.b = (int) Math.round(median(bb));
        return a;
    }

    // ---------- BLE callbacks ----------
    @Override public void onStatus(String status, boolean isConnected) {
        connected = isConnected;
        lastStatus = status;
        vm.status.setValue(status);
        vm.connected.setValue(isConnected);

        if (isConnected) {
            liveActive = true;                   // connect unama sample data nawathinawa
            stopSample();
        } else if (status.startsWith("Disconnected")) {
            liveActive = false;                  // disconnect unama witharak ayeth sample data
            gotLive = false;
            window.clear();
            startSample();
        }
        updateChip();
    }

    @Override public void onReading(HoneyReading r) {
        liveActive = true;                       // ESP32 eken real reading ekak awa
        gotLive = true;
        stopSample();                            // sample data kisiwita mix wenna ba
        publish(smooth(r));
        updateChip();
    }

    @SuppressLint("MissingPermission")
    @Override public void onDeviceFound(BluetoothDevice dev) {
        if (devices.contains(dev) || scanAdapter == null) return;
        devices.add(dev);
        String devName = dev.getName() != null ? dev.getName() : "Unknown device";
        names.add(devName + "\n" + dev.getAddress());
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