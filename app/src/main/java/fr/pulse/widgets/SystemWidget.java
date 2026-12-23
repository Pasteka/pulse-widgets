package fr.pulse.widgets;

import android.content.Context;
import android.widget.RemoteViews;

/** Set, widget « Système » : batterie, autonomie, processeur, mémoire, température. */
public class SystemWidget extends SetWidget {

    static RemoteViews build(Context c, SystemStats s, Theme t) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_system);
        Pages.background(v, t);
        Pages.system(c, v, s, t);
        Pages.systemClick(c, v);
        return v;
    }
}
