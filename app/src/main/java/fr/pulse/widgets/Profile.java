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
    private static final int SIZE = 288;

    private Profile() {}

    static boolean enabled(Context c) {
        return Prefs.getBool(c, "profile_button", true);
    }

    /** Affiché si le réglage est actif et si Android a de quoi changer de profil (widget « Multiuser »). */
    static boolean shown(Context c) {
        return enabled(c) && ProfileActivity.provider(c) != null;
    }

    static String fingerprint(Context c) {
        return shown(c) + "/" + Prefs.getInt(c, "profile_rev", 0);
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

    /** Opacités des anneaux de lueur, du bord vers l'intérieur (comme tools/backgrounds.py). */
    private static final int[] GLOW = {0x16, 0x11, 0x0D, 0x09, 0x06, 0x04, 0x02};

    /** Bouton rond : la photo ; sans photo, deux flèches dans un cercle. */
    static Bitmap icon(Context c, Theme t, float sizeDp) {
        float d = c.getResources().getDisplayMetrics().density;
        int size = Math.round(sizeDp * d);
        float r = size / 2f;
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Bitmap photo = photo(c);
        if (photo != null) {
            BitmapShader sh = new BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(size / (float) photo.getWidth(), size / (float) photo.getHeight());
            sh.setLocalMatrix(m);
            p.setShader(sh);
            cv.drawCircle(r, r, r - d, p);
            p.setShader(null);
        } else {
            p.setColor(0x1AFFFFFF);
            cv.drawCircle(r, r, r, p);
        }
        // Même contour que les cartes « liquid glass » : une arête claire posée sur le fond d'écran, à côté
        // de la photo et non dessus, puis une lueur en anneaux qui s'estompe vers l'intérieur.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setColor(0x73FFFFFF);
        cv.drawCircle(r, r, r - 0.5f * d, p);
        p.setStrokeWidth(0.6f * d);
        for (int i = 0; i < GLOW.length; i++) {
            p.setColor(GLOW[i] << 24 | 0xFFFFFF);
            cv.drawCircle(r, r, r - (1.3f + 0.6f * i) * d, p);
        }
        if (photo == null) arrows(cv, r, r, size / 2f, t.accent, 1.8f);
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
