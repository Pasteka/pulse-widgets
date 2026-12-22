package fr.pulse.widgets;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.util.Log;
import android.widget.RemoteViews;

import android.os.Bundle;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Point central. Deux niveaux :
 *  - mise à jour complète : relit la météo chez Breezy et mesure le système, puis redessine ;
 *  - redessin : réutilise les dernières données en mémoire (changement de page, minute qui passe).
 * Une seule opération à la fois.
 */
final class Updater {
    private static final String TAG = "Pulse";
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    private static WeatherData lastWeather;
    private static SystemStats lastStats;
    /** Dernière empreinte envoyée à chaque widget : rien n'est redessiné si elle n'a pas changé. */
    private static final Map<Integer, String> lastFp = new HashMap<>();

    private Updater() {}

    /** Mise à jour complète en arrière-plan ; done (facultatif) est appelé à la fin. */
    static void requestAsync(Context ctx, Runnable done) {
        run(ctx, done, app -> {
            refreshData(app);
            drawAll(app);
        });
    }

    /** Redessine avec les données en mémoire (complète si rien n'est encore en mémoire). */
    static void redrawAsync(Context ctx, Runnable done) {
        run(ctx, done, app -> {
            if (lastStats == null) refreshData(app);
            drawAll(app);
        });
    }

    /** Chaque minute, écran allumé : seulement le widget Pulse (nouvelle heure). */
    static void tickAsync(Context ctx) {
        run(ctx, null, app -> {
            AppWidgetManager m = AppWidgetManager.getInstance(app);
            int[] ids = m.getAppWidgetIds(new ComponentName(app, PulseWidget.class));
            if (ids.length == 0) return;
            if (lastStats == null) refreshData(app);
            drawPulse(app, m, ids, Theme.load(app));
        });
    }

    /** Note seulement un point de batterie pour la courbe (écran éteint), sans redessiner. */
    static void recordOnly(Context ctx) {
        run(ctx, null, app -> History.record(app, SystemStats.read(app, false)));
    }

    private interface Job {
        void run(Context app) throws Exception;
    }

    private static void run(Context ctx, Runnable done, Job job) {
        final Context app = ctx.getApplicationContext();
        EXEC.execute(() -> {
            try {
                job.run(app);
            } catch (Throwable t) {
                Log.e(TAG, "Mise à jour échouée", t);
            } finally {
                if (done != null) done.run();
            }
        });
    }

    private static void refreshData(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int pulse = m.getAppWidgetIds(new ComponentName(c, PulseWidget.class)).length;
        int weather = m.getAppWidgetIds(new ComponentName(c, WeatherWidget.class)).length;
        int system = m.getAppWidgetIds(new ComponentName(c, SystemWidget.class)).length;

        if (pulse + weather > 0) {
            lastWeather = BreezyClient.read(c);
            // Météo d'abord : c'est instantané, on l'affiche sans attendre la mesure du CPU.
            if (lastStats != null) drawAll(c);
        }
        SystemStats s = SystemStats.read(c, pulse + system > 0);
        History.record(c, s);
        lastStats = s;
    }

    private static void drawAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Theme t = Theme.load(c);
        long now = System.currentTimeMillis();
        drawPulse(c, m, m.getAppWidgetIds(new ComponentName(c, PulseWidget.class)), t);
        String base = t.fingerprint() + "|" + weatherFp() + "|" + (now / 3600_000L);
        for (int id : m.getAppWidgetIds(new ComponentName(c, WeatherWidget.class))) {
            push(m, id, base + "|" + sizeFp(m, id), () -> WeatherWidget.build(c, m, id, lastWeather, t, now));
        }
        String sys = t.fingerprint() + "|" + statsFp() + "|" + (lastStats == null ? 0 : lastStats.time / 60_000L);
        for (int id : m.getAppWidgetIds(new ComponentName(c, SystemWidget.class))) {
            push(m, id, sys + "|" + sizeFp(m, id), () -> SystemWidget.build(c, lastStats, t));
        }
    }

    private static void drawPulse(Context c, AppWidgetManager m, int[] ids, Theme t) {
        long now = System.currentTimeMillis();
        boolean imageClock = Prefs.unlockMode(c) && PulseService.running;
        // L'heure dessinée en image change chaque minute ; l'horloge native, elle, se met à jour seule.
        boolean drawnClock = imageClock && !ClockRenderer.isNative(t);
        // Ligne contextuelle : « dans 12 min » seulement si l'en-tête est redessiné chaque minute.
        Headline line = Headline.compute(c, lastWeather, now, imageClock);
        String base = t.fingerprint() + "|" + weatherFp() + "|" + statsFp() + "|" + imageClock
                + "|" + (drawnClock ? now / 60_000L : now / 3600_000L) + "|" + Pages.nextAlarm(c)
                + "|" + line.kind + line.text;
        for (int id : ids) {
            String fp = base + "|" + Prefs.page(c, id) + "|" + sizeFp(m, id);
            push(m, id, fp, () -> PulseWidget.build(c, m, id, lastWeather, lastStats, t, now, imageClock, line));
        }
    }

    private static String weatherFp() {
        WeatherData w = lastWeather;
        return w == null ? "-" : w.state + "/" + w.refreshTime + "/" + w.place;
    }

    private static String statsFp() {
        SystemStats s = lastStats;
        if (s == null) return "-";
        return s.batteryPct + "/" + s.status + "/" + s.cpuPct + "/" + s.ramPct + "/" + Math.round(s.tempC)
                + "/" + Math.round(s.powerW * 10) + "/" + s.thermal + "/" + Arrays.hashCode(s.cores)
                + "/" + (s.time / 300_000L);
    }

    private static String sizeFp(AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        if (o == null) return "";
        return o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) + "x"
                + o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
    }

    private interface Builder {
        RemoteViews build();
    }

    private static void push(AppWidgetManager m, int id, String fp, Builder b) {
        if (fp != null && fp.equals(lastFp.get(id))) return;
        try {
            m.updateAppWidget(id, b.build());
            lastFp.put(id, fp);
        } catch (Throwable t) {
            Log.e(TAG, "Widget " + id + " non redessiné", t);
        }
    }
}
