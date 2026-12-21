package fr.pulse.widgets;

import android.content.Context;
import android.content.SharedPreferences;

/** Réglages de l'appli, stockés uniquement sur le téléphone. */
final class Prefs {
    static final String CPU_AUTO = "auto";
    static final String CPU_IDLE = "idle";
    static final String CPU_FREQ = "freq";
    static final String CPU_HEADROOM = "headroom";

    private Prefs() {}

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("pulse", Context.MODE_PRIVATE);
    }

    /** true = service résident (mise à jour au déverrouillage) ; false = toutes les 15 min. */
    static boolean unlockMode(Context c) {
        return get(c).getBoolean("unlock_mode", true);
    }

    static void setUnlockMode(Context c, boolean on) {
        get(c).edit().putBoolean("unlock_mode", on).apply();
    }

    static String cpuMethod(Context c) {
        return get(c).getString("cpu_method", CPU_AUTO);
    }

    static void setCpuMethod(Context c, String method) {
        get(c).edit().putString("cpu_method", method).apply();
    }
}
