package fr.pulse.widgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Petits graphiques dessinés en image (les widgets Android ne savent pas tracer de courbes). */
final class Charts {
    static final int ACCENT = 0xFFA8C7FA;
    static final int SUN = 0xFFF6D58E;
    static final int SUN_GLOW = 0x55F6D58E;
    static final int TRACK = 0x33FFFFFF;
    static final int LABEL = 0xFFAFC0DA;
    static final int VALUE = 0xE6FFFFFF;

    private Charts() {}

    private static float dp(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    private static Paint stroke(int color, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }

    private static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        return p;
    }

    private static void sunDot(Canvas cv, float x, float y, float d) {
        cv.drawCircle(x, y, 6 * d, fill(SUN_GLOW));
        cv.drawCircle(x, y, 3.5f * d, fill(SUN));
    }

    /** Niveau de batterie des dernières 24 h. */
    static Bitmap sparkline(Context c, List<long[]> pts, long now, int wDp, int hDp) {
        float d = dp(c);
        int w = Math.max(1, Math.round(wDp * d));
        int h = Math.max(1, Math.round(hDp * d));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);

        long from = now - History.WINDOW;
        int first = 0;
        while (first < pts.size() && pts.get(first)[0] < from) first++;
        if (first > 0) first--; // garde un point avant la fenêtre pour ne pas couper la courbe
        if (pts.size() - first < 2) return b;

        long t0 = Math.max(pts.get(first)[0], from);
        long t1 = Math.max(now, pts.get(pts.size() - 1)[0]);
        if (t1 - t0 < 600_000) t0 = t1 - 600_000;

        long lo = 100, hi = 0;
        for (int i = first; i < pts.size(); i++) {
            lo = Math.min(lo, pts.get(i)[1]);
            hi = Math.max(hi, pts.get(i)[1]);
        }
        if (hi - lo < 10) {
            long mid = (hi + lo) / 2;
            lo = mid - 5;
            hi = mid + 5;
        }

        float pad = 7 * d;
        Path path = new Path();
        float lx = 0, ly = 0;
        for (int i = first; i < pts.size(); i++) {
            long t = Math.max(pts.get(i)[0], t0);
            float x = pad + (t - t0) / (float) (t1 - t0) * (w - 2 * pad);
            float y = pad + (1 - (pts.get(i)[1] - lo) / (float) (hi - lo)) * (h - 2 * pad);
            if (i == first) path.moveTo(x, y); else path.lineTo(x, y);
            lx = x;
            ly = y;
        }
        cv.drawPath(path, stroke(ACCENT, 2f * d));
        sunDot(cv, lx, ly, d);
        return b;
    }

    /** Ligne de la journée : minuit → minuit, repères au lever et au coucher, point = maintenant. */
    static Bitmap dayLine(Context c, int wDp, long now, long rise, long set, TimeZone tz) {
        float d = dp(c);
        int w = Math.max(1, Math.round(wDp * d));
        int h = Math.round(18 * d);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float pad = 7 * d;
        float y = h / 2f;
        long start = Sun.dayStart(now, tz);
        float span = w - 2 * pad;

        cv.drawLine(pad, y, w - pad, y, stroke(TRACK, 2f * d));
        float xNow = pad + frac(now, start) * span;
        cv.drawLine(pad, y, xNow, y, stroke(ACCENT, 2f * d));

        Paint tick = stroke(LABEL, 1.5f * d);
        for (long t : new long[] {rise, set}) {
            if (t <= 0) continue;
            float x = pad + frac(t, start) * span;
            cv.drawLine(x, y - 5 * d, x, y + 5 * d, tick);
        }
        sunDot(cv, xNow, y, d);
        return b;
    }

    private static float frac(long t, long dayStart) {
        return Math.max(0f, Math.min(1f, (t - dayStart) / 86_400_000f));
    }

    /** Températures des 12 prochaines heures + barres de probabilité de pluie. */
    static Bitmap hourly(Context c, List<WeatherData.Hour> hours, TimeZone tz, int wDp, int hDp) {
        float d = dp(c);
        int w = Math.max(1, Math.round(wDp * d));
        int h = Math.max(1, Math.round(hDp * d));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);

        int n = Math.min(13, hours.size());
        if (n < 2) return b;

        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double t = hours.get(i).temp;
            if (Double.isNaN(t)) continue;
            lo = Math.min(lo, t);
            hi = Math.max(hi, t);
        }
        if (lo > hi) return b;
        if (hi - lo < 4) {
            double mid = (hi + lo) / 2;
            lo = mid - 2;
            hi = mid + 2;
        }

        float padX = 8 * d;
        float top = 20 * d;
        float bottom = h - 18 * d;
        float chartH = bottom - top;
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = padX + i * (w - 2 * padX) / (n - 1);
            double t = Double.isNaN(hours.get(i).temp) ? (lo + hi) / 2 : hours.get(i).temp;
            ys[i] = (float) (top + (1 - (t - lo) / (hi - lo)) * chartH * 0.75);
        }

        // Barres de probabilité de précipitations, en bas.
        Paint bar = fill(0x99A8C7FA);
        for (int i = 0; i < n; i++) {
            double pop = hours.get(i).pop;
            if (Double.isNaN(pop) || pop < 5) continue;
            float bh = (float) (pop / 100.0) * chartH * 0.45f;
            cv.drawRoundRect(new RectF(xs[i] - 1.6f * d, bottom - bh, xs[i] + 1.6f * d, bottom),
                    1.6f * d, 1.6f * d, bar);
        }

        // Zone sous la courbe, en dégradé.
        Path area = new Path();
        area.moveTo(xs[0], bottom);
        for (int i = 0; i < n; i++) area.lineTo(xs[i], ys[i]);
        area.lineTo(xs[n - 1], bottom);
        area.close();
        Paint grad = new Paint(Paint.ANTI_ALIAS_FLAG);
        grad.setShader(new LinearGradient(0, top, 0, bottom, 0x55A8C7FA, 0x00A8C7FA, Shader.TileMode.CLAMP));
        cv.drawPath(area, grad);

        Path line = new Path();
        line.moveTo(xs[0], ys[0]);
        for (int i = 1; i < n; i++) line.lineTo(xs[i], ys[i]);
        cv.drawPath(line, stroke(ACCENT, 2f * d));
        sunDot(cv, xs[0], ys[0], d);

        // Étiquettes.
        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setColor(VALUE);
        txt.setTextSize(11.5f * d);
        txt.setTextAlign(Paint.Align.LEFT);
        cv.drawText(Fmt.deg(hours.get(0).temp), xs[0] + 6 * d, Math.max(txt.getTextSize(), ys[0] - 8 * d), txt);
        txt.setTextAlign(Paint.Align.RIGHT);
        cv.drawText(Fmt.deg(hours.get(n - 1).temp), w - 2 * d, Math.max(txt.getTextSize(), ys[n - 1] - 8 * d), txt);

        txt.setColor(LABEL);
        txt.setTextSize(11f * d);
        float ty = h - 3 * d;
        SimpleDateFormat hf = new SimpleDateFormat("H'h'", Locale.FRANCE);
        hf.setTimeZone(tz);
        txt.setTextAlign(Paint.Align.LEFT);
        cv.drawText("Maint.", Math.max(0, xs[0] - 4 * d), ty, txt);
        txt.setTextAlign(Paint.Align.CENTER);
        int mid = (n - 1) / 2;
        cv.drawText(hf.format(new Date(hours.get(mid).t)), xs[mid], ty, txt);
        txt.setTextAlign(Paint.Align.RIGHT);
        cv.drawText(hf.format(new Date(hours.get(n - 1).t)), w - 2 * d, ty, txt);
        return b;
    }
}
