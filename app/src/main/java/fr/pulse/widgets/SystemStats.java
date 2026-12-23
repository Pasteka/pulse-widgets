package fr.pulse.widgets;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.PowerManager;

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
    /** Charge de chaque cœur (0..1) et fréquence maximale du moment, null si illisible. */
    float[] cores;
    float peakGhz = Float.NaN;
    /** 0 frais, 1 normal, 2 chaud, 3 très chaud (température batterie + état thermique d'Android). */
    int thermal = 1;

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

        if (measureCpu) s.setCpu(CpuProbe.measure(c, Prefs.cpuMethod(c)), CpuProbe.cores());

        int status = PowerManager.THERMAL_STATUS_NONE;
        PowerManager pm = c.getSystemService(PowerManager.class);
        if (pm != null) status = pm.getCurrentThermalStatus();
        float t = Float.isNaN(s.tempC) ? 30f : s.tempC;
        if (t >= 41 || status >= PowerManager.THERMAL_STATUS_SEVERE) s.thermal = 3;
        else if (t >= 36 || status >= PowerManager.THERMAL_STATUS_MODERATE) s.thermal = 2;
        else if (t >= 27 || status >= PowerManager.THERMAL_STATUS_LIGHT) s.thermal = 1;
        else s.thermal = 0;
        return s;
    }

    /** Résultat d'une mesure du processeur (elle dure environ une seconde, d'où une étape à part). */
    void setCpu(CpuProbe.Result r, CpuProbe.Cores k) {
        cpuPct = r == null ? -1 : r.pct;
        cpuSource = r == null ? "" : r.source;
        cores = k == null ? null : k.ratios;
        peakGhz = k == null ? Float.NaN : k.peakGhz;
    }

    /** Garde la dernière mesure du processeur en attendant la suivante. */
    void keepCpu(SystemStats old) {
        if (old == null) return;
        cpuPct = old.cpuPct;
        cpuSource = old.cpuSource;
        cores = old.cores;
        peakGhz = old.peakGhz;
    }

    String thermalText() {
        switch (thermal) {
            case 0:
                return "Frais";
            case 2:
                return "Chaud";
            case 3:
                return "Très chaud";
            default:
                return "Normal";
        }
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
