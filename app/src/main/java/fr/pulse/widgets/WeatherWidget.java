package fr.pulse.widgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

/** Widget « Météo » : horloge, conditions actuelles, 12 h et 5 jours, d'après Breezy Weather. */
public class WeatherWidget extends AppWidgetProvider {
    private static final int[] DAY_NAME = {R.id.day0_name, R.id.day1_name, R.id.day2_name, R.id.day3_name, R.id.day4_name};
    private static final int[] DAY_ICON = {R.id.day0_icon, R.id.day1_icon, R.id.day2_icon, R.id.day3_icon, R.id.day4_icon};
    private static final int[] DAY_TEMP = {R.id.day0_temp, R.id.day1_temp, R.id.day2_temp, R.id.day3_temp, R.id.day4_temp};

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

    static RemoteViews build(Context c, AppWidgetManager m, int id, WeatherData w) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_weather);
        long now = System.currentTimeMillis();
        int widthDp = widthDp(m, id);

        // L'horloge (TextClock) est tenue à jour par le système lui-même.
        v.setTextViewText(R.id.wx_date, Fmt.dateLong(now, w.tz));

        boolean daylight = true;
        if (!Double.isNaN(w.lat) && !Double.isNaN(w.lon)) {
            long[] sun = Sun.times(w.lat, w.lon, w.tz, now);
            String label;
            if (sun[0] > 0 && now < sun[0]) {
                label = "Lever " + Fmt.hhmm(sun[0], w.tz);
                daylight = false;
            } else if (sun[1] > 0 && now < sun[1]) {
                label = "Coucher " + Fmt.hhmm(sun[1], w.tz);
            } else {
                long[] next = Sun.times(w.lat, w.lon, w.tz, now + 86_400_000L);
                label = next[0] > 0 ? "Lever " + Fmt.hhmm(next[0], w.tz) : "";
                daylight = false;
            }
            v.setTextViewText(R.id.wx_sun, label);
            v.setImageViewBitmap(R.id.wx_dayline, Charts.dayLine(c, Math.max(120, widthDp - 40), now, sun[0], sun[1], w.tz));
        } else {
            v.setTextViewText(R.id.wx_sun, "");
        }

        // Toucher le widget ouvre Breezy Weather (ou Pulse s'il y a un souci à régler).
        Intent open = c.getPackageManager().getLaunchIntentForPackage(BreezyClient.PKG);
        if (open == null || w.state != WeatherData.OK) open = new Intent(c, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.wx_root, PendingIntent.getActivity(c, 2, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));

        if (w.state != WeatherData.OK) {
            v.setTextViewText(R.id.wx_place, w.problem());
            v.setTextViewText(R.id.wx_temp, "—");
            v.setTextViewText(R.id.wx_feels, "Breezy Weather");
            v.setTextViewText(R.id.wx_wind, "");
            v.setViewVisibility(R.id.wx_days, View.GONE);
            v.setViewVisibility(R.id.wx_divider, View.GONE);
            return v;
        }
        v.setViewVisibility(R.id.wx_days, View.VISIBLE);
        v.setViewVisibility(R.id.wx_divider, View.VISIBLE);

        v.setImageViewResource(R.id.wx_icon, icon(w.code, daylight));
        v.setTextViewText(R.id.wx_temp, Fmt.deg(w.temp));
        v.setTextViewText(R.id.wx_feels, "Ressenti " + Fmt.deg(Double.isNaN(w.feels) ? w.temp : w.feels));

        SpannableStringBuilder place = new SpannableStringBuilder(w.place);
        if (w.text != null && !w.text.isEmpty()) {
            int start = place.length();
            place.append(w.place.isEmpty() ? "" : " · ").append(w.text);
            place.setSpan(new ForegroundColorSpan(Charts.LABEL), start, place.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        v.setTextViewText(R.id.wx_place, place);

        StringBuilder wind = new StringBuilder();
        if (!Double.isNaN(w.windSpeed)) wind.append("Vent ").append(Math.round(w.windSpeed)).append(' ').append(Fmt.speedUnit(w.windUnit));
        if (!Double.isNaN(w.humidity)) {
            if (wind.length() > 0) wind.append(" · ");
            wind.append(Math.round(w.humidity)).append(" %");
        }
        v.setTextViewText(R.id.wx_wind, wind.toString());

        int chartW = Math.max(120, widthDp - 40 - 150);
        v.setImageViewBitmap(R.id.wx_chart, Charts.hourly(c, w.hours, w.tz, chartW, 96));

        for (int i = 0; i < DAY_NAME.length; i++) {
            if (i >= w.days.size()) {
                v.setViewVisibility(DAY_NAME[i], View.INVISIBLE);
                v.setViewVisibility(DAY_ICON[i], View.INVISIBLE);
                v.setViewVisibility(DAY_TEMP[i], View.INVISIBLE);
                continue;
            }
            WeatherData.Day d = w.days.get(i);
            v.setViewVisibility(DAY_NAME[i], View.VISIBLE);
            v.setViewVisibility(DAY_ICON[i], View.VISIBLE);
            v.setViewVisibility(DAY_TEMP[i], View.VISIBLE);
            v.setTextViewText(DAY_NAME[i], Fmt.dayShort(d.t, w.tz));
            v.setImageViewResource(DAY_ICON[i], icon(d.code, true));
            SpannableStringBuilder t = new SpannableStringBuilder(Fmt.deg(d.max)).append("  ");
            int start = t.length();
            t.append(Fmt.deg(d.min));
            t.setSpan(new ForegroundColorSpan(Charts.LABEL), start, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            v.setTextViewText(DAY_TEMP[i], t);
        }
        return v;
    }

    static int widthDp(AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        int w = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        return w > 0 ? w : 340;
    }

    static int icon(String code, boolean day) {
        if (code == null) return R.drawable.ic_wx_cloudy;
        switch (code) {
            case "clear":
                return day ? R.drawable.ic_wx_clear_day : R.drawable.ic_wx_clear_night;
            case "partly_cloudy":
                return day ? R.drawable.ic_wx_partly_day : R.drawable.ic_wx_partly_night;
            case "rain":
                return R.drawable.ic_wx_rain;
            case "snow":
                return R.drawable.ic_wx_snow;
            case "sleet":
            case "hail":
                return R.drawable.ic_wx_sleet;
            case "thunder":
            case "thunderstorm":
                return R.drawable.ic_wx_thunder;
            case "fog":
            case "haze":
                return R.drawable.ic_wx_fog;
            case "wind":
                return R.drawable.ic_wx_wind;
            default:
                return R.drawable.ic_wx_cloudy;
        }
    }
}
