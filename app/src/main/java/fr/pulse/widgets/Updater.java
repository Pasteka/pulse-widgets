package fr.pulse.widgets;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.util.Log;
import android.widget.RemoteViews;

import android.os.Bundle;
import android.os.SystemClock;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Point central. Deux niveaux :
 *  - mise à jour complète : relit la météo chez Breezy et la batterie, redessine, puis mesure le
 *    processeur à part si une page Système est affichée ;
 *  - redessin : réutilise les dernières données en mémoire (changement de page, minute qui passe).
 * Une seule opération à la fois.
 */
final class Updater {
    private static final String TAG = "Pulse";
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    /** Fil réservé à la mesure du processeur, qui dure environ une seconde. */
    private static final ExecutorService CPU = Executors.newSingleThreadExecutor();
    private static long lastCpuAt = -10_000;

    private static WeatherData lastWeather;
    private static SystemStats lastStats;
    /** Dernière empreinte envoyée à chaque widget : rien n'est redessiné si elle n'a pas changé. */
    private static final Map<Integer, String> lastFp = new HashMap<>();

    private Updater() {}

    /** Mise à jour complète en arrière-plan ; done (facultatif) est appelé à la fin. */
    static void requestAsync(Context ctx, Runnable done) {
        requestAsync(ctx, 0, done);
    }

    /**
     * Météo et batterie tout de suite, puis processeur après cpuDelayMs, seulement si une page Système
     * est affichée. La mesure du processeur a son propre fil : elle ne bloque jamais les onglets.
     */
    static void requestAsync(Context ctx, long cpuDelayMs, Runnable done) {
        final Context app = ctx.getApplicationContext();
        EXEC.execute(() -> {
            boolean cpu = false;
            try {
                refreshData(app);
                drawAll(app);
                cpu = systemVisible(app);
            } catch (Throwable t) {
                Log.e(TAG, "Mise à jour échouée", t);
            }
            if (cpu) measureCpu(app, cpuDelayMs, done);
            else if (done != null) done.run();
        });
    }

    private static void measureCpu(Context app, long delayMs, Runnable done) {
        CPU.execute(() -> {
            CpuProbe.Result r = null;
            CpuProbe.Cores k = null;
            boolean fresh = false;
            try {
                // Plusieurs demandes rapprochées : une seule mesure suffit.
                if (SystemClock.elapsedRealtime() - lastCpuAt > 2000) {
                    if (delayMs > 0) SystemClock.sleep(delayMs);
                    r = CpuProbe.measure(app, Prefs.cpuMethod(app));
                    k = CpuProbe.cores();
                    fresh = true;
                    lastCpuAt = SystemClock.elapsedRealtime();
                }
            } catch (Throwable t) {
                Log.e(TAG, "Mesure du processeur échouée", t);
            }
            final CpuProbe.Result result = r;
            final CpuProbe.Cores cores = k;
            final boolean apply = fresh;
            run(app, done, c -> {
                if (!apply || lastStats == null) return;
                lastStats.setCpu(result, cores);
                drawAll(c);
            });
        });
    }

    /** Vrai si une page Système est affichée quelque part. */
    private static boolean systemVisible(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m.getAppWidgetIds(new ComponentName(c, SystemWidget.class)).length > 0) return true;
        for (int id : m.getAppWidgetIds(new ComponentName(c, PulseWidget.class))) {
            if (Prefs.page(c, id) == Pages.SYSTEM) return true;
        }
        return false;
    }

    /** Batterie et mémoire (instantané), en gardant la dernière mesure du processeur. */
    private static void refreshStats(Context c) {
        SystemStats s = SystemStats.read(c, false);
        s.keepCpu(lastStats);
        History.record(c, s);
        lastStats = s;
    }

    /** Redessine avec les données en mémoire (complète si rien n'est encore en mémoire). */
    static void redrawAsync(Context ctx, Runnable done) {
        run(ctx, done, app -> {
            if (lastStats == null) refreshData(app);
            drawAll(app);
        });
    }

    /** Chaque minute, écran allumé : nouvelle heure, et ce qui a changé ailleurs. */
    static void tickAsync(Context ctx) {
        run(ctx, null, app -> {
            AppWidgetManager m = AppWidgetManager.getInstance(app);
            if (count(app, m, PulseWidget.class, ClockWidget.class, WeatherWidget.class, ForecastWidget.class,
                    SystemWidget.class) == 0) return;
            if (lastStats == null) refreshData(app);
            // Système affiché : la batterie est relue chaque minute, le processeur non.
            else if (systemVisible(app)) refreshStats(app);
            drawAll(app);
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
        if (count(c, m, PulseWidget.class, ClockWidget.class, WeatherWidget.class, ForecastWidget.class) > 0) {
            lastWeather = BreezyClient.read(c);
        }
        refreshStats(c);
    }

    private static int count(Context c, AppWidgetManager m, Class<?>... widgets) {
        int n = 0;
        for (Class<?> w : widgets) n += ids(c, m, w).length;
        return n;
    }

    private static int[] ids(Context c, AppWidgetManager m, Class<?> widget) {
        return m.getAppWidgetIds(new ComponentName(c, widget));
    }

    /** Chaque widget n'est envoyé au lanceur que si son empreinte a changé. */
    private static void drawAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Theme t = Theme.load(c);
        long now = System.currentTimeMillis();
        drawClocks(c, m, t, now);
        String base = t.fingerprint() + "|" + weatherFp(c) + "|" + (now / 3600_000L);
        String sun = Pages.sunSoon(lastWeather, now);
        for (int id : ids(c, m, WeatherWidget.class)) {
            push(m, id, base + "|" + sun, () -> WeatherWidget.build(c, lastWeather, t, now, sun));
        }
        for (int id : ids(c, m, ForecastWidget.class)) {
            push(m, id, base + "|" + sizeFp(m, id),
                    () -> ForecastWidget.build(c, lastWeather, t, now, Pages.widthDp(m, id)));
        }
        String sys = t.fingerprint() + "|" + statsFp();
        for (int id : ids(c, m, SystemWidget.class)) {
            push(m, id, sys + "|" + sizeFp(m, id), () -> SystemWidget.build(c, lastStats, t));
        }
    }

    /** Les widgets qui portent l'heure : le grand widget et l'horloge du set. */
    private static void drawClocks(Context c, AppWidgetManager m, Theme t, long now) {
        boolean imageClock = Prefs.unlockMode(c) && PulseService.running;
        // L'heure dessinée en image change chaque minute ; l'horloge native, elle, se met à jour seule.
        boolean drawnClock = imageClock && !ClockRenderer.isNative(t);
        // Ligne contextuelle : « dans 12 min » seulement si l'en-tête est redessiné chaque minute.
        Headline line = Headline.compute(c, lastWeather, now, imageClock);
        String base = t.fingerprint() + "|" + weatherFp(c) + "|" + imageClock + "|" + Profile.fingerprint(c)
                + "|" + (drawnClock ? now / 60_000L : now / 3600_000L) + "|" + Pages.nextAlarm(c)
                + "|" + line.kind + line.text;
        for (int id : ids(c, m, PulseWidget.class)) {
            int page = Prefs.page(c, id);
            String fp = base + "|" + page + "|" + sizeFp(m, id) + (page == Pages.SYSTEM ? "|" + statsFp() : "");
            push(m, id, fp, () -> PulseWidget.build(c, m, id, lastWeather, lastStats, t, now, imageClock, line));
        }
        for (int id : ids(c, m, ClockWidget.class)) {
            push(m, id, base + "|" + sizeFp(m, id),
                    () -> ClockWidget.build(c, lastWeather, t, now, imageClock, line,
                            Pages.widthDp(m, id), Pages.heightDp(m, id)));
        }
    }

    private static String weatherFp(Context c) {
        WeatherData w = lastWeather;
        return w == null ? "-" : w.state + "/" + w.refreshTime + "/" + w.place + "/" + Indicators.tracked(c);
    }

    private static String statsFp() {
        SystemStats s = lastStats;
        if (s == null) return "-";
        return s.batteryPct + "/" + s.status + "/" + s.plugged + "/" + s.cpuPct + "/" + s.ramPct + "/" + Math.round(s.tempC)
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
