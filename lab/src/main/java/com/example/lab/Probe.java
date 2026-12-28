package com.example.lab;

public class Probe extends android.app.Activity {
    public void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        android.widget.TextView text = new android.widget.TextView(this);
        text.setPadding(40, 100, 40, 40);
        String target = "com.example.cwtarget";
        String result;
        try {
            getPackageManager().getPackageInfo(target, 0);
            result = target.equals(getPackageName()) ? "Target ready" : "Lookup succeeded";
        } catch (Exception e) {
            result = "Lookup unavailable · " + e.getClass().getSimpleName();
        }
        text.setText(getPackageName() + "\n" + result);
        android.util.Log.i("CWProbe", getPackageName() + " " + result);
        setContentView(text);
    }
}
