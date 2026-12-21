package fr.pulse.widgets;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/** Historique du niveau de batterie sur 24 h, pour la petite courbe. Stocké sur le téléphone. */
final class History {
    static final long WINDOW = 24L * 3600 * 1000;
    private static final String KEY = "battery_history";

    private History() {}

    static synchronized void record(Context c, SystemStats s) {
        if (s.batteryPct < 0) return;
        List<long[]> pts = load(c);
        if (!pts.isEmpty()) {
            long[] last = pts.get(pts.size() - 1);
            if (s.time - last[0] < 60_000 && last[1] == s.batteryPct) return;
        }
        pts.add(new long[] {s.time, s.batteryPct});
        long cutoff = s.time - WINDOW - 3600_000;
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, pts.size() - 400);
        for (int i = start; i < pts.size(); i++) {
            long[] p = pts.get(i);
            if (p[0] < cutoff) continue;
            if (sb.length() > 0) sb.append(';');
            sb.append(p[0]).append(':').append(p[1]);
        }
        Prefs.get(c).edit().putString(KEY, sb.toString()).apply();
    }

    static synchronized List<long[]> load(Context c) {
        List<long[]> out = new ArrayList<>();
        String raw = Prefs.get(c).getString(KEY, "");
        if (raw == null || raw.isEmpty()) return out;
        for (String item : raw.split(";")) {
            int k = item.indexOf(':');
            if (k <= 0) continue;
            try {
                out.add(new long[] {Long.parseLong(item.substring(0, k)), Long.parseLong(item.substring(k + 1))});
            } catch (NumberFormatException ignored) {
                // entrée abîmée : ignorée
            }
        }
        return out;
    }
}
