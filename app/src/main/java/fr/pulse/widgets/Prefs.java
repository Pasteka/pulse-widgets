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

    // ---------- Apparence ----------

    static int getInt(Context c, String key, int def) {
        return get(c).getInt(key, def);
    }

    static void putInt(Context c, String key, int value) {
        get(c).edit().putInt(key, value).apply();
    }

    static boolean getBool(Context c, String key, boolean def) {
        return get(c).getBoolean(key, def);
    }

    static void putBool(Context c, String key, boolean value) {
        get(c).edit().putBoolean(key, value).apply();
    }

    // ---------- Page affichée par chaque widget Pulse ----------

    static int page(Context c, int widgetId) {
        return get(c).getInt("page_" + widgetId, 0);
    }

    static void setPage(Context c, int widgetId, int page) {
        get(c).edit().putInt("page_" + widgetId, page).apply();
    }
}
