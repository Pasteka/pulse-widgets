package fr.pulse.widgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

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
}
