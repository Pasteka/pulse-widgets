package fr.pulse.widgets;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Bouton de changement de profil : son image et ses réglages.
 * La photo est soit celle du profil Android (récupérée dans le widget système, voir ProfileActivity),
 * soit une image choisie à la main. Une petite copie est gardée dans l'espace privé de Pulse.
 */
final class Profile {
    private static final String AUTO = "profile_auto.png";
    private static final String CUSTOM = "profile_custom.png";
    private static final int SIZE = 160;

    private Profile() {}

    static boolean enabled(Context c) {
        return Prefs.getBool(c, "profile_button", true);
    }

    static String fingerprint(Context c) {
        return enabled(c) + "/" + Prefs.getInt(c, "profile_rev", 0);
    }

    static boolean hasCustom(Context c) {
        return new File(c.getFilesDir(), CUSTOM).exists();
    }

    static boolean hasAuto(Context c) {
        return new File(c.getFilesDir(), AUTO).exists();
    }

    /** Photo du profil Android ; ne réécrit rien si elle n'a pas changé. */
    static boolean saveAuto(Context c, Bitmap b) throws IOException {
        Bitmap s = square(b);
        File f = new File(c.getFilesDir(), AUTO);
        if (f.exists()) {
            Bitmap old = BitmapFactory.decodeFile(f.getPath());
            if (old != null && old.sameAs(s)) return false;
        }
        save(c, s, AUTO);
        return true;
    }

    /** Image choisie dans le sélecteur de photos : Pulse n'a accès qu'à celle-là. */
    static void saveCustom(Context c, Uri uri) throws IOException {
        ContentResolver cr = c.getContentResolver();
        Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(cr, uri), (decoder, info, src) -> {
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int small = Math.min(info.getSize().getWidth(), info.getSize().getHeight());
            decoder.setTargetSampleSize(Math.max(1, small / (SIZE * 2)));
        });
        save(c, square(b), CUSTOM);
    }

    static void clearCustom(Context c) {
        File f = new File(c.getFilesDir(), CUSTOM);
        if (f.exists() && f.delete()) bump(c);
    }

    private static void save(Context c, Bitmap b, String name) throws IOException {
        try (FileOutputStream out = new FileOutputStream(new File(c.getFilesDir(), name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        bump(c);
    }

    private static void bump(Context c) {
        Prefs.putInt(c, "profile_rev", Prefs.getInt(c, "profile_rev", 0) + 1);
    }

    /** Carré centré, réduit à SIZE pixels. */
    private static Bitmap square(Bitmap src) {
        Bitmap b = src.getConfig() == Bitmap.Config.HARDWARE ? src.copy(Bitmap.Config.ARGB_8888, false) : src;
        int side = Math.min(b.getWidth(), b.getHeight());
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Matrix m = new Matrix();
        m.postTranslate(-(b.getWidth() - side) / 2f, -(b.getHeight() - side) / 2f);
        m.postScale(SIZE / (float) side, SIZE / (float) side);
        new Canvas(out).drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    private static Bitmap photo(Context c) {
        File f = new File(c.getFilesDir(), CUSTOM);
        if (!f.exists()) f = new File(c.getFilesDir(), AUTO);
        return f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null;
    }

    /** Bouton de 34 dp : photo ronde et pastille aux deux flèches ; sans photo, les flèches seules. */
    static Bitmap icon(Context c, Theme t) {
        float d = c.getResources().getDisplayMetrics().density;
        float dia = 34 * d;
        float r = dia / 2;
        int size = (int) Math.ceil(37 * d);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Bitmap photo = photo(c);
        // Sans pastille, le cercle est calé à droite, sur l'alignement du reste du widget.
        float cx = photo == null ? size - r : r;
        if (photo != null) {
            BitmapShader sh = new BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(dia / photo.getWidth(), dia / photo.getHeight());
            sh.setLocalMatrix(m);
            p.setShader(sh);
            cv.drawCircle(cx, r, r, p);
            p.setShader(null);
        } else {
            p.setColor(0x1AFFFFFF);
            cv.drawCircle(cx, r, r, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(photo == null ? d : 1.2f * d);
        p.setColor(photo == null ? 0x47FFFFFF : 0xA6FFFFFF);
        cv.drawCircle(cx, r, r - 0.6f * d, p);
        if (photo == null) {
            arrows(cv, cx, r, 18 * d, t.accent, 1.8f);
        } else {
            float b = r + r * 0.74f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(t.accent);
            cv.drawCircle(b, b, 7 * d, p);
            arrows(cv, b, b, 10 * d, 0xFF10214F, 3f);
        }
        return out;
    }

    /** Deux flèches opposées, dessinées dans un carré de 24 unités. */
    private static void arrows(Canvas cv, float cx, float cy, float size, int color, float stroke) {
        Path path = new Path();
        path.moveTo(4, 8.5f);
        path.lineTo(20, 8.5f);
        path.moveTo(16, 4.5f);
        path.lineTo(20, 8.5f);
        path.lineTo(16, 12.5f);
        path.moveTo(20, 15.5f);
        path.lineTo(4, 15.5f);
        path.moveTo(8, 11.5f);
        path.lineTo(4, 15.5f);
        path.lineTo(8, 19.5f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        cv.save();
        cv.translate(cx - size / 2, cy - size / 2);
        cv.scale(size / 24, size / 24);
        cv.drawPath(path, p);
        cv.restore();
    }
}
