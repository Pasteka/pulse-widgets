package fr.pulse.widgets;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * Historique du niveau de batterie sur 24 h (courbe et autonomie estimée). Stocké sur le téléphone.
 * Chaque point : {heure, niveau, branché (1/0)}.
 */
final class History {
    static final long WINDOW = 24L * 3600 * 1000;
    private static final String KEY = "battery_history";

    private History() {}

    static synchronized void record(Context c, SystemStats s) {
        if (s.batteryPct < 0) return;
        List<long[]> pts = load(c);
        long plugged = s.plugged ? 1 : 0;
        if (!pts.isEmpty()) {
            long[] last = pts.get(pts.size() - 1);
            if (s.time - last[0] < 60_000 && last[1] == s.batteryPct && last[2] == plugged) return;
        }
        pts.add(new long[] {s.time, s.batteryPct, plugged});
        long cutoff = s.time - WINDOW - 3600_000;
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, pts.size() - 500);
        for (int i = start; i < pts.size(); i++) {
            long[] p = pts.get(i);
            if (p[0] < cutoff) continue;
            if (sb.length() > 0) sb.append(';');
            sb.append(p[0]).append(':').append(p[1]).append(':').append(p[2]);
        }
        Prefs.get(c).edit().putString(KEY, sb.toString()).apply();
    }

    static synchronized List<long[]> load(Context c) {
        List<long[]> out = new ArrayList<>();
        String raw = Prefs.get(c).getString(KEY, "");
        if (raw == null || raw.isEmpty()) return out;
        for (String item : raw.split(";")) {
            String[] f = item.split(":");
            if (f.length < 2) continue;
            try {
                long plugged = f.length > 2 ? Long.parseLong(f[2]) : 0;
                out.add(new long[] {Long.parseLong(f[0]), Long.parseLong(f[1]), plugged});
            } catch (NumberFormatException ignored) {
                // entrée abîmée : ignorée
            }
        }
        return out;
    }

    /**
     * Vitesse de décharge (% par heure) sur la décharge en cours, depuis le dernier débranchement
     * (12 h au plus). NaN tant qu'il n'y a pas au moins 1 h et 3 % de recul.
     */
    static double drainPerHour(List<long[]> pts, long now) {
        if (pts.size() < 2) return Double.NaN;
        long[] last = pts.get(pts.size() - 1);
        if (last[2] == 1) return Double.NaN;
        int i = pts.size() - 1;
        while (i > 0 && pts.get(i - 1)[2] == 0 && now - pts.get(i - 1)[0] <= 12 * 3600_000L) i--;
        long[] first = pts.get(i);
        double hours = (last[0] - first[0]) / 3600_000.0;
        long drop = first[1] - last[1];
        if (hours < 1 || drop < 3) return Double.NaN;
        return drop / hours;
    }
}
