package fr.pulse.widgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Widget « System Pulse » seul : batterie, autonomie, CPU, RAM, température. */
public class SystemWidget extends AppWidgetProvider {
    static final String ACTION_REFRESH = "fr.pulse.widgets.action.REFRESH";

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
    public void onReceive(Context c, Intent intent) {
        if (ACTION_REFRESH.equals(intent.getAction())) {
            ServiceControl.ensure(c);
            PendingResult r = goAsync();
            Updater.requestAsync(c, r::finish);
            return;
        }
        super.onReceive(c, intent);
    }

    static RemoteViews build(Context c, SystemStats s, Theme t) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_system);
        Pages.background(v, t);
        v.setInt(R.id.sys_dot, "setColorFilter", t.accent);
        v.setInt(R.id.sys_refresh, "setColorFilter", t.accent);
        v.setTextViewText(R.id.sys_time, s == null ? "" : Fmt.hhmm(s.time));
        v.setTextColor(R.id.sys_time, t.secondary);
        Pages.system(c, v, s, t);

        Intent refresh = new Intent(c, SystemWidget.class).setAction(ACTION_REFRESH);
        v.setOnClickPendingIntent(R.id.sys_refresh, PendingIntent.getBroadcast(c, 0, refresh,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }
}
