package fr.pulse.widgets;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Écran de réglages et de diagnostic. */
public class MainActivity extends Activity {
    private static final int REQ_BREEZY = 7;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFFAFC0DA;
    private static final int ACCENT = 0xFFA8C7FA;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private float density;

    private TextView breezyStatus;
    private Button breezyButton;
    private TextView cpuResult;
    private TextView usage;
    private TextView battery;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        density = getResources().getDisplayMetrics().density;

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0E1420);
        scroll.setClipToPadding(false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(20), px(12), px(20), px(28));
        scroll.addView(box);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets i = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(scroll);

        box.addView(title("Pulse"));
        box.addView(text("Widgets System Pulse et Météo. Pour les ajouter : appui long sur l'écran d'accueil → Widgets → Pulse.", true));

        // --- Météo ---
        box.addView(section("Météo · Breezy Weather"));
        breezyStatus = text("…", false);
        box.addView(breezyStatus);
        breezyButton = button("Autoriser l'accès à Breezy Weather",
                v -> requestPermissions(new String[] {BreezyClient.PERMISSION}, REQ_BREEZY));
        box.addView(breezyButton);
        box.addView(button("Permissions de Pulse", v -> startActivity(
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)))));
        box.addView(text("Facultatif : dans Breezy Weather, activez le partage des mises à jour vers Pulse. "
                + "Le widget se rafraîchira dès que Breezy reçoit de nouvelles prévisions.", true));

        // --- Mise à jour ---
        box.addView(section("Mise à jour des widgets"));
        Switch unlock = new Switch(this);
        unlock.setText("Au déverrouillage (service résident)");
        unlock.setTextColor(WHITE);
        unlock.setTextSize(16);
        unlock.setPadding(0, px(6), 0, px(6));
        unlock.setChecked(Prefs.unlockMode(this));
        unlock.setOnCheckedChangeListener((b, on) -> {
            Prefs.setUnlockMode(this, on);
            ServiceControl.apply(this);
        });
        box.addView(unlock);
        box.addView(text("Activé : un petit service attend le déverrouillage et ne fait rien d'autre entre-temps. "
                + "Désactivé : mise à jour toutes les 15 minutes. La notification du service reste invisible "
                + "tant que Pulse n'a pas le droit d'envoyer des notifications.", true));

        // --- CPU ---
        box.addView(section("Processeur · diagnostic"));
        Map<String, String> methods = new LinkedHashMap<>();
        methods.put(Prefs.CPU_AUTO, "Automatique (la première source lisible)");
        methods.put(Prefs.CPU_IDLE, "Veille des cœurs");
        methods.put(Prefs.CPU_FREQ, "Fréquences");
        methods.put(Prefs.CPU_HEADROOM, "API Android 16");
        RadioGroup group = new RadioGroup(this);
        Map<Integer, String> ids = new LinkedHashMap<>();
        String current = Prefs.cpuMethod(this);
        for (Map.Entry<String, String> e : methods.entrySet()) {
            RadioButton rb = new RadioButton(this);
            int id = View.generateViewId();
            rb.setId(id);
            rb.setText(e.getValue());
            rb.setTextColor(WHITE);
            group.addView(rb);
            ids.put(id, e.getKey());
            if (e.getKey().equals(current)) rb.setChecked(true);
        }
        group.setOnCheckedChangeListener((g, checkedId) -> {
            String m = ids.get(checkedId);
            if (m != null) {
                Prefs.setCpuMethod(this, m);
                Updater.requestAsync(this, null);
            }
        });
        box.addView(group);
        box.addView(button("Tester les trois sources", v -> runCpuTest()));
        cpuResult = text("", false);
        box.addView(cpuResult);

        // --- Consommation ---
        box.addView(section("Consommation de Pulse"));
        usage = text("", false);
        box.addView(usage);
        box.addView(button("Actualiser", v -> refreshTexts()));

        // --- Batterie ---
        box.addView(section("Batterie · valeurs brutes"));
        battery = text("", false);
        box.addView(battery);

        // --- Confidentialité ---
        box.addView(section("Confidentialité"));
        box.addView(text("Pulse n'a pas la permission Internet : il ne peut rien envoyer. Il lit la batterie, "
                + "la mémoire et le processeur du téléphone, et la météo déjà récupérée par Breezy Weather. "
                + "Tout reste sur le téléphone.", true));
    }

    @Override
    protected void onResume() {
        super.onResume();
        ServiceControl.apply(this);
        refreshTexts();
        Updater.requestAsync(this, null);
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        refreshTexts();
        Updater.requestAsync(this, null);
    }

    private void refreshTexts() {
        // Consommation de l'appli elle-même (processus courant, service compris).
        long cpuMs = Process.getElapsedCpuTime();
        long upMs = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime();
        usage.setText("Depuis son dernier démarrage, il y a " + duration(upMs) + ", Pulse a utilisé "
                + Fmt.one(cpuMs / 1000.0) + " s de calcul au total.\n"
                + "Comparez avec Réglages → Batterie → Utilisation de la batterie.");

        SystemStats s = SystemStats.read(this, false);
        battery.setText("Niveau : " + s.batteryPct + " % · " + s.statusText()
                + "\nTension : " + s.voltageMv + " mV"
                + "\nCourant brut : " + (s.currentRaw == Integer.MIN_VALUE ? "indisponible" : s.currentRaw + " (µA)")
                + "\nPuissance : " + (Float.isNaN(s.powerW) ? "—" : Fmt.two(s.powerW) + " W")
                + "\nTempérature batterie : " + (Float.isNaN(s.tempC) ? "—" : Fmt.one(s.tempC) + " °C")
                + "\nRAM : " + s.ramPct + " % (" + (s.ramUsed >> 20) + " / " + (s.ramTotal >> 20) + " Mo)");

        breezyButton.setVisibility(BreezyClient.installed(this) && !BreezyClient.permitted(this) ? View.VISIBLE : View.GONE);
        breezyStatus.setText("Lecture…");
        io.execute(() -> {
            WeatherData w = BreezyClient.read(this);
            String msg;
            if (w.state == WeatherData.OK) {
                msg = "✓ Accès autorisé. Lieu : " + w.place
                        + (w.refreshTime > 0 ? "\nDonnées de Breezy du " + Fmt.dateLong(w.refreshTime, null).toLowerCase() + " à " + Fmt.hhmm(w.refreshTime) : "")
                        + "\n" + w.hours.size() + " heures et " + w.days.size() + " jours de prévisions lus.";
            } else {
                msg = w.problem();
            }
            main.post(() -> breezyStatus.setText(msg));
        });
    }

    private void runCpuTest() {
        cpuResult.setText("Mesure en cours (2 secondes)…");
        io.execute(() -> {
            CpuProbe.Result idle = CpuProbe.idle();
            CpuProbe.Result freq = CpuProbe.freq();
            CpuProbe.Result head = CpuProbe.headroom(this);
            String msg = "Cœurs détectés : " + CpuProbe.cpuCount()
                    + "\nVeille des cœurs : " + show(idle)
                    + "\nFréquences : " + show(freq)
                    + "\nAPI Android 16 : " + show(head)
                    + "\n\nAstuce : lancez le test au repos puis pendant une tâche lourde ; "
                    + "la source qui réagit le plus logiquement est la bonne.";
            main.post(() -> cpuResult.setText(msg));
        });
    }

    private static String show(CpuProbe.Result r) {
        return r == null ? "illisible sur ce téléphone" : r.pct + " %";
    }

    private static String duration(long ms) {
        long min = ms / 60_000;
        if (min < 60) return min + " min";
        long h = min / 60;
        if (h < 48) return h + " h " + (min % 60) + " min";
        return (h / 24) + " jours";
    }

    // ---------- petits constructeurs d'interface ----------

    private int px(int dp) {
        return Math.round(dp * density);
    }

    private TextView title(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(WHITE);
        t.setTextSize(30);
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setPadding(0, px(12), 0, px(6));
        return t;
    }

    private TextView section(String s) {
        TextView t = new TextView(this);
        t.setText(s.toUpperCase());
        t.setTextColor(ACCENT);
        t.setTextSize(13);
        t.setLetterSpacing(0.08f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, px(26), 0, px(8));
        return t;
    }

    private TextView text(String s, boolean muted) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(muted ? MUTED : WHITE);
        t.setTextSize(muted ? 14 : 15);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, px(4), 0, px(4));
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(6);
        b.setLayoutParams(lp);
        return b;
    }
}
