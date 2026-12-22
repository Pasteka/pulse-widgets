package fr.pulse.widgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.List;

/** Petite courbe de batterie dessinée en image (les widgets Android ne savent pas tracer de courbes). */
final class Charts {
    private Charts() {}

    /** Niveau de batterie des dernières 24 h. */
    static Bitmap sparkline(Context c, List<long[]> pts, long now, int wDp, int hDp, int color) {
        float d = c.getResources().getDisplayMetrics().density;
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
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setColor(color);
        line.setStrokeWidth(2f * d);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        cv.drawPath(path, line);

        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(Theme.withAlpha(Theme.SUN, 0x55));
        cv.drawCircle(lx, ly, 6 * d, dot);
        dot.setColor(Theme.SUN);
        cv.drawCircle(lx, ly, 3.5f * d, dot);
        return b;
    }

    /** Jauge d'un jour : piste de la semaine, segment min → max, point = température actuelle (aujourd'hui). */
    static Bitmap rangeBar(Context c, double min, double max, double weekMin, double weekMax, double now,
                           int wDp, int hDp, int color) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = Math.max(1, Math.round(wDp * d));
        int h = Math.max(1, Math.round(hDp * d));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float r = h / 2f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x26FFFFFF);
        cv.drawRoundRect(new RectF(0, 0, w, h), r, r, p);
        if (Double.isNaN(min) || Double.isNaN(max) || !(weekMax > weekMin)) return b;
        float x0 = (float) ((min - weekMin) / (weekMax - weekMin)) * w;
        float x1 = (float) ((max - weekMin) / (weekMax - weekMin)) * w;
        x0 = Math.max(0, Math.min(w - h, x0));
        x1 = Math.max(x0 + h, Math.min(w, x1));
        p.setColor(color);
        cv.drawRoundRect(new RectF(x0, 0, x1, h), r, r, p);
        if (!Double.isNaN(now)) {
            float x = (float) ((now - weekMin) / (weekMax - weekMin)) * w;
            x = Math.max(r, Math.min(w - r, x));
            p.setColor(0xFF1B2140);
            cv.drawCircle(x, r, r + 0.5f * d, p);
            p.setColor(Theme.SUN);
            cv.drawCircle(x, r, r - 0.5f * d, p);
        }
        return b;
    }

    /** Une petite barre verticale par cœur du processeur. */
    static Bitmap coreBars(Context c, float[] ratios, int wDp, int hDp, int color) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = Math.max(1, Math.round(wDp * d));
        int h = Math.max(1, Math.round(hDp * d));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        if (ratios == null || ratios.length == 0) return b;
        Canvas cv = new Canvas(b);
        int n = ratios.length;
        float gap = 2 * d;
        float bw = (w - gap * (n - 1)) / n;
        float rr = Math.min(bw / 2, 1.5f * d);
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        track.setColor(0x26FFFFFF);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(color);
        for (int i = 0; i < n; i++) {
            float x = i * (bw + gap);
            cv.drawRoundRect(new RectF(x, 0, x + bw, h), rr, rr, track);
            float top = h - Math.max(2 * d, ratios[i] * h);
            cv.drawRoundRect(new RectF(x, top, x + bw, h), rr, rr, fill);
        }
        return b;
    }
}
