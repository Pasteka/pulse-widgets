package fr.pulse.widgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.util.TypedValue;

import java.util.Calendar;
import java.util.Locale;

/**
 * Dessine l'heure en image avec Google Sans Flex (police libre, licence OFL), parce qu'un widget
 * ne peut pas utiliser de police personnalisée. Six styles, réglables dans l'appli.
 */
final class ClockRenderer {
    static final String[] STYLE_NAMES = {
        "A · Arrondi", "B · Arrondi gras", "C · Pixel (chevauchement léger)",
        "D · Condensé", "E · Italique", "F · Heures translucides", "G · Pixel (chevauchement marqué)",
        "H · Horloge native (aucun redessin, à tester)"
    };
    static final int DEFAULT_STYLE = 2;
    /**
     * Style H : horloge tenue par le système (TextClock) avec la police déclarée dans le widget.
     * Rien à redessiner chaque minute ; si Android refuse la police, la police du système s'affiche.
     */
    static final int NATIVE_STYLE = 7;

    static boolean isNative(Theme t) {
        return t.clockStyle == NATIVE_STYLE;
    }

    private static final int DUO = 0;    // heures blanches, minutes en accent (réglable)
    private static final int TRANS = 1;  // heures translucides, minutes blanches

    // wght, wdth, ROND, slnt, taille des minutes, chevauchement des chiffres, découpe (1 = oui)
    private static final float[][] STYLES = {
        {500, 100, 100, 0, 0.62f, 0f, 0},
        {750, 100, 100, 0, 0.62f, 0f, 0},
        {1000, 105, 100, 0, 1f, 0.10f, 1},
        {620, 30, 60, 0, 1f, -0.04f, 0},
        {620, 100, 100, -10, 0.62f, 0f, 0},
        {800, 100, 100, 0, 0.62f, 0f, 0},
        {1000, 105, 100, 0, 1f, 0.16f, 1},
    };
    private static final int[] MODES = {DUO, DUO, DUO, DUO, DUO, TRANS, DUO};

    private static Typeface font;

    private ClockRenderer() {}

    private static synchronized Typeface font(Context c) {
        if (font == null) {
            try {
                font = c.getResources().getFont(R.font.google_sans_flex);
            } catch (Exception e) {
                font = Typeface.create("sans-serif", Typeface.BOLD);
            }
        }
        return font;
    }

    /** Taille des textes à droite de l'horloge, en sp (voir widget_pulse.xml). */
    private static final float DATE_SP = 16, LINE_SP = 13;

    /**
     * Hauteur des chiffres, en pixels, pour couvrir les trois lignes d'à côté : du haut des lettres
     * de la date jusqu'à la ligne d'écriture de la troisième. Mesurée avec la police du téléphone.
     */
    static float headerHeight(Context c) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        Paint date = system(dm, DATE_SP, Typeface.DEFAULT_BOLD);
        Paint.FontMetricsInt a = date.getFontMetricsInt();
        Paint.FontMetricsInt b = system(dm, LINE_SP, Typeface.DEFAULT).getFontMetricsInt();
        Rect r = new Rect();
        date.getTextBounds("H", 0, 1, r);
        float line2 = Math.max(15 * dm.density, b.bottom - b.top);
        // Marges de la mise en page : 3 dp puis 1 dp.
        return (a.bottom + r.height()) + 3 * dm.density + line2 + 1 * dm.density - b.top;
    }

    /** Espace sous la ligne d'écriture de la dernière ligne de texte, en pixels. */
    static float headerBelow(Context c) {
        return system(c.getResources().getDisplayMetrics(), LINE_SP, Typeface.DEFAULT).getFontMetricsInt().bottom;
    }

    static Paint system(DisplayMetrics dm, float sp, Typeface face) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face);
        p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, dm));
        return p;
    }

    /**
     * target = hauteur des chiffres des heures, en pixels.
     * below = espace minimal gardé sous leur ligne d'écriture, pour s'aligner sur un texte voisin.
     */
    static Bitmap render(Context c, Theme t, long now, float target, float below) {
        float d = c.getResources().getDisplayMetrics().density;
        int style = t.clockStyle >= STYLES.length ? 1 : Math.max(0, t.clockStyle);
        float[] s = STYLES[style];
        int mode = MODES[style];

        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        String text = String.format(Locale.FRANCE, "%02d%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));

        String variation = "'wght' " + (int) s[0] + ", 'wdth' " + (int) s[1] + ", 'ROND' " + (int) s[2]
                + ", 'slnt' " + (int) s[3] + ", 'opsz' 144";
        Paint big = paint(c, variation);
        Rect r = new Rect();
        big.setTextSize(100);
        big.getTextBounds("0123456789", 0, 10, r);
        big.setTextSize(target * 100f / Math.max(1, -r.top));
        Paint small = paint(c, variation);
        small.setTextSize(big.getTextSize() * s[4]);

        int[] colors = colors(t, mode);

        // Première passe : position de chaque chiffre et encombrement total.
        // Hauteur commune à tous les chiffres : l'heure ne bouge pas d'un pixel d'une minute à l'autre.
        big.getTextBounds("0123456789", 0, 10, r);
        float top = r.top, bottom = r.bottom;
        float[] xs = new float[4];
        float x = 0, left = Float.MAX_VALUE, right = -Float.MAX_VALUE;
        for (int k = 0; k < 4; k++) {
            Paint p = k < 2 ? big : small;
            if (k == 2 && s[4] < 1f) x += target * 0.14f;
            String ch = text.substring(k, k + 1);
            p.getTextBounds(ch, 0, 1, r);
            xs[k] = x;
            left = Math.min(left, x + r.left);
            right = Math.max(right, x + r.right);
            x += p.measureText(ch) * (1 - s[5]);
        }

        // Marge au plus juste : l'horloge s'aligne à gauche sur le reste du widget.
        float pad = d;
        int w = Math.max(1, Math.round(right - left + 2 * pad));
        int h = Math.max(1, Math.round(pad - top + Math.max(below, bottom + pad)));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float dx = pad - left;
        float baseline = pad - top;
        boolean cutout = s[6] > 0;
        for (int k = 0; k < 4; k++) {
            Paint p = k < 2 ? big : small;
            if (cutout && k > 0) {
                // Fine découpe autour du chiffre : on voit où il passe devant le précédent (style Pixel).
                Paint cut = new Paint(p);
                cut.setStyle(Paint.Style.STROKE);
                cut.setStrokeWidth(target * 0.07f);
                cut.setStrokeJoin(Paint.Join.ROUND);
                cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
                cv.drawText(text, k, k + 1, xs[k] + dx, baseline, cut);
            }
            p.setColor(colors[k]);
            cv.drawText(text, k, k + 1, xs[k] + dx, baseline, p);
        }
        return b;
    }

    private static int[] colors(Theme t, int mode) {
        int white = Theme.PRIMARY;
        switch (mode) {
            case TRANS:
                int faded = Theme.withAlpha(t.accent, 0x99);
                return new int[] {faded, faded, white, white};
            default:
                int m = t.minutesAccent ? t.accent : white;
                return new int[] {white, white, m, m};
        }
    }

    private static Paint paint(Context c, String variation) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(font(c));
        p.setFontVariationSettings(variation);
        return p;
    }
}
