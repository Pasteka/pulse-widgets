package fr.pulse.widgets;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Widget « Météo » seul : conditions actuelles, 5 prochaines heures et 5 jours, d'après Breezy Weather. */
public class WeatherWidget extends AppWidgetProvider {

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

    static RemoteViews build(Context c, AppWidgetManager m, int id, WeatherData w, Theme t, long now) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_weather);
        Pages.background(v, t);
        Pages.weather(c, v, w, t, now);
        Pages.days(c, v, w, t, now, Pages.widthDp(m, id), 5);
        Pages.weatherClicks(c, v, w);
        return v;
    }
}
