package fr.pulse.widgets;

import android.content.Context;

/** Couleurs et styles choisis dans l'appli. */
final class Theme {
    static final String[] ACCENT_NAMES = {"Bleu ciel", "Lavande", "Menthe", "Pêche", "Ambre", "Rose", "Blanc"};
    static final int[] ACCENTS = {0xFFA8C7FA, 0xFFC8B6FF, 0xFF9FE1CB, 0xFFF5C4B3, 0xFFFAC775, 0xFFF4C0D1, 0xFFE8ECF4};

    static final String[] BG_NAMES = {
        "Liquid glass", "Liquid glass lavande", "Verre classique", "Verre nuit", "Contour seul", "Transparent"
    };
    static final String[] OPACITY_NAMES = {"Légère", "Normale", "Forte"};
    /** Styles réglables en opacité (les deux derniers ne le sont pas). */
    private static final int[][] BACKGROUNDS = {
        {R.drawable.glass_liquid_legere, R.drawable.glass_liquid_normale, R.drawable.glass_liquid_forte},
        {R.drawable.glass_lavande_legere, R.drawable.glass_lavande_normale, R.drawable.glass_lavande_forte},
        {R.drawable.glass_classique_legere, R.drawable.glass_classique_normale, R.drawable.glass_classique_forte},
        {R.drawable.glass_nuit_legere, R.drawable.glass_nuit_normale, R.drawable.glass_nuit_forte},
        {R.drawable.glass_contour, R.drawable.glass_contour, R.drawable.glass_contour},
        {R.drawable.glass_transparent, R.drawable.glass_transparent, R.drawable.glass_transparent},
    };

    static final int PRIMARY = 0xFFFFFFFF;
    static final int SUN = 0xFFF6D58E;
    /** Échelle unique des alertes : jaune, orange, rouge, éclaircis pour rester lisibles sur le verre. */
    private static final int[] LEVELS = {0, 0, 0xFFFFE45C, 0xFFFFB82B, 0xFFFF8A8A};

    final int accent;
    /** Barre de batterie quand le téléphone est branché. */
    static final int CHARGE = 0xFF6FDC9A;

    final int secondary;
    final int background;
    final int clockStyle;      // index dans ClockRenderer.STYLE_NAMES
    final boolean minutesAccent;
    /** Taille du widget Horloge : ClockSize.LARGE, MEDIUM ou NORMAL. */
    final int clockSize;
    final boolean animations;
    /** Onde sur la barre de batterie pendant la charge. */
    final boolean chargeWave;
    final boolean ramInGb;
    /** Une petite barre par cœur au lieu de la barre unique du processeur. */
    final boolean coreBars;
    /** L'accent suit la palette du fond d'écran (Material You). */
    final boolean accentAuto;

    private Theme(Context c, int accent, boolean accentAuto, int background, int clockStyle) {
        this.accent = accent;
        this.secondary = blend(accent, 0xFFEAEAEC, 0.65f);
        this.background = background;
        this.clockStyle = clockStyle;
        this.minutesAccent = Prefs.getBool(c, "clock_minutes_accent", true);
        this.clockSize = Prefs.getInt(c, "clock_size", ClockSize.LARGE);
        this.animations = Prefs.getBool(c, "animations", false);
        this.chargeWave = Prefs.getBool(c, "charge_wave", true);
        this.ramInGb = Prefs.getBool(c, "ram_gb", false);
        this.coreBars = Prefs.getBool(c, "cpu_cores", false);
        this.accentAuto = accentAuto;
    }

    /** Couleur d'un niveau d'alerte ; neutre sous le jaune. */
    int levelColor(int level) {
        return level < 2 ? secondary : LEVELS[Math.min(4, level)];
    }

    static Theme load(Context c) {
        int a = clamp(Prefs.getInt(c, "accent", 0), ACCENTS.length);
        int s = clamp(Prefs.getInt(c, "bg_style", 0), BACKGROUNDS.length);
        int o = clamp(Prefs.getInt(c, "bg_opacity", 1), 3);
        boolean auto = Prefs.getBool(c, "accent_auto", false);
        int accent = auto ? wallpaperAccent(c, ACCENTS[a]) : ACCENTS[a];
        return new Theme(c, accent, auto, BACKGROUNDS[s][o],
                clamp(Prefs.getInt(c, "clock_style", ClockRenderer.DEFAULT_STYLE), ClockRenderer.STYLE_NAMES.length));
    }

    /** Empreinte des réglages, pour ne pas redessiner un widget inchangé. */
    String fingerprint() {
        return accent + "/" + background + "/" + clockStyle + "/" + minutesAccent + "/" + animations + "/" + ramInGb
                + "/" + coreBars + "/" + chargeWave + "/" + clockSize;
    }

    /**
     * Teinte claire de la palette Material You, calculée par Android à partir du fond d'écran.
     * Aucune permission : Pulse ne lit pas l'image, seulement les couleurs que le système publie.
     */
    static int wallpaperAccent(Context c, int fallback) {
        try {
            return c.getColor(android.R.color.system_accent1_200);
        } catch (Exception e) {
            return fallback;
        }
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
