package fr.pulse.widgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Widget « System Pulse » : batterie, CPU, RAM, température, puissance. */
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
        Updater.requestAsync(c, r::finish);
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

    static RemoteViews build(Context c, AppWidgetManager m, int id, SystemStats s) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_system);

        v.setTextViewText(R.id.sys_time, Fmt.hhmm(s.time));
        v.setTextViewText(R.id.sys_pct, s.batteryPct >= 0 ? s.batteryPct + "%" : "—");
        v.setTextViewText(R.id.sys_status, s.statusText());
        String detail = s.voltageMv > 0 ? Fmt.two(s.voltageMv / 1000.0) + " V" : "";
        if (!Float.isNaN(s.powerW)) detail = Fmt.one(s.powerW) + " W · " + detail;
        v.setTextViewText(R.id.sys_detail, detail);
        v.setProgressBar(R.id.sys_bar, 100, Math.max(0, s.batteryPct), false);

        v.setTextViewText(R.id.cpu_val, s.cpuPct >= 0 ? s.cpuPct + "%" : "—");
        v.setProgressBar(R.id.cpu_bar, 100, Math.max(0, s.cpuPct), false);

        v.setTextViewText(R.id.ram_val, s.ramPct >= 0 ? s.ramPct + "%" : "—");
        v.setProgressBar(R.id.ram_bar, 100, Math.max(0, s.ramPct), false);

        boolean hasTemp = !Float.isNaN(s.tempC);
        v.setTextViewText(R.id.temp_val, hasTemp ? Fmt.one(s.tempC) + "°C" : "—");
        v.setProgressBar(R.id.temp_bar, 100, hasTemp ? scale(s.tempC, 20, 50) : 0, false);

        boolean hasPower = !Float.isNaN(s.powerW);
        v.setTextViewText(R.id.power_val, hasPower ? Fmt.one(s.powerW) + " W" : "—");
        v.setProgressBar(R.id.power_bar, 100, hasPower ? scale(s.powerW, 0, 8) : 0, false);

        Bitmap spark = Charts.sparkline(c, History.load(c), s.time, 104, 48);
        v.setImageViewBitmap(R.id.sys_spark, spark);

        Intent refresh = new Intent(c, SystemWidget.class).setAction(ACTION_REFRESH);
        v.setOnClickPendingIntent(R.id.sys_refresh, PendingIntent.getBroadcast(c, 0, refresh,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.sys_root, PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }

    private static int scale(double value, double min, double max) {
        return (int) Math.round(Math.max(0, Math.min(100, (value - min) / (max - min) * 100)));
    }
}
