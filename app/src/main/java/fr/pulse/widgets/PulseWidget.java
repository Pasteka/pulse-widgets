package fr.pulse.widgets;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Widget « Pulse » : en-tête fixe (horloge, date, alarme) + pages Météo / Prévisions / Système au toucher. */
public class PulseWidget extends AppWidgetProvider {
    static final String ACTION_PAGE = "fr.pulse.widgets.action.PAGE";
    static final String EXTRA_PAGE = "page";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        ServiceControl.ensure(c);
        PendingResult r = goAsync();
        Updater.requestAsync(c, r::finish);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        PendingResult r = goAsync();
        Updater.redrawAsync(c, r::finish);
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) Prefs.get(c).edit().remove("page_" + id).apply();
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (ACTION_PAGE.equals(intent.getAction())) {
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            int page = intent.getIntExtra(EXTRA_PAGE, Pages.WEATHER);
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) Prefs.setPage(c, id, page);
            PendingResult r = goAsync();
            // Changement de page immédiat avec les données en mémoire ;
            // sur « Système », une mesure fraîche suit, sans bloquer les onglets.
            if (page == Pages.SYSTEM) {
                Updater.redrawAsync(c, null);
                Updater.requestAsync(c, 500, r::finish);
            } else {
                Updater.redrawAsync(c, r::finish);
            }
            return;
        }
        super.onReceive(c, intent);
    }

    static RemoteViews build(Context c, AppWidgetManager m, int id, WeatherData w, SystemStats s, Theme t,
                             long now, boolean imageClock, Headline line) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_pulse);
        Pages.background(v, t);
        Pages.header(c, v, t, w, now, imageClock, line, Pages.widthDp(m, id));
        int page = Prefs.page(c, id);
        Pages.tabs(c, v, t, id, page);
        Pages.profile(c, v, t, 40);
        if (w != null && w.state == WeatherData.OK) {
            // L'onglet Météo prend l'icône du temps qu'il fait.
            v.setImageViewResource(R.id.tab0_icon, Pages.icon(w.at(now).code, Pages.isDaylight(w, now)));
        }
        // Seule la page affichée est remplie : les deux autres sont masquées.
        switch (page) {
            case Pages.DAYS:
                Pages.days(c, v, w, t, now, Pages.widthDp(m, id), 6);
                break;
            case Pages.SYSTEM:
                Pages.system(c, v, s, t);
                break;
            default:
                Pages.weather(c, v, w, t, now);
                break;
        }
        Pages.weatherClicks(c, v, w);
        Pages.systemClick(c, v);
        return v;
    }
}
