package fr.pulse.widgets;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.util.Log;
import android.widget.RemoteViews;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Point central : lit les données et redessine tous les widgets, une mise à jour à la fois. */
final class Updater {
    private static final String TAG = "Pulse";
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    private Updater() {}

    /** Mise à jour complète en arrière-plan ; done (facultatif) est appelé à la fin. */
    static void requestAsync(Context ctx, Runnable done) {
        final Context app = ctx.getApplicationContext();
        EXEC.execute(() -> {
            try {
                refreshNow(app);
            } catch (Throwable t) {
                Log.e(TAG, "Mise à jour échouée", t);
            } finally {
                if (done != null) done.run();
            }
        });
    }

    /** Note seulement un point de batterie pour la courbe (écran éteint), sans redessiner. */
    static void recordOnly(Context ctx) {
        final Context app = ctx.getApplicationContext();
        EXEC.execute(() -> {
            try {
                History.record(app, SystemStats.read(app, false));
            } catch (Throwable t) {
                Log.e(TAG, "Relevé échoué", t);
            }
        });
    }

    private static void refreshNow(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);

        // Météo d'abord : c'est instantané (lecture locale chez Breezy).
        int[] wx = m.getAppWidgetIds(new ComponentName(c, WeatherWidget.class));
        if (wx.length > 0) {
            WeatherData w = BreezyClient.read(c);
            for (int id : wx) push(m, id, () -> WeatherWidget.build(c, m, id, w));
        }

        // Puis le système : la mesure du CPU prend environ une seconde.
        int[] sys = m.getAppWidgetIds(new ComponentName(c, SystemWidget.class));
        SystemStats s = SystemStats.read(c, sys.length > 0);
        History.record(c, s);
        for (int id : sys) push(m, id, () -> SystemWidget.build(c, m, id, s));
    }

    private interface Builder {
        RemoteViews build();
    }

    private static void push(AppWidgetManager m, int id, Builder b) {
        try {
            m.updateAppWidget(id, b.build());
        } catch (Throwable t) {
            Log.e(TAG, "Widget " + id + " non redessiné", t);
        }
    }
}
