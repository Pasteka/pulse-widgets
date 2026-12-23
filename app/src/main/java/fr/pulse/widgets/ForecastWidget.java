package fr.pulse.widgets;

import android.content.Context;
import android.widget.RemoteViews;

/** Set, widget « Prévisions » : 6 jours, d'après Breezy Weather. */
public class ForecastWidget extends SetWidget {

    static RemoteViews build(Context c, WeatherData w, Theme t, long now, int widthDp) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_forecast);
        Pages.background(v, t);
        Pages.days(c, v, w, t, now, widthDp, 6);
        v.setOnClickPendingIntent(R.id.root, Pages.openBreezy(c, w));
        return v;
    }
}
