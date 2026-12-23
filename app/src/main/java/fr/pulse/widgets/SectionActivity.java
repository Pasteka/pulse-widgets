package fr.pulse.widgets;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Une catégorie de réglages (ouverte depuis l'accueil ; le geste retour y ramène). */
public class SectionActivity extends Activity {
    static final String EXTRA = "section";
    static final String APPEARANCE = "appearance";
    static final String CLOCK = "clock";
    static final String PROFILE = "profile";
    static final String WEATHER = "weather";
    static final String SYSTEM = "system";
    static final String UPDATES = "updates";
    static final String ABOUT = "about";

    private static final int REQ_BREEZY = 7;
    private static final int REQ_IMAGE = 8;
    private static final String[] CPU_METHODS = {Prefs.CPU_AUTO, Prefs.CPU_IDLE, Prefs.CPU_FREQ, Prefs.CPU_HEADROOM};
    private static final String[] CPU_NAMES = {
        "Automatique (la première source lisible)", "Veille des cœurs", "Fréquences", "API Android 16"
    };

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private Ui ui;
    private String section;

    // Éléments mis à jour à l'affichage
    private FrameLayout preview;
    private ImageView previewClock;
    private LinearLayout swatches;
    private Switch accentAuto;
    private ImageView profileIcon;
    private View profileClear;
    private TextView breezyStatus;
    private View breezyButton;
    private TextView cpuResult;
    private TextView usage;
    private TextView battery;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new Ui(this);
        section = getIntent().getStringExtra(EXTRA);
        if (section == null) section = APPEARANCE;
        switch (section) {
            case CLOCK:
                buildClock();
                break;
            case PROFILE:
                buildProfile();
                break;
            case WEATHER:
                buildWeather();
                break;
            case SYSTEM:
                buildSystem();
                break;
            case UPDATES:
                buildUpdates();
                break;
            case ABOUT:
                buildAbout();
                break;
            default:
                buildAppearance();
                break;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        refresh();
        Updater.requestAsync(this, null);
    }

    // ---------- Apparence ----------

    private void buildAppearance() {
        LinearLayout box = ui.screen("Apparence", null, true);
        addPreview(box);

        ui.caption(box, "Effet du fond");
        LinearLayout bg = ui.card(box);
        ui.choices(bg, Theme.BG_NAMES, Prefs.getInt(this, "bg_style", 0), i -> set("bg_style", i));
        ui.info(bg, "Android ne permet ni flou ni déformation derrière un widget : le « liquid glass » "
                + "en reprend les reflets (arête claire, lueur douce sur les bords, coins lumineux).", true);

        ui.caption(box, "Opacité");
        ui.choices(ui.card(box), Theme.OPACITY_NAMES, Prefs.getInt(this, "bg_opacity", 1), i -> set("bg_opacity", i));

        ui.caption(box, "Couleur d'accent");
        LinearLayout colors = ui.card(box);
        accentAuto = ui.switchRow(colors, "Couleurs du fond d'écran",
                "L'accent suit la palette Material You calculée par Android. Pulse ne lit pas l'image du fond.",
                Prefs.getBool(this, "accent_auto", false), (b, on) -> setBool("accent_auto", on));
        swatches = new LinearLayout(this);
        swatches.setOrientation(LinearLayout.HORIZONTAL);
        swatches.setPadding(ui.px(16), ui.px(16), ui.px(16), ui.px(16));
        for (int i = 0; i < Theme.ACCENTS.length; i++) {
            final int index = i;
            View dot = new View(this);
            dot.setContentDescription(Theme.ACCENT_NAMES[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(34), ui.px(34));
            lp.rightMargin = ui.px(10);
            dot.setOnClickListener(v -> {
                // Choisir une pastille reprend la main sur les couleurs du fond d'écran.
                Prefs.putBool(this, "accent_auto", false);
                if (accentAuto != null) accentAuto.setChecked(false);
                set("accent", index);
            });
            swatches.addView(dot, lp);
        }
        ui.custom(colors, swatches);

        ui.caption(box, "Animations");
        ui.switchRow(ui.card(box), "Animer la météo",
                "Pluie, neige, rayons du soleil. C'est le lanceur qui anime : "
                        + "Pulse ne se réveille pas pour ça.",
                Prefs.getBool(this, "animations", false), (b, on) -> setBool("animations", on));
    }

    // ---------- Horloge ----------

    private void buildClock() {
        LinearLayout box = ui.screen("Horloge", null, true);
        addPreview(box);
        ui.caption(box, "Style");
        ui.choices(ui.card(box), ClockRenderer.STYLE_NAMES,
                Prefs.getInt(this, "clock_style", ClockRenderer.DEFAULT_STYLE), i -> set("clock_style", i));
        ui.caption(box, "Taille du widget Horloge (Pulse Set)");
        LinearLayout size = ui.card(box);
        int[] sizes = {ClockSize.LARGE, ClockSize.MEDIUM, ClockSize.NORMAL};
        int current = 0;
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i] == Prefs.getInt(this, "clock_size", ClockSize.LARGE)) current = i;
        }
        ui.choices(size, new String[] {"Grande, d'un bord à l'autre", "Mesurée, alignée sur le texte des cartes",
                "Normale"}, current, i -> set("clock_size", sizes[i]));
        ui.info(size, "« Grande » et « Mesurée » suivent la hauteur du widget dans le lanceur. "
                + "Hauteur conseillée dans Grace Launcher : 120 pour Grande, 104 pour Mesurée, 88 pour Normale.", true);
        ui.caption(box, "Couleurs");
        ui.switchRow(ui.card(box), "Minutes en couleur d'accent", null,
                Prefs.getBool(this, "clock_minutes_accent", true), (b, on) -> setBool("clock_minutes_accent", on));
        ui.caption(box, "Bon à savoir");
        ui.info(ui.card(box), "Les styles A à G sont dessinés en image avec Google Sans Flex, redessinés chaque "
                + "minute écran allumé. Le style H laisse Android tenir l'heure lui-même : aucun redessin. "
                + "S'il affiche une police ordinaire, c'est qu'Android refuse la police dans les widgets.", true);
    }

    // ---------- Profil ----------

    private void buildProfile() {
        LinearLayout box = ui.screen("Profil", "Passer d'un profil Android à l'autre", true);
        LinearLayout card = ui.card(box);
        ui.switchRow(card, "Bouton de profil", "À droite des onglets, ou à côté de l'horloge dans le set",
                Profile.enabled(this), (b, on) -> setBool("profile_button", on));

        ui.caption(box, "Image du bouton");
        LinearLayout img = ui.card(box);
        profileIcon = new ImageView(this);
        profileIcon.setScaleType(ImageView.ScaleType.CENTER);
        profileIcon.setPadding(0, ui.px(16), 0, ui.px(16));
        ui.custom(img, profileIcon);
        ui.button(img, "Utiliser la photo de ce profil", v -> {
            Profile.clearCustom(this);
            startActivity(new Intent(this, ProfileActivity.class).putExtra(ProfileActivity.EXTRA_SETUP, true));
        });
        ui.button(img, "Choisir une image…", v -> pickImage());
        profileClear = ui.button(img, "Retirer l'image choisie", v -> {
            Profile.clearCustom(this);
            refresh();
            Updater.redrawAsync(this, null);
        });

        ui.caption(box, "Comment ça marche");
        ui.info(ui.card(box), "Changer de profil est réservé au système : Pulse n'en a pas le droit. Il appuie pour "
                + "vous sur le bouton du widget « Multiuser » d'Android, qui ouvre la liste des profils. Au premier "
                + "usage, Android demande une fois d'autoriser Pulse à afficher ce widget. Le code du profil reste "
                + "demandé.", true);
    }

    private void pickImage() {
        try {
            startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), REQ_IMAGE);
        } catch (Exception e) {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), REQ_IMAGE);
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != REQ_IMAGE || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        io.execute(() -> {
            boolean ok;
            try {
                Profile.saveCustom(this, uri);
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean done = ok;
            main.post(() -> {
                if (!done) Toast.makeText(this, "Image illisible", Toast.LENGTH_LONG).show();
                refresh();
                Updater.redrawAsync(this, null);
            });
        });
    }

    // ---------- Météo ----------

    private void buildWeather() {
        LinearLayout box = ui.screen("Météo", "Les données viennent de Breezy Weather", true);
        LinearLayout card = ui.card(box);
        breezyStatus = ui.info(card, "Lecture…", false);
        breezyButton = ui.button(card, "Autoriser l'accès à Breezy Weather",
                v -> requestPermissions(new String[] {BreezyClient.PERMISSION}, REQ_BREEZY));
        ui.button(card, "Permissions de Pulse", v -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))));

        ui.caption(box, "Mes pollens");
        LinearLayout pollens = ui.card(box);
        ui.info(pollens, "Le widget affiche le plus fort des pollens cochés : neutre s'il est faible, jaune modéré, "
                + "orange élevé, rouge très élevé.", true);
        for (int i = 0; i < Indicators.POLLEN_IDS.length; i++) {
            final String key = "pollen_" + Indicators.POLLEN_IDS[i];
            ui.switchRow(pollens, Indicators.POLLEN_NAMES[i], Indicators.POLLEN_SEASONS[i],
                    Indicators.tracked(this, i), (b, on) -> setBool(key, on));
        }

        ui.caption(box, "Vent et UV");
        ui.info(ui.card(box), "Vent : les rafales s'affichent en jaune dès 60 km/h, orange dès 80, rouge dès 100. Pendant "
                + "une vigilance vent, sa couleur s'applique dès 50 km/h.\nUV : maximum restant de la journée, jaune "
                + "dès 3, orange dès 6, rouge dès 8.", true);

        ui.caption(box, "Vigilance, pluie et soleil");
        LinearLayout line = ui.card(box);
        ui.info(line, "Une vigilance ou de la pluie s'affiche sous l'alarme (grand widget) ou sous la photo de profil "
                + "(widget Horloge du set). Dans le set, le lever et le coucher du soleil apparaissent dans le "
                + "widget Météo, pendant l'heure qui les précède. "
                + "Un toucher sur la ligne ouvre Breezy Weather.", true);
        ui.switchRow(line, "Pluie dans l'heure", "« Pluie dans 12 min », « Pluie jusqu'à 17:20 »",
                Prefs.getBool(this, "rain_soon", true), (b, on) -> setBool("rain_soon", on));
        ui.caption(box, "Vigilances météo");
        int level = 0;
        for (int i = 0; i < Headline.LEVELS.length; i++) {
            if (Headline.LEVELS[i] == Prefs.getInt(this, "alert_level", Headline.DEFAULT_LEVEL)) level = i;
        }
        ui.choices(ui.card(box), Headline.LEVEL_NAMES, level, i -> set("alert_level", Headline.LEVELS[i]));

        ui.caption(box, "Facultatif");
        ui.info(ui.card(box), "Dans Breezy Weather, activez le partage des mises à jour vers Pulse : le widget se "
                + "rafraîchira dès que Breezy reçoit de nouvelles prévisions. La pluie dans l'heure n'est "
                + "affichée que si les prévisions ont moins de 45 minutes : une mise à jour fréquente dans "
                + "Breezy permet d'en profiter.", true);
    }

    // ---------- Système ----------

    private void buildSystem() {
        LinearLayout box = ui.screen("Système", null, true);
        ui.caption(box, "Mémoire");
        ui.switchRow(ui.card(box), "RAM en gigaoctets", "Afficher la mémoire utilisée en Go plutôt qu'en %",
                Prefs.getBool(this, "ram_gb", false), (b, on) -> setBool("ram_gb", on));

        ui.caption(box, "Processeur");
        LinearLayout cpu = ui.card(box);
        ui.switchRow(cpu, "Une barre par cœur", "Remplace la barre unique par une petite barre pour chaque cœur",
                Prefs.getBool(this, "cpu_cores", false), (b, on) -> setBool("cpu_cores", on));
        ui.info(cpu, "Android ne donne pas la vraie charge du processeur : Pulse l'estime. Les fréquences des "
                + "cœurs sont la source la plus fiable sous GrapheneOS.", true);
        int current = 0;
        for (int i = 0; i < CPU_METHODS.length; i++) if (CPU_METHODS[i].equals(Prefs.cpuMethod(this))) current = i;
        ui.choices(cpu, CPU_NAMES, current, i -> {
            Prefs.setCpuMethod(this, CPU_METHODS[i]);
            Updater.requestAsync(this, null);
        });
        ui.button(cpu, "Tester les trois sources", v -> runCpuTest());
        cpuResult = ui.info(cpu, "", false);
        cpuResult.setVisibility(View.GONE);

        ui.caption(box, "Batterie");
        ui.switchRow(ui.card(box), "Animer la charge", "Une onde parcourt la barre verte pendant que le téléphone charge",
                Prefs.getBool(this, "charge_wave", true), (b, on) -> setBool("charge_wave", on));

        ui.caption(box, "Batterie · valeurs brutes");
        battery = ui.info(ui.card(box), "", false);
    }

    // ---------- Mise à jour et consommation ----------

    private void buildUpdates() {
        LinearLayout box = ui.screen("Mise à jour", null, true);
        ui.caption(box, "Rafraîchissement");
        LinearLayout card = ui.card(box);
        ui.switchRow(card, "Au déverrouillage", "Service résident ; l'heure en image est redessinée chaque minute, "
                + "écran allumé seulement", Prefs.unlockMode(this), (b, on) -> {
                    Prefs.setUnlockMode(this, on);
                    ServiceControl.apply(this);
                });
        ui.info(card, "Désactivé : mise à jour toutes les 15 minutes et horloge du système. La notification du "
                + "service reste invisible tant que Pulse n'a pas le droit d'envoyer des notifications.", true);

        ui.caption(box, "Consommation de Pulse");
        LinearLayout use = ui.card(box);
        usage = ui.info(use, "", false);
        ui.button(use, "Actualiser", v -> refresh());
    }

    // ---------- Confidentialité et à propos ----------

    private void buildAbout() {
        LinearLayout box = ui.screen("Confidentialité", null, true);
        ui.caption(box, "Ce que Pulse peut faire");
        ui.info(ui.card(box), "• Aucun accès Internet : la permission n'est pas déclarée.\n"
                + "• Ni localisation, ni capteurs, ni fichiers, ni contacts, ni agenda.\n"
                + "• Lecture seule de la météo de Breezy Weather (révocable).\n"
                + "• Un service résident pour la mise à jour au déverrouillage.\n"
                + "• Affichage du widget système des profils, si vous utilisez le bouton de profil.\n"
                + "Tout reste sur le téléphone.", false);
        ui.caption(box, "Licences");
        ui.info(ui.card(box), "Police de l'horloge : Google Sans Flex, sous licence SIL Open Font License 1.1 "
                + "(texte complet inclus dans l'appli). Idées d'interface inspirées de Nightshore, "
                + "réécrites sans reprise de code.", true);
        ui.caption(box, "Version");
        String version = "?";
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            version = pi.versionName + " (" + pi.getLongVersionCode() + ")";
        } catch (Exception ignored) {
            // sans importance
        }
        ui.info(ui.card(box), "Pulse " + version, false);
    }

    // ---------- Aperçu (fond + horloge) ----------

    private void addPreview(LinearLayout box) {
        preview = new FrameLayout(this);
        preview.setPadding(ui.px(22), ui.px(20), ui.px(22), ui.px(20));
        previewClock = new ImageView(this);
        preview.addView(previewClock, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.START));
        // Fond d'écran factice derrière l'aperçu, pour juger la transparence.
        FrameLayout backdrop = new FrameLayout(this);
        GradientDrawable wall = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFF3A2D9E, 0xFF1B2A8C, 0xFF0A0F3D});
        wall.setCornerRadius(ui.px(24));
        backdrop.setBackground(wall);
        backdrop.setPadding(ui.px(14), ui.px(14), ui.px(14), ui.px(14));
        backdrop.addView(preview);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.px(8);
        box.addView(backdrop, lp);
    }

    // ---------- Mises à jour de l'affichage ----------

    private void set(String key, int value) {
        Prefs.putInt(this, key, value);
        refresh();
        Updater.redrawAsync(this, null);
    }

    private void setBool(String key, boolean value) {
        Prefs.putBool(this, key, value);
        refresh();
        Updater.redrawAsync(this, null);
    }

    private void refresh() {
        Theme t = Theme.load(this);
        if (preview != null) {
            preview.setBackgroundResource(t.background);
            previewClock.setImageBitmap(ClockRenderer.render(this, t, System.currentTimeMillis(),
                    ClockRenderer.headerHeight(this), 0));
        }
        if (swatches != null) {
            int selected = Prefs.getInt(this, "accent", 0);
            for (int i = 0; i < swatches.getChildCount(); i++) {
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(Theme.ACCENTS[i]);
                if (i == selected && !t.accentAuto) g.setStroke(ui.px(3), Ui.WHITE);
                swatches.getChildAt(i).setBackground(g);
                swatches.getChildAt(i).setAlpha(t.accentAuto ? 0.35f : 1f);
            }
        }
        if (profileIcon != null) {
            profileIcon.setImageBitmap(Profile.icon(this, t, 76));
            profileClear.setVisibility(Profile.hasCustom(this) ? View.VISIBLE : View.GONE);
        }
        if (breezyStatus != null) {
            breezyButton.setVisibility(BreezyClient.installed(this) && !BreezyClient.permitted(this)
                    ? View.VISIBLE : View.GONE);
            io.execute(() -> {
                WeatherData w = BreezyClient.read(this);
                String msg;
                if (w.state == WeatherData.OK) {
                    msg = "✓ Accès autorisé · " + w.place
                            + (w.refreshTime > 0 ? "\nDonnées de Breezy mises à jour à " + Fmt.hhmm(w.refreshTime) : "")
                            + "\n" + w.hours.size() + " heures et " + w.days.size() + " jours de prévisions lus."
                            + "\nPluie dans l'heure : " + (w.minutelySource == null
                                    ? "non fournie par la source choisie dans Breezy" : w.minutelySource)
                            + "\nVigilances : " + (w.alertSource == null
                                    ? "non fournies par la source choisie dans Breezy" : w.alertSource
                                    + " · " + w.alerts.size() + " en cours ou à venir")
                            + "\nPollens : " + (w.pollenSource == null
                                    ? "aucune source. Dans Breezy, choisissez Atmo France pour le pollen" : w.pollenSource);
                } else {
                    msg = w.problem();
                }
                main.post(() -> breezyStatus.setText(msg));
            });
        }
        if (battery != null) {
            SystemStats s = SystemStats.read(this, false);
            battery.setText("Niveau : " + s.batteryPct + " % · " + s.statusText()
                    + "\nTension : " + s.voltageMv + " mV"
                    + "\nCourant brut : " + (s.currentRaw == Integer.MIN_VALUE ? "indisponible" : s.currentRaw + " µA")
                    + "\nPuissance : " + (Float.isNaN(s.powerW) ? "—" : Fmt.two(s.powerW) + " W")
                    + "\nTempérature batterie : " + (Float.isNaN(s.tempC) ? "—" : Fmt.one(s.tempC) + " °C")
                    + " · " + s.thermalText()
                    + "\nRAM : " + s.ramPct + " % (" + Fmt.gb(s.ramUsed) + " sur " + Fmt.gb(s.ramTotal) + ")");
        }
        if (usage != null) {
            long cpuMs = Process.getElapsedCpuTime();
            long upMs = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime();
            usage.setText("Depuis son dernier démarrage, il y a " + duration(upMs) + ", Pulse a utilisé "
                    + Fmt.one(cpuMs / 1000.0) + " s de calcul au total.\n"
                    + "À comparer avec Réglages → Batterie → Utilisation de la batterie.");
        }
    }

    private void runCpuTest() {
        cpuResult.setVisibility(View.VISIBLE);
        cpuResult.setText("Mesure en cours (2 secondes)…");
        io.execute(() -> {
            CpuProbe.Result idle = CpuProbe.idle();
            CpuProbe.Result freq = CpuProbe.freq();
            CpuProbe.Result head = CpuProbe.headroom(this);
            CpuProbe.Cores cores = CpuProbe.cores();
            String msg = "Cœurs détectés : " + CpuProbe.cpuCount()
                    + (cores == null ? "" : " · " + Fmt.one(cores.peakGhz) + " GHz au plus haut")
                    + "\nVeille des cœurs : " + show(idle)
                    + "\nFréquences : " + show(freq)
                    + "\nAPI Android 16 : " + show(head)
                    + "\n\nAstuce : testez au repos, puis en filmant ; la source qui réagit logiquement est la bonne.";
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
}
