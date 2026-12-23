package fr.pulse.widgets;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.SizeF;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import java.util.ArrayList;

/**
 * Ouvre la liste des profils d'Android. Écran invisible, ouvert une fraction de seconde.
 *
 * Changer de profil est réservé au système : Pulse n'en a pas le droit et ne le demande pas.
 * Il affiche ici, sans le montrer, le widget système « Multiuser » d'Android et appuie sur son bouton
 * « Changer d'utilisateur ». Android demande une fois l'autorisation d'afficher ce widget.
 * Au passage, Pulse garde une petite copie de la photo de profil que ce widget contient.
 * Si le widget manque ou a changé, on ouvre l'écran « Utilisateurs » des Paramètres.
 */
public class ProfileActivity extends Activity {
    /** Extra : autoriser le widget et lire la photo, sans ouvrir la liste des profils. */
    static final String EXTRA_SETUP = "setup";

    private static final String TAG = "Pulse";
    private static final String PKG = "com.android.multiuser";
    private static final String RECEIVER = "MultiuserWidgetReceiver";
    private static final String KEY_ID = "profile_widget_id";
    private static final int HOST_ID = 0x5055;
    private static final int REQ_BIND = 1;
    private static final int W_DP = 320, H_DP = 200;
    private static final long STEP = 40;
    /** Attente maximale du bouton, puis de la photo. */
    private static final long BUTTON_TIMEOUT = 3000;
    private static final long PHOTO_TIMEOUT = 1500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AppWidgetManager manager;
    private AppWidgetHost host;
    private AppWidgetHostView view;
    private boolean listening;
    private boolean setup;
    private int pendingId = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup = getIntent().getBooleanExtra(EXTRA_SETUP, false);
        getWindow().getDecorView().setAlpha(0f);
        manager = AppWidgetManager.getInstance(this);
        host = new AppWidgetHost(this, HOST_ID);

        AppWidgetProviderInfo provider = provider();
        if (provider == null) {
            fallback("Widget système des profils introuvable");
            return;
        }
        int id = Prefs.getInt(this, KEY_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        AppWidgetProviderInfo bound = id == AppWidgetManager.INVALID_APPWIDGET_ID ? null : manager.getAppWidgetInfo(id);
        if (bound != null && provider.provider.equals(bound.provider)) {
            show(id, bound);
        } else {
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) host.deleteAppWidgetId(id);
            if (state == null) bind(provider);
        }
    }

    private AppWidgetProviderInfo provider() {
        for (AppWidgetProviderInfo i : manager.getInstalledProvidersForPackage(PKG, null)) {
            if (i.provider.getClassName().endsWith(RECEIVER)) return i;
        }
        return null;
    }

    // ---------- Autorisation (une seule fois) ----------

    private void bind(AppWidgetProviderInfo provider) {
        pendingId = host.allocateAppWidgetId();
        Bundle o = new Bundle();
        o.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, W_DP);
        o.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, W_DP);
        o.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, H_DP);
        o.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, H_DP);
        ArrayList<SizeF> sizes = new ArrayList<>();
        sizes.add(new SizeF(W_DP, H_DP));
        o.putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, sizes);
        if (manager.bindAppWidgetIdIfAllowed(pendingId, provider.getProfile(), provider.provider, o)) {
            bound(pendingId);
            return;
        }
        Intent ask = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.getProfile())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, o);
        try {
            startActivityForResult(ask, REQ_BIND);
        } catch (Exception e) {
            host.deleteAppWidgetId(pendingId);
            fallback("Autorisation du widget système impossible");
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != REQ_BIND) return;
        int id = data == null ? pendingId : data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId);
        if (result == RESULT_OK && id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            bound(id);
        } else {
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) host.deleteAppWidgetId(id);
            finish();
        }
    }

    private void bound(int id) {
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(id);
        if (info == null) {
            fallback("Widget système des profils illisible");
            return;
        }
        Prefs.putInt(this, KEY_ID, id);
        show(id, info);
    }

    // ---------- Appui sur le bouton du widget système ----------

    private void show(int id, AppWidgetProviderInfo info) {
        try {
            host.startListening();
            listening = true;
            view = host.createView(this, id, info);
            float d = getResources().getDisplayMetrics().density;
            FrameLayout root = new FrameLayout(this);
            root.addView(view, new FrameLayout.LayoutParams(Math.round(W_DP * d), Math.round(H_DP * d)));
            setContentView(root);
        } catch (Exception e) {
            Log.e(TAG, "Widget des profils", e);
            fallback("Widget système des profils illisible");
            return;
        }
        if (setup) waitPhoto(PHOTO_TIMEOUT * 2);
        else waitButton(switchLabel(), BUTTON_TIMEOUT);
    }

    private void waitButton(String label, long left) {
        // On cherche dans le contenu : le cadre du widget porte lui-même le nom du widget.
        View button = label == null ? null : find(view.getChildAt(0), label);
        if (button != null && button.performClick()) {
            // La liste des profils s'ouvre par-dessus ; cet écran ne doit plus rien intercepter.
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            waitPhoto(PHOTO_TIMEOUT);
        } else if (label == null || left <= 0) {
            fallback("Bouton de changement de profil introuvable");
        } else {
            handler.postDelayed(() -> waitButton(label, left - STEP), STEP);
        }
    }

    /** Libellé exact du bouton, lu dans l'appli système : on n'appuie jamais sur un autre bouton. */
    private String switchLabel() {
        try {
            Resources r = getPackageManager().getResourcesForApplication(PKG);
            for (String name : new String[] {"switch_user_button_content_description", "switch_user_button_title"}) {
                int id = r.getIdentifier(name, "string", PKG);
                if (id == 0) id = r.getIdentifier(name, "string", PKG + ".widget");
                if (id != 0) return r.getString(id);
            }
        } catch (Exception e) {
            Log.w(TAG, "Libellé du bouton de profil", e);
        }
        return null;
    }

    private static View find(View v, String label) {
        if (v == null || v.getVisibility() != View.VISIBLE) return null;
        CharSequence d = v.getContentDescription();
        if (d != null && label.contentEquals(d)) {
            View c = clickable(v);
            if (c != null) return c;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = find(g.getChildAt(i), label);
                if (f != null) return f;
            }
        }
        return null;
    }

    /** La vue qui porte le libellé, ou son premier descendant cliquable. */
    private static View clickable(View v) {
        if (v.hasOnClickListeners()) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = clickable(g.getChildAt(i));
                if (f != null) return f;
            }
        }
        return null;
    }

    // ---------- Photo du profil ----------

    private void waitPhoto(long left) {
        Bitmap b = photo(view, null);
        if (b != null) {
            try {
                if (Profile.saveAuto(this, b)) Updater.redrawAsync(this, null);
            } catch (Exception e) {
                Log.w(TAG, "Photo de profil", e);
            }
            finish();
        } else if (left <= 0 || (!setup && Profile.hasAuto(this))) {
            if (setup) toast("Photo de profil non trouvée : choisissez une image");
            finish();
        } else {
            handler.postDelayed(() -> waitPhoto(left - STEP), STEP);
        }
    }

    /** La plus grande image du widget : les icônes des boutons, elles, sont vectorielles. */
    private static Bitmap photo(View v, Bitmap best) {
        if (v instanceof ImageView) {
            Drawable d = ((ImageView) v).getDrawable();
            if (d instanceof BitmapDrawable) {
                Bitmap b = ((BitmapDrawable) d).getBitmap();
                if (b != null && b.getWidth() >= 48 && b.getHeight() >= 48
                        && (best == null || b.getWidth() > best.getWidth())) best = b;
            }
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) best = photo(g.getChildAt(i), best);
        }
        return best;
    }

    // ---------- Secours et fin ----------

    private void fallback(String why) {
        Log.w(TAG, why);
        if (setup) {
            toast(why);
        } else {
            try {
                startActivity(new Intent("android.settings.USER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                toast(why);
            }
        }
        finish();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    @Override
    public void finish() {
        super.finish();
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (listening) {
            try {
                host.stopListening();
            } catch (Exception ignored) {
                // déjà arrêté
            }
        }
        super.onDestroy();
    }
}
