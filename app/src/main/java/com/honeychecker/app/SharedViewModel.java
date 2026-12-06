package com.honeychecker.app;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

/** Tab 4ma share karana data. MainActivity eka update karanawa, fragments observe karanawa. */
public class SharedViewModel extends ViewModel {
    public final MutableLiveData<HoneyReading> reading = new MutableLiveData<>();
    public final MutableLiveData<HoneyResult> result = new MutableLiveData<>();
    public final MutableLiveData<String> status = new MutableLiveData<>("Not connected");
    public final MutableLiveData<Boolean> connected = new MutableLiveData<>(false);
    public final MutableLiveData<Boolean> demo = new MutableLiveData<>(false);
}
