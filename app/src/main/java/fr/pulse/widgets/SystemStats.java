package fr.pulse.widgets;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

/** Instantané batterie / RAM / CPU, lu sans aucune permission. */
final class SystemStats {
    long time;
    int batteryPct = -1;
    int status = BatteryManager.BATTERY_STATUS_UNKNOWN;
    boolean plugged;
    int voltageMv;
    float tempC = Float.NaN;
    /** Courant brut renvoyé par Android (µA sur les Pixel), signe compris. */
    int currentRaw = Integer.MIN_VALUE;
    float powerW = Float.NaN;
    int ramPct = -1;
    long ramUsed, ramTotal;
    int cpuPct = -1;
    String cpuSource = "";
    /** Temps restant avant charge complète (ms), -1 si inconnu. */
    long chargeTimeMs = -1;

    static SystemStats read(Context c, boolean measureCpu) {
        SystemStats s = new SystemStats();
        s.time = System.currentTimeMillis();

        // Valeur « collante » diffusée par le système : aucun récepteur réel n'est enregistré.
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null) {
            int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) s.batteryPct = Math.round(level * 100f / scale);
            s.status = b.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
            s.plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            s.voltageMv = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            int t = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            if (t != Integer.MIN_VALUE) s.tempC = t / 10f;
        }

        BatteryManager bm = c.getSystemService(BatteryManager.class);
        if (bm != null) {
            int cur = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (cur != Integer.MIN_VALUE && cur != 0) {
                s.currentRaw = cur;
                long ua = Math.abs((long) cur);
                if (ua < 10_000) ua *= 1000; // certains appareils donnent des mA
                if (s.voltageMv > 0) s.powerW = (ua / 1e6f) * (s.voltageMv / 1000f);
            }
            if (s.status == BatteryManager.BATTERY_STATUS_CHARGING) {
                s.chargeTimeMs = bm.computeChargeTimeRemaining();
            }
        }

        ActivityManager am = c.getSystemService(ActivityManager.class);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            if (mi.totalMem > 0) {
                s.ramTotal = mi.totalMem;
                s.ramUsed = mi.totalMem - mi.availMem;
                s.ramPct = Math.round(100f * s.ramUsed / mi.totalMem);
            }
        }

        if (measureCpu) {
            CpuProbe.Result r = CpuProbe.measure(c, Prefs.cpuMethod(c));
            if (r != null) {
                s.cpuPct = r.pct;
                s.cpuSource = r.source;
            }
        }
        return s;
    }

    String statusText() {
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING:
                return "En charge";
            case BatteryManager.BATTERY_STATUS_FULL:
                return "Chargée";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING:
                return plugged ? "Charge en pause" : "Décharge";
            case BatteryManager.BATTERY_STATUS_DISCHARGING:
                return "Décharge";
            default:
                return "Batterie";
        }
    }
}
