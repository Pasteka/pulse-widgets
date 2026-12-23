package fr.pulse.widgets;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.DisplayMetrics;

/**
 * Troisième ligne de l'en-tête. Par ordre de priorité :
 * une vigilance météo, sinon de la pluie dans l'heure, sinon le lever ou le coucher du soleil.
 * Rien de tout ça ne demande de permission en plus : tout vient de Breezy Weather.
 */
final class Headline {
    static final int SUN = 0;
    static final int RAIN = 1;
    static final int ALERT = 2;

    /** Seuils de vigilance proposés dans les réglages (0 : jamais). */
    static final String[] LEVEL_NAMES = {"Jamais", "Dès le jaune", "Dès l'orange", "Seulement le rouge"};
    static final int[] LEVELS = {0, 2, 3, 4};
    static final int DEFAULT_LEVEL = 3;

    private static final String[] COLOR_WORDS = {"", "verte", "jaune", "orange", "rouge"};

    /** Au-delà, les prévisions minute par minute sont trop vieilles pour être affichées. */
    private static final long MINUTELY_MAX_AGE = 45 * 60_000L;
    /** On annonce une vigilance qui commence dans les 12 prochaines heures. */
    private static final long ALERT_AHEAD = 12 * 3600_000L;

    final int kind;
    final String text;
    /** Version courte, si la place manque à côté de l'horloge. */
    final String brief;
    final int level;

    private Headline(int kind, String text, int level) {
        this(kind, text, text, level);
    }

    private Headline(int kind, String text, String brief, int level) {
        this.kind = kind;
        this.text = text == null ? "" : text;
        this.brief = brief == null ? this.text : brief;
        this.level = level;
    }

    /** Le texte entier s'il tient dans la largeur donnée (icône comprise), sinon sa version courte. */
    String fit(Context c, float width) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        Paint p = ClockRenderer.system(dm, 13, Typeface.DEFAULT);
        float room = icon() == 0 ? width : width - 19 * dm.density;
        if (p.measureText(text) <= room) return text;
        return p.measureText(brief) <= room ? brief : tiny();
    }

    /**
     * L'essentiel : le phénomène sans son niveau (« Vent », la couleur donne le niveau), ou l'heure de la
     * pluie sans le mot (« 12 min », le parapluie dit le reste).
     */
    private String tiny() {
        if (kind == ALERT) {
            int from = brief.indexOf(" dès ");
            if (from > 0) return brief.startsWith("Vigil.") ? "Vigilance" : brief.substring(0, from);
            int level = brief.lastIndexOf(' ');
            return level > 0 ? brief.substring(0, level) : brief;
        }
        return kind == RAIN ? brief.substring(brief.indexOf(' ') + 1) : brief;
    }

    /**
     * live : l'en-tête est redessiné chaque minute (service résident actif) ; on peut alors écrire
     * « dans 12 min ». Sinon on donne une heure, qui ne devient pas fausse entre deux mises à jour.
     */
    static Headline compute(Context c, WeatherData w, long now, boolean live) {
        if (w != null && w.state == WeatherData.OK) {
            int min = Prefs.getInt(c, "alert_level", DEFAULT_LEVEL);
            if (min > 0) {
                Headline a = alert(w, now, min);
                if (a != null) return a;
            }
            if (Prefs.getBool(c, "rain_soon", true)) {
                Headline r = rain(w, now, live);
                if (r != null) return r;
            }
        }
        return new Headline(SUN, Pages.sunLabel(w, now), 0);
    }

    int color(Theme t) {
        if (kind == ALERT) return t.levelColor(level);
        if (kind == RAIN) return t.accent;
        return t.secondary;
    }

    int icon() {
        if (kind == ALERT) return R.drawable.ic_warning;
        if (kind == RAIN) return R.drawable.ic_umbrella;
        return 0;
    }

    // ---------- Vigilances ----------

    static Headline alert(WeatherData w, long now, int minLevel) {
        WeatherData.Alert best = null;
        for (WeatherData.Alert a : w.alerts) {
            if (a.level < minLevel) continue;
            boolean current = a.end > 0 ? a.end > now : (w.refreshTime > 0 && now - w.refreshTime < 24 * 3600_000L);
            if (!current) continue;
            if (a.start > now + ALERT_AHEAD) continue;
            if (best == null || better(a, best, now)) best = a;
        }
        if (best == null) return null;
        String text = label(best);
        if (best.start <= now) return new Headline(ALERT, text, best.level);
        // En version courte, le niveau reste donné par la couleur du texte et de l'icône.
        String from = " dès " + Fmt.hourShort(best.start, w.tz);
        String what = text.substring(0, text.lastIndexOf(' '));
        return new Headline(ALERT, text + from, (what.equals("Vigilance") ? "Vigil." : what) + from, best.level);
    }

    /** « Vent orange », « Orages rouges » : court, pour tenir à côté de l'horloge même à 14:08. */
    static String label(WeatherData.Alert a) {
        String color = COLOR_WORDS[Math.max(0, Math.min(4, a.level))];
        if (isBulletin(a)) return "Vigilance " + color;
        String what = a.headline.trim();
        // « Pluie-inondation », « Neige-verglas », « Vagues-submersion » : le premier mot suffit.
        int dash = what.indexOf('-');
        if (dash > 2) what = what.substring(0, dash).trim();
        if (what.toLowerCase().startsWith("vent")) what = "Vent";
        if (what.length() > 14) return "Vigilance " + color;
        boolean plural = what.endsWith("s") && !what.contains(" ");
        if (a.level == 4) return what + (plural ? " rouges" : " rouge");
        if (a.level == 2) return what + (plural ? " jaunes" : " jaune");
        return what + " " + color;
    }

    /** La plus grave d'abord ; à égalité, un phénomène précis plutôt que le bulletin général, puis la plus proche. */
    private static boolean better(WeatherData.Alert a, WeatherData.Alert b, long now) {
        if (a.level != b.level) return a.level > b.level;
        if (isBulletin(a) != isBulletin(b)) return !isBulletin(a);
        return Math.max(a.start, now) < Math.max(b.start, now);
    }

    private static boolean isBulletin(WeatherData.Alert a) {
        return a.headline == null || a.headline.isEmpty() || a.headline.toLowerCase().contains("bulletin");
    }

    // ---------- Pluie dans l'heure ----------

    static Headline rain(WeatherData w, long now, boolean live) {
        if (w.minutes.isEmpty()) return null;
        if (w.refreshTime > 0 && now - w.refreshTime > MINUTELY_MAX_AGE) return null;
        double temp = w.at(now).temp;
        String word = !Double.isNaN(temp) && temp <= 1 ? "Précip." : "Pluie";

        int cur = -1;
        for (int i = 0; i < w.minutes.size(); i++) {
            WeatherData.Minute m = w.minutes.get(i);
            if (m.t <= now && now < m.end) {
                cur = i;
                break;
            }
        }

        if (cur >= 0 && wet(w.minutes.get(cur))) {
            // Il pleut : jusqu'à quand ?
            for (int i = cur + 1; i < w.minutes.size(); i++) {
                WeatherData.Minute m = w.minutes.get(i);
                if (!wet(m)) {
                    String end = Fmt.hhmm(m.t, w.tz);
                    return new Headline(RAIN, word + " jusqu'à " + end, word + " → " + end, 0);
                }
            }
            return new Headline(RAIN, word + " pendant l'heure", word + " > 1 h", 0);
        }

        // Il ne pleut pas : premier créneau de pluie dans l'heure.
        for (int i = Math.max(0, cur + 1); i < w.minutes.size(); i++) {
            WeatherData.Minute m = w.minutes.get(i);
            if (m.t < now) continue;
            if (m.t - now > 60 * 60_000L) break;
            if (!wet(m)) continue;
            boolean heavy = heavy(w, i);
            String what = heavy ? (word.equals("Pluie") ? "Forte pluie" : "Fortes précip.") : word;
            if (!live) return new Headline(RAIN, what + " vers " + Fmt.hhmm(m.t, w.tz), word + " à " + Fmt.hhmm(m.t, w.tz), 0);
            long min = (m.t - now + 59_999) / 60_000;
            return new Headline(RAIN, min <= 1 ? what + " imminente" : what + " dans " + min + " min",
                    (heavy ? "Averse" : word) + " " + Math.max(1, min) + " min", 0);
        }
        return null;
    }

    private static boolean wet(WeatherData.Minute m) {
        return !Double.isNaN(m.mmh) && m.mmh > 0.05;
    }

    /** Averse forte (au moins 7,6 mm/h) sur l'épisode qui commence au créneau i. */
    private static boolean heavy(WeatherData w, int i) {
        for (int j = i; j < w.minutes.size() && wet(w.minutes.get(j)); j++) {
            if (w.minutes.get(j).mmh >= 7.6) return true;
        }
        return false;
    }
}
