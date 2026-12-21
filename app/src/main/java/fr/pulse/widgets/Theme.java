package fr.pulse.widgets;

import android.content.Context;

/** Couleurs et style choisis dans l'appli (valeurs par défaut = celles de la version 1). */
final class Theme {
    static final String[] ACCENT_NAMES = {"Bleu ciel", "Lavande", "Menthe", "Pêche", "Ambre", "Rose", "Blanc"};
    static final int[] ACCENTS = {0xFFA8C7FA, 0xFFC8B6FF, 0xFF9FE1CB, 0xFFF5C4B3, 0xFFFAC775, 0xFFF4C0D1, 0xFFE8ECF4};

    static final String[] TINT_NAMES = {"Bleu", "Lavande", "Graphite", "Nuit"};
    static final String[] OPACITY_NAMES = {"Légère", "Normale", "Forte"};
    private static final int[][] BACKGROUNDS = {
        {R.drawable.widget_bg_bleu_legere, R.drawable.widget_bg_bleu_normale, R.drawable.widget_bg_bleu_forte},
        {R.drawable.widget_bg_lavande_legere, R.drawable.widget_bg_lavande_normale, R.drawable.widget_bg_lavande_forte},
        {R.drawable.widget_bg_graphite_legere, R.drawable.widget_bg_graphite_normale, R.drawable.widget_bg_graphite_forte},
        {R.drawable.widget_bg_nuit_legere, R.drawable.widget_bg_nuit_normale, R.drawable.widget_bg_nuit_forte},
    };

    static final int PRIMARY = 0xFFFFFFFF;
    static final int SUN = 0xFFF6D58E;

    final int accent;
    final int secondary;
    final int background;
    final int clockStyle;    // index dans ClockRenderer.STYLE_NAMES
    final boolean minutesAccent;

    private Theme(int accent, int background, int clockStyle, boolean minutesAccent) {
        this.accent = accent;
        this.secondary = blend(accent, 0xFFC0C8D6, 0.65f);
        this.background = background;
        this.clockStyle = clockStyle;
        this.minutesAccent = minutesAccent;
    }

    static Theme load(Context c) {
        int a = clamp(Prefs.getInt(c, "accent", 0), ACCENTS.length);
        int t = clamp(Prefs.getInt(c, "bg_tint", 0), BACKGROUNDS.length);
        int o = clamp(Prefs.getInt(c, "bg_opacity", 1), 3);
        return new Theme(ACCENTS[a], BACKGROUNDS[t][o],
                clamp(Prefs.getInt(c, "clock_style", ClockRenderer.DEFAULT_STYLE), ClockRenderer.STYLE_NAMES.length),
                Prefs.getBool(c, "clock_minutes_accent", true));
    }

    /** Couleur intermédiaire : part = poids de b. */
    static int blend(int a, int b, float part) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - part) + ((b >> 16) & 0xFF) * part);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - part) + ((b >> 8) & 0xFF) * part);
        int bl = Math.round((a & 0xFF) * (1 - part) + (b & 0xFF) * part);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int clamp(int i, int n) {
        return Math.max(0, Math.min(n - 1, i));
    }
}
