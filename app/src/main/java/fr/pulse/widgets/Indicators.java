package fr.pulse.widgets;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Ligne d'indicateurs de la page Météo : vent, humidité, UV, pollen.
 * Une seule échelle de couleurs pour tous, la même que les vigilances :
 * 0 ou 1 neutre, 2 jaune, 3 orange, 4 rouge. La couleur ne sert qu'à alerter.
 */
final class Indicators {
    /** Pollens fournis en France (Atmo France, Open-Meteo) : identifiant Breezy, nom, suivi par défaut. */
    static final String[] POLLEN_IDS = {"alder", "birch", "grass", "olive", "mugwort", "ragweed"};
    static final String[] POLLEN_NAMES = {"Aulne", "Bouleau", "Graminées", "Olivier", "Armoise", "Ambroisie"};
    static final String[] POLLEN_SEASONS = {
        "Janvier à juin", "Mars à juin", "Mars à août, surtout juin et juillet",
        "Avril à juin", "Juin à octobre", "Juin à octobre, parfois dès avril"
    };
    private static final boolean[] POLLEN_DEFAULT = {true, true, true, false, false, false};

    private static final Pattern WIND = Pattern.compile("(^|\\W)vents?(\\W|$)");

    static final class Item {
        final String text;
        final int level;

        Item(String text, int level) {
            this.text = text;
            this.level = level;
        }
    }

    private Indicators() {}

    static boolean tracked(Context c, int i) {
        return Prefs.getBool(c, "pollen_" + POLLEN_IDS[i], POLLEN_DEFAULT[i]);
    }

    /** Identifiants des pollens suivis. */
    static List<String> tracked(Context c) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < POLLEN_IDS.length; i++) if (tracked(c, i)) out.add(POLLEN_IDS[i]);
        return out;
    }

    // ---------- Vent ----------

    /**
     * Vitesse moyenne en temps normal ; rafales, en couleur, quand elles deviennent fortes :
     * jaune dès 60 km/h, orange dès 80, rouge dès 100. Si une vigilance vent est en cours,
     * sa couleur s'applique dès 50 km/h de rafales.
     */
    static Item wind(WeatherData w, WeatherData.Now n, long now) {
        double gust = n.gust;
        int level = 0;
        if (!Double.isNaN(gust)) {
            long g = Math.round(gust);
            if (g >= 100) level = 4;
            else if (g >= 80) level = 3;
            else if (g >= 60) level = 2;
            if (g >= 50) {
                for (WeatherData.Alert a : w.alerts) {
                    if (a.level < 2 || a.start > now || (a.end > 0 && a.end <= now)) continue;
                    if (isWind(a.headline)) level = Math.max(level, a.level);
                }
            }
            if (level > 0) return new Item("Raf. " + g + " km/h", level);
        }
        return Double.isNaN(n.wind) ? null : new Item(Math.round(n.wind) + " km/h", 0);
    }

    static boolean isWind(String headline) {
        return headline != null && WIND.matcher(headline.toLowerCase(Locale.FRANCE)).find();
    }

    // ---------- Humidité ----------

    static Item humidity(WeatherData.Now n) {
        return Double.isNaN(n.humidity) ? null : new Item(Math.round(n.humidity) + " %", 0);
    }

    // ---------- UV ----------

    /** Indice UV le plus haut qui reste à venir aujourd'hui (échelle de l'OMS : 3 modéré, 6 élevé, 8 très élevé). */
    static Item uv(WeatherData w, long now) {
        long end = Sun.dayStart(now, w.tz) + 24 * 3600_000L;
        double max = Double.NaN;
        for (WeatherData.Hour h : w.hours) {
            if (h.t + 3600_000L <= now || h.t >= end || Double.isNaN(h.uv)) continue;
            max = Double.isNaN(max) ? h.uv : Math.max(max, h.uv);
        }
        if (Double.isNaN(max)) {
            // Source sans détail par heure : maximum du jour, tant que le soleil n'est pas couché.
            WeatherData.Day d = w.day(now);
            if (d == null || Double.isNaN(d.uv)) return null;
            max = beforeSunset(w, now) ? d.uv : 0;
        }
        long v = Math.round(max);
        return new Item("UV " + v, v >= 8 ? 4 : v >= 6 ? 3 : v >= 3 ? 2 : 0);
    }

    private static boolean beforeSunset(WeatherData w, long now) {
        if (Double.isNaN(w.lat) || Double.isNaN(w.lon)) return true;
        long[] sun = Sun.times(w.lat, w.lon, w.tz, now);
        return sun[1] <= 0 || now < sun[1];
    }

    // ---------- Pollen ----------

    /**
     * Pollen suivi le plus fort du jour. Son nom reste neutre tant qu'il est faible (utile quand on
     * est allergique), jaune s'il est modéré, orange élevé, rouge très élevé.
     */
    static Item pollen(WeatherData w, long now, List<String> tracked) {
        WeatherData.Day d = w.day(now);
        if (d == null || d.pollens.isEmpty() || tracked.isEmpty()) return null;
        WeatherData.Pollen best = null;
        boolean any = false;
        for (WeatherData.Pollen p : d.pollens) {
            if (!tracked.contains(p.id)) continue;
            any = true;
            if (p.level < 0) continue;
            if (best == null || p.level > best.level || (p.level == best.level && p.amount > best.amount)) best = p;
        }
        if (!any) return null;
        if (best == null) return new Item("Aucun", 0);
        return new Item(name(best.id), Math.max(0, best.level));
    }

    static String name(String id) {
        for (int i = 0; i < POLLEN_IDS.length; i++) if (POLLEN_IDS[i].equals(id)) return POLLEN_NAMES[i];
        return id;
    }

    /** Seuils de concentration (grains/m³) utilisés par Breezy pour ces pollens : faible, modéré, élevé, très élevé. */
    private static int[] thresholds(String id) {
        switch (id) {
            case "alder":
            case "birch":
                return new int[] {10, 60, 100, 500};
            case "olive":
                return new int[] {20, 100, 200, 500};
            case "grass":
            case "mugwort":
            case "ragweed":
                return new int[] {3, 30, 50, 250};
            default:
                return null;
        }
    }

    /**
     * Niveau d'un pollen : -1 absent, 0 traces, 1 faible, 2 modéré, 3 élevé, 4 très élevé.
     * D'après la concentration ; à défaut, d'après le rang du libellé dans la liste des niveaux de la source.
     */
    static int pollenLevel(String id, double amount, String label, List<String> labels) {
        int[] th = thresholds(id);
        if (!Double.isNaN(amount) && th != null) {
            if (amount <= 0) return -1;
            int level = 0;
            for (int t : th) if (amount >= t) level++;
            return level;
        }
        int i = label == null ? -1 : labels.indexOf(label);
        return i <= 0 ? -1 : Math.min(4, i);
    }
}
