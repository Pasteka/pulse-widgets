package fr.pulse.widgets;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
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
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * Ouvre la liste des profils d'Android. Écran invisible, ouvert une fraction de seconde.
 *
 * Changer de profil est réservé au système : Pulse n'en a pas le droit et ne le demande pas.
 * Il affiche ici, sans le montrer, le widget système « Multiuser » d'Android et appuie sur son bouton
 * « Changer d'utilisateur ». Android demande une fois l'autorisation d'afficher ce widget.
 * Au passage, Pulse garde une petite copie de la photo de profil que ce widget contient.
 * Si le bouton reste introuvable, on montre ce widget au milieu de l'écran, pour un appui à la main.
 * L'écran « Utilisateurs » des Paramètres ne sert que si le widget n'existe pas.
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
    private static final long BUTTON_TIMEOUT = 2500;
    private static final long PHOTO_TIMEOUT = 1500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AppWidgetManager manager;
    private AppWidgetHost host;
    private AppWidgetHostView view;
    private boolean listening;
    private boolean setup;
    /** Le widget système est montré à l'écran, faute d'avoir pu appuyer dessus. */
    private boolean revealed;
    private FrameLayout root;
    private int pendingId = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup = getIntent().getBooleanExtra(EXTRA_SETUP, false);
        getWindow().getDecorView().setAlpha(0f);
        manager = AppWidgetManager.getInstance(this);
        host = new AppWidgetHost(this, HOST_ID);

        AppWidgetProviderInfo provider = provider(this);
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

    /** Le widget système des profils, ou null si ce téléphone ne l'a pas. */
    static AppWidgetProviderInfo provider(Context c) {
        for (AppWidgetProviderInfo i : AppWidgetManager.getInstance(c).getInstalledProvidersForPackage(PKG, null)) {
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
            root = new FrameLayout(this);
            root.addView(view, new FrameLayout.LayoutParams(Math.round(W_DP * d), Math.round(H_DP * d),
                    Gravity.CENTER));
            setContentView(root);
        } catch (Exception e) {
            Log.e(TAG, "Widget des profils", e);
            fallback("Widget système des profils illisible");
            return;
        }
        if (setup) waitPhoto(PHOTO_TIMEOUT * 2);
        else waitButton(switchLabels(), BUTTON_TIMEOUT);
    }

    private void waitButton(Set<String> labels, long left) {
        View button = ProfileButton.find(view, labels);
        if (button != null && button.performClick()) {
            // La liste des profils s'ouvre par-dessus ; cet écran ne doit plus rien intercepter.
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            waitPhoto(PHOTO_TIMEOUT);
        } else if (left <= 0) {
            reveal();
        } else {
            handler.postDelayed(() -> waitButton(labels, left - STEP), STEP);
        }
    }

    /** Libellés exacts du bouton, lus dans l'appli système : on n'appuie jamais sur un autre bouton. */
    private Set<String> switchLabels() {
        Set<String> out = new HashSet<>();
        try {
            Resources r = getPackageManager().getResourcesForApplication(PKG);
            for (String name : new String[] {"switch_user_button_content_description", "switch_user_button_title"}) {
                int id = r.getIdentifier(name, "string", PKG);
                if (id == 0) id = r.getIdentifier(name, "string", PKG + ".widget");
                if (id != 0) out.add(r.getString(id));
            }
        } catch (Exception e) {
            Log.w(TAG, "Libellé du bouton de profil", e);
        }
        if (out.isEmpty()) {
            // Noms de ressources absents de l'appli compilée : textes connus, en français et en anglais.
            out.add("Changer d'utilisateur");
            out.add("Switch user");
        }
        return out;
    }

    /** Secours : le widget système, au milieu de l'écran. Toucher à côté le referme. */
    private void reveal() {
        Log.w(TAG, "Bouton de changement de profil introuvable");
        revealed = true;
        root.setOnClickListener(v -> finish());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        getWindow().setDimAmount(0.5f);
        getWindow().getDecorView().setAlpha(1f);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        // La liste des profils vient de s'ouvrir par-dessus le widget montré : il n'a plus rien à faire là.
        if (revealed && !focus) finish();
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
