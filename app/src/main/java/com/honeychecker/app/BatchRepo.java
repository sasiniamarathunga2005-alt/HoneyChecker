package com.honeychecker.app;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class BatchRepo {
    public static void save(HoneyReading r, HoneyResult res, String hive, String location,
                            OnCompleteListener<DocumentReference> done) {
        Map<String, Object> m = new HashMap<>();
        m.put("hive", hive);
        m.put("location", location);
        m.put("ts", System.currentTimeMillis());
        m.put("moisture", r.moisture);
        m.put("ph", r.ph);
        m.put("tds", r.tds);
        m.put("temp", r.temp);
        m.put("r", r.r);
        m.put("g", r.g);
        m.put("b", r.b);
        m.put("colorGrade", res.colorGrade);
        m.put("score", res.score);
        m.put("grade", res.grade);
        m.put("shelfLife", res.shelfLife);
        m.put("adulterated", res.alertLevel == 2);
        FirebaseFirestore.getInstance().collection("batches").add(m).addOnCompleteListener(done);
    }
}