package fr.pulse.widgets;

import android.content.Context;
import android.widget.RemoteViews;

/** Set, widget « Météo » : conditions actuelles, indicateurs et 5 prochaines heures, d'après Breezy Weather. */
public class WeatherWidget extends SetWidget {

    /** sun : lever ou coucher du soleil tout proche, affiché à la place du ciel ; null sinon. */
    static RemoteViews build(Context c, WeatherData w, Theme t, long now, String sun) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_weather);
        Pages.background(v, t);
        Pages.weather(c, v, w, t, now);
        if (sun != null) {
            v.setTextViewText(R.id.wx_text, sun);
            v.setTextColor(R.id.wx_text, t.accent);
        }
        v.setOnClickPendingIntent(R.id.root, Pages.openBreezy(c, w));
        return v;
    }
}
