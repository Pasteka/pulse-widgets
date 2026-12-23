package fr.pulse.widgets;

import android.content.Context;
import android.widget.RemoteViews;

/** Set, widget « Horloge » : heure, photo de profil, date et alarme ; vigilance ou pluie s'il y a lieu. */
public class ClockWidget extends SetWidget {

    static RemoteViews build(Context c, WeatherData w, Theme t, long now, boolean imageClock, Headline line,
                             int widthDp) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_clock);
        Pages.clockHeader(c, v, t, w, now, imageClock, line, widthDp);
        Pages.profile(c, v, t, 52);
        return v;
    }
}
