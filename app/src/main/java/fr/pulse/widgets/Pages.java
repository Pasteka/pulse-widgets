package fr.pulse.widgets;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

/** Remplit les morceaux communs aux widgets : en-tête, onglets, pages Météo / Prévisions / Système. */
final class Pages {
    static final int WEATHER = 0;
    static final int DAYS = 1;
    static final int SYSTEM = 2;

    private static final int[] TABS = {R.id.tab0, R.id.tab1, R.id.tab2};
    private static final int[] TAB_ICONS = {R.id.tab0_icon, R.id.tab1_icon, R.id.tab2_icon};
    private static final int[] TAB_LABELS = {R.id.tab0_label, R.id.tab1_label, R.id.tab2_label};
    private static final String[] TAB_NAMES = {"Météo", "Prévisions", "Système"};
    private static final int[] PAGES = {R.id.page_weather, R.id.page_days, R.id.page_system};

    private static final int[] H_TIME = {R.id.h0_time, R.id.h1_time, R.id.h2_time, R.id.h3_time, R.id.h4_time};
    private static final int[] H_ICON = {R.id.h0_icon, R.id.h1_icon, R.id.h2_icon, R.id.h3_icon, R.id.h4_icon};
    private static final int[] H_TEMP = {R.id.h0_temp, R.id.h1_temp, R.id.h2_temp, R.id.h3_temp, R.id.h4_temp};

    private static final int[] I_ROW = {R.id.wx_wind_row, R.id.wx_hum_row, R.id.wx_uv_row, R.id.wx_pollen_row};
    private static final int[] I_ICON = {R.id.wx_wind_icon, R.id.wx_hum_icon, R.id.wx_uv_icon, R.id.wx_pollen_icon};
    private static final int[] I_TEXT = {R.id.wx_wind, R.id.wx_hum, R.id.wx_uv, R.id.wx_pollen};
    private static final int[] I_GAP = {R.id.wx_gap1, R.id.wx_gap2, R.id.wx_gap3};

    private static final int[] F_NAME = {R.id.f0_name, R.id.f1_name, R.id.f2_name, R.id.f3_name, R.id.f4_name,
        R.id.f5_name};
    private static final int[] F_ICON = {R.id.f0_icon, R.id.f1_icon, R.id.f2_icon, R.id.f3_icon, R.id.f4_icon,
        R.id.f5_icon};
    private static final int[] F_POP = {R.id.f0_pop, R.id.f1_pop, R.id.f2_pop, R.id.f3_pop, R.id.f4_pop,
        R.id.f5_pop};
    private static final int[] F_MIN = {R.id.f0_min, R.id.f1_min, R.id.f2_min, R.id.f3_min, R.id.f4_min,
        R.id.f5_min};
    private static final int[] F_BAR = {R.id.f0_bar, R.id.f1_bar, R.id.f2_bar, R.id.f3_bar, R.id.f4_bar,
        R.id.f5_bar};
    private static final int[] F_MAX = {R.id.f0_max, R.id.f1_max, R.id.f2_max, R.id.f3_max, R.id.f4_max,
        R.id.f5_max};

    private static final int[] FX = {R.id.fx_rain, R.id.fx_snow, R.id.fx_sun};

    private Pages() {}

    static void background(RemoteViews v, Theme t) {
        v.setInt(R.id.root, "setBackgroundResource", t.background);
    }

    /** Largeur du widget en dp (portrait). */
    static int widthDp(AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        int w = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        return w > 0 ? w : 340;
    }

    /** Hauteur du widget en dp (portrait). */
    static int heightDp(AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        int h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        return h > 0 ? h : 120;
    }

    // ---------- En-tête : horloge, date, alarme, soleil ----------

    /** En-tête du grand widget : l'horloge à gauche, trois lignes à droite. */
    static void header(Context c, RemoteViews v, Theme t, WeatherData w, long now, boolean imageClock,
                       Headline line, int widthDp) {
        // Un peu moins haute si le widget est étroit, pour garder 108 dp à la date.
        float widest = (widthDp - 158) * c.getResources().getDisplayMetrics().density / 3.2f;
        int clockWidth = clock(c, v, t, now, imageClock,
                Math.max(1, Math.min(ClockRenderer.headerHeight(c), widest)), ClockRenderer.headerBelow(c));
        v.setTextViewText(R.id.hdr_date, Fmt.dateMedium(now));
        v.setTextColor(R.id.hdr_date, t.accent);
        long next = nextAlarm(c);
        alarm(v, t, next == 0 ? null : Fmt.alarm(next, now));
        context(c, v, t, w, line, clockWidth == 0 ? 0 : room(c, widthDp, clockWidth));
    }

    /** Widget Horloge : la date et l'alarme tiennent dans la largeur de l'heure, juste en dessous. */
    static void clockHeader(Context c, RemoteViews v, Theme t, WeatherData w, long now, boolean imageClock,
                            Headline line, int widthDp, int heightDp) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float d = dm.density;
        boolean photo = Profile.shown(c);
        ClockSize z = t.clockSize == ClockSize.NORMAL
                ? ClockSize.normal(widthDp, ClockRenderer.headerHeight(c) / d)
                : ClockSize.fill(widthDp, heightDp, photo, c.getResources().getConfiguration().fontScale,
                        t.clockSize == ClockSize.MEDIUM ? 20 : 0);
        int side = Math.round(z.side * d), edge = Math.round(4 * d);
        v.setViewPadding(R.id.root, side, edge, side, edge);

        int clockWidth = clock(c, v, t, now, imageClock, z.digits * d, 0);
        if (clockWidth == 0) {
            // Horloge du système : même hauteur de chiffres, à peu près.
            v.setTextViewTextSize(R.id.clock_h, TypedValue.COMPLEX_UNIT_DIP, z.digits * 1.1f);
            v.setTextViewTextSize(R.id.clock_m, TypedValue.COMPLEX_UNIT_DIP, z.digits * 1.1f);
        }

        long next = nextAlarm(c);
        String alarm = next == 0 ? null : Fmt.alarm(next, now);
        float icon = 15 * z.textSp / 13;
        UnderClock u = UnderClock.fit(clockWidth - d, d, icon, Fmt.dateMedium(now), Fmt.dateBrief(now), alarm,
                ClockRenderer.system(dm, z.textSp, Typeface.DEFAULT_BOLD)::measureText,
                ClockRenderer.system(dm, z.textSp, Typeface.DEFAULT)::measureText);
        v.setTextViewText(R.id.hdr_date, u.date);
        v.setContentDescription(R.id.hdr_date, Fmt.dateMedium(now));
        v.setTextColor(R.id.hdr_date, t.accent);
        v.setTextViewTextSize(R.id.hdr_date, TypedValue.COMPLEX_UNIT_SP, z.textSp);
        v.setTextViewTextSize(R.id.hdr_alarm, TypedValue.COMPLEX_UNIT_SP, z.textSp);
        v.setViewLayoutWidth(R.id.hdr_alarm_icon, icon, TypedValue.COMPLEX_UNIT_DIP);
        v.setViewLayoutHeight(R.id.hdr_alarm_icon, icon, TypedValue.COMPLEX_UNIT_DIP);
        alarm(v, t, alarm);
        // Horloge du système (style H ou mode sans service) : largeur inconnue, les textes se suivent.
        if (clockWidth > 0) v.setViewLayoutWidth(R.id.clk_under, u.width, TypedValue.COMPLEX_UNIT_PX);

        boolean show = line.kind != Headline.SUN && !line.text.isEmpty();
        if (show) {
            float left = clockWidth > 0 ? u.width : z.digits * 3 * d;
            context(c, v, t, w, line, Math.max(1, (widthDp - 2 * z.side - 6 - 2) * d - left));
        }
        v.setViewVisibility(R.id.hdr_ctx, show ? View.VISIBLE : View.GONE);

        // La photo : aussi haute que l'heure, avec 8 dp de zone tactile en plus à gauche.
        profile(c, v, t, z.photo);
        if (photo) {
            v.setViewLayoutWidth(R.id.profile, z.photo + 8, TypedValue.COMPLEX_UNIT_DIP);
            v.setViewLayoutHeight(R.id.profile, z.photo + 2, TypedValue.COMPLEX_UNIT_DIP);
        }
    }

    /** Dessine l'heure (height : hauteur des chiffres en pixels) ; renvoie la largeur de l'image, ou 0 si l'horloge est tenue par le système. */
    private static int clock(Context c, RemoteViews v, Theme t, long now, boolean imageClock, float height,
                             float below) {
        int width = 0;
        if (imageClock && !ClockRenderer.isNative(t)) {
            Bitmap clock = ClockRenderer.render(c, t, now, height, below);
            v.setImageViewBitmap(R.id.clock_img, clock);
            width = clock.getWidth();
            v.setViewVisibility(R.id.clock_img, View.VISIBLE);
            v.setViewVisibility(R.id.clock_native, View.GONE);
            v.setContentDescription(R.id.clock_img, Fmt.hhmm(now));
        } else {
            v.setViewVisibility(R.id.clock_img, View.GONE);
            v.setViewVisibility(R.id.clock_native, View.VISIBLE);
            v.setTextColor(R.id.clock_m, t.minutesAccent ? t.accent : Theme.PRIMARY);
        }
        Intent alarms = new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.clock_box, PendingIntent.getActivity(c, 20, alarms, PendingIntent.FLAG_IMMUTABLE));
        return width;
    }

    /** Prochaine alarme ; text null : aucune. */
    private static void alarm(RemoteViews v, Theme t, String text) {
        v.setViewVisibility(R.id.hdr_alarm_row, text == null ? View.GONE : View.VISIBLE);
        if (text == null) return;
        v.setTextViewText(R.id.hdr_alarm, text);
        v.setTextColor(R.id.hdr_alarm, t.secondary);
        v.setInt(R.id.hdr_alarm_icon, "setColorFilter", t.secondary);
    }

    /** Vigilance, pluie ou soleil. room : place en pixels (0 : inconnue). Un toucher ouvre Breezy Weather. */
    private static void context(Context c, RemoteViews v, Theme t, WeatherData w, Headline line, float room) {
        v.setViewVisibility(R.id.hdr_ctx, line.text.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.hdr_sun, room <= 0 ? line.text : line.fit(c, room));
        if (line.kind != Headline.SUN) v.setContentDescription(R.id.hdr_sun, line.text);
        int color = line.color(t);
        v.setTextColor(R.id.hdr_sun, color);
        if (line.icon() != 0) {
            v.setViewVisibility(R.id.hdr_ctx_icon, View.VISIBLE);
            v.setImageViewResource(R.id.hdr_ctx_icon, line.icon());
            v.setInt(R.id.hdr_ctx_icon, "setColorFilter", color);
        } else {
            v.setViewVisibility(R.id.hdr_ctx_icon, View.GONE);
        }
        v.setOnClickPendingIntent(R.id.hdr_ctx, openBreezy(c, w));
    }

    /** Place à droite de l'horloge, en pixels : bords du widget (2 x 20 dp), marge de 10 dp, 2 dp de sécurité. */
    private static float room(Context c, int widthDp, int clockWidth) {
        return (widthDp - 52) * c.getResources().getDisplayMetrics().density - clockWidth;
    }

    /** Prochaine alarme (pour l'empreinte : le widget change si elle change). */
    static long nextAlarm(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        AlarmManager.AlarmClockInfo next = am == null ? null : am.getNextAlarmClock();
        return next == null ? 0 : next.getTriggerTime();
    }

    static String sunLabel(WeatherData w, long now) {
        if (w == null || Double.isNaN(w.lat) || Double.isNaN(w.lon)) return "";
        long[] sun = Sun.times(w.lat, w.lon, w.tz, now);
        if (sun[0] > 0 && now < sun[0]) return "Lever " + Fmt.hhmm(sun[0], w.tz);
        if (sun[1] > 0 && now < sun[1]) return "Coucher " + Fmt.hhmm(sun[1], w.tz);
        long[] next = Sun.times(w.lat, w.lon, w.tz, now + 86_400_000L);
        return next[0] > 0 ? "Lever " + Fmt.hhmm(next[0], w.tz) : "";
    }

    /** « Coucher 16:56 » dans l'heure qui précède (ou « Lever 08:41 »), sinon null. Widget Météo du set. */
    static String sunSoon(WeatherData w, long now) {
        if (w == null || w.state != WeatherData.OK || w.stale(now)) return null;
        if (Double.isNaN(w.lat) || Double.isNaN(w.lon)) return null;
        for (long s : Sun.times(w.lat, w.lon, w.tz, now)) {
            if (s > now && s - now <= 3600_000L) return sunLabel(w, now);
        }
        return null;
    }

    static boolean isDaylight(WeatherData w, long now) {
        if (w == null || Double.isNaN(w.lat) || Double.isNaN(w.lon)) return true;
        long[] sun = Sun.times(w.lat, w.lon, w.tz, now);
        return sun[0] > 0 && sun[1] > 0 && now >= sun[0] && now < sun[1];
    }

    // ---------- Bouton de changement de profil ----------

    /** sizeDp : diamètre de la photo. */
    static void profile(Context c, RemoteViews v, Theme t, float sizeDp) {
        boolean on = Profile.shown(c);
        v.setViewVisibility(R.id.profile, on ? View.VISIBLE : View.GONE);
        if (!on) return;
        v.setImageViewBitmap(R.id.profile, Profile.icon(c, t, sizeDp));
        Intent open = new Intent(c, ProfileActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        v.setOnClickPendingIntent(R.id.profile, PendingIntent.getActivity(c, 23, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }

    // ---------- Onglets ----------

    static void tabs(Context c, RemoteViews v, Theme t, int widgetId, int page) {
        for (int i = 0; i < TABS.length; i++) {
            boolean on = i == page;
            v.setInt(TABS[i], "setBackgroundResource", on ? R.drawable.tab_on : R.drawable.tab_off);
            v.setInt(TAB_ICONS[i], "setColorFilter", on ? t.accent : t.secondary);
            v.setViewVisibility(TAB_LABELS[i], on ? View.VISIBLE : View.GONE);
            v.setContentDescription(TABS[i], TAB_NAMES[i]);
            Intent intent = new Intent(c, PulseWidget.class)
                    .setAction(PulseWidget.ACTION_PAGE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    .putExtra(PulseWidget.EXTRA_PAGE, i)
                    .setData(Uri.parse("pulse://page/" + widgetId + "/" + i));
            v.setOnClickPendingIntent(TABS[i], PendingIntent.getBroadcast(c, widgetId * 10 + i, intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            v.setViewVisibility(PAGES[i], on ? View.VISIBLE : View.GONE);
        }
    }

    /** Ouvre Breezy Weather (ou Pulse s'il y a un souci à régler). */
    static PendingIntent openBreezy(Context c, WeatherData w) {
        Intent breezy = c.getPackageManager().getLaunchIntentForPackage(BreezyClient.PKG);
        if (breezy == null || w == null || w.state != WeatherData.OK) breezy = new Intent(c, MainActivity.class);
        breezy.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 21, breezy, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Toucher la météo ouvre Breezy Weather. */
    static void weatherClicks(Context c, RemoteViews v, WeatherData w) {
        PendingIntent open = openBreezy(c, w);
        v.setOnClickPendingIntent(R.id.page_weather, open);
        v.setOnClickPendingIntent(R.id.page_days, open);
    }

    /** Toucher le système ouvre Pulse. */
    static void systemClick(Context c, RemoteViews v) {
        Intent app = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.page_system, PendingIntent.getActivity(c, 22, app,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }

    // ---------- Page Météo ----------

    static void weather(Context c, RemoteViews v, WeatherData w, Theme t, long now) {
        for (int fx : FX) v.setViewVisibility(fx, View.GONE);
        v.setViewVisibility(R.id.wx_icon, View.VISIBLE);
        v.setInt(R.id.wx_icon, "setColorFilter", t.accent);
        v.setTextColor(R.id.wx_feels, t.accent);
        v.setTextColor(R.id.wx_minmax, t.secondary);
        v.setTextColor(R.id.wx_text, t.secondary);

        if (w == null || w.state != WeatherData.OK) {
            v.setTextViewText(R.id.wx_temp, "—");
            v.setTextViewText(R.id.wx_feels, "");
            v.setTextViewText(R.id.wx_minmax, "");
            v.setTextViewText(R.id.wx_place, "");
            v.setTextViewText(R.id.wx_text, "");
            // Le message prend toute la largeur, à la place des indicateurs : il n'est jamais coupé.
            v.setViewVisibility(R.id.wx_strip, View.GONE);
            v.setViewVisibility(R.id.wx_problem, View.VISIBLE);
            v.setTextViewText(R.id.wx_problem, w == null ? "Lecture de la météo…" : w.problem());
            for (int i = 0; i < H_TIME.length; i++) hideHour(v, i);
            return;
        }
        v.setViewVisibility(R.id.wx_problem, View.GONE);
        v.setViewVisibility(R.id.wx_strip, View.VISIBLE);

        WeatherData.Now n = w.at(now);
        boolean day = isDaylight(w, now);
        v.setImageViewResource(R.id.wx_icon, icon(n.code, day));
        if (t.animations) {
            int fx = fxFor(n.code, day);
            if (fx != 0) {
                v.setViewVisibility(fx, View.VISIBLE);
                v.setViewVisibility(R.id.wx_icon, View.INVISIBLE);
            }
        }
        v.setTextViewText(R.id.wx_temp, Fmt.deg(n.temp));
        v.setTextViewText(R.id.wx_feels, "Ressenti " + Fmt.deg(n.feels));
        WeatherData.Day today = w.day(now);
        v.setTextViewText(R.id.wx_minmax, today == null ? "" : "↓ " + Fmt.deg(today.min) + "  ↑ " + Fmt.deg(today.max));
        v.setTextViewText(R.id.wx_place, w.place);
        v.setTextViewText(R.id.wx_text, n.text == null ? "" : n.text);

        // Ligne d'indicateurs : neutre, en couleur seulement pour alerter.
        Indicators.Item[] items = {
            Indicators.wind(w, n, now), Indicators.humidity(n), Indicators.uv(w, now),
            Indicators.pollen(w, now, Indicators.tracked(c))
        };
        boolean before = false;
        for (int i = 0; i < items.length; i++) {
            // Un indicateur que la source ne fournit pas disparaît, avec son intervalle.
            if (i > 0) v.setViewVisibility(I_GAP[i - 1], before && items[i] != null ? View.VISIBLE : View.GONE);
            indicator(v, t, i, items[i]);
            before |= items[i] != null;
        }

        // 5 prochaines heures pleines.
        int col = 0;
        for (WeatherData.Hour h : w.hours) {
            if (col >= H_TIME.length) break;
            if (h.t <= now) continue;
            v.setViewVisibility(H_TIME[col], View.VISIBLE);
            v.setViewVisibility(H_ICON[col], View.VISIBLE);
            v.setViewVisibility(H_TEMP[col], View.VISIBLE);
            v.setTextViewText(H_TIME[col], Fmt.hourShort(h.t, w.tz));
            v.setTextColor(H_TIME[col], t.secondary);
            v.setImageViewResource(H_ICON[col], icon(h.code, h.day));
            v.setInt(H_ICON[col], "setColorFilter", t.accent);
            v.setTextViewText(H_TEMP[col], Fmt.deg(h.temp));
            col++;
        }
        for (; col < H_TIME.length; col++) hideHour(v, col);
    }

    private static void indicator(RemoteViews v, Theme t, int i, Indicators.Item item) {
        v.setViewVisibility(I_ROW[i], item == null ? View.GONE : View.VISIBLE);
        if (item == null) return;
        int color = t.levelColor(item.level);
        v.setTextViewText(I_TEXT[i], item.text);
        v.setTextColor(I_TEXT[i], color);
        v.setInt(I_ICON[i], "setColorFilter", color);
    }

    /** Animation correspondant au temps qu'il fait, ou 0. */
    private static int fxFor(String code, boolean day) {
        if (code == null) return 0;
        switch (code) {
            case "rain":
                return R.id.fx_rain;
            case "snow":
                return R.id.fx_snow;
            case "clear":
                return day ? R.id.fx_sun : 0;
            default:
                return 0;
        }
    }

    private static void hideHour(RemoteViews v, int i) {
        v.setViewVisibility(H_TIME[i], View.INVISIBLE);
        v.setViewVisibility(H_ICON[i], View.INVISIBLE);
        v.setViewVisibility(H_TEMP[i], View.INVISIBLE);
    }

    // ---------- Page Prévisions ----------

    /** rows : nombre de jours affichés. */
    static void days(Context c, RemoteViews v, WeatherData w, Theme t, long now, int widthDp, int rows) {
        int n = (w == null || w.state != WeatherData.OK) ? 0 : Math.min(rows, w.days.size());
        v.setViewVisibility(R.id.f5_row, n > 5 ? View.VISIBLE : View.GONE);
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            WeatherData.Day d = w.days.get(i);
            if (!Double.isNaN(d.min)) lo = Math.min(lo, d.min);
            if (!Double.isNaN(d.max)) hi = Math.max(hi, d.max);
        }
        long today = w == null ? 0 : Sun.dayStart(now, w.tz);
        // Largeur de la jauge : largeur du widget moins les marges et les colonnes fixes.
        int barDp = Math.max(40, widthDp - 40 - 46 - 20 - 44 - 34 - 32 - 18);
        for (int i = 0; i < F_NAME.length; i++) {
            int vis = i < n ? View.VISIBLE : View.INVISIBLE;
            v.setViewVisibility(F_NAME[i], vis);
            v.setViewVisibility(F_ICON[i], vis);
            v.setViewVisibility(F_POP[i], vis);
            v.setViewVisibility(F_MIN[i], vis);
            v.setViewVisibility(F_BAR[i], vis);
            v.setViewVisibility(F_MAX[i], vis);
            if (i >= n) continue;
            WeatherData.Day d = w.days.get(i);
            boolean isToday = Math.abs(d.t - today) < 3 * 3600_000L;
            v.setTextViewText(F_NAME[i], isToday ? "AUJ." : Fmt.dayShort(d.t, w.tz));
            v.setTextColor(F_NAME[i], t.accent);
            v.setImageViewResource(F_ICON[i], icon(d.code, true));
            v.setInt(F_ICON[i], "setColorFilter", t.accent);
            boolean rain = !Double.isNaN(d.pop) && d.pop >= 10;
            v.setTextViewText(F_POP[i], rain ? Math.round(d.pop) + " %" : "");
            v.setTextColor(F_POP[i], rain && d.pop >= 50 ? t.accent : t.secondary);
            v.setTextViewText(F_MIN[i], Fmt.deg(d.min));
            v.setTextColor(F_MIN[i], t.secondary);
            v.setTextViewText(F_MAX[i], Fmt.deg(d.max));
            v.setImageViewBitmap(F_BAR[i], Charts.rangeBar(c, d.min, d.max, lo, hi,
                    isToday ? w.at(now).temp : Double.NaN, barDp, 6, t.accent));
        }
    }

    // ---------- Page Système ----------

    static void system(Context c, RemoteViews v, SystemStats s, Theme t) {
        ColorStateList accent = ColorStateList.valueOf(t.accent);
        v.setTextColor(R.id.cpu_label, t.secondary);
        v.setTextColor(R.id.ram_label, t.secondary);
        v.setTextColor(R.id.temp_label, t.secondary);
        if (s == null) {
            v.setViewVisibility(R.id.sys_charge, View.GONE);
            v.setTextViewText(R.id.sys_pct, "—");
            v.setTextViewText(R.id.sys_status, "Lecture…");
            v.setTextViewText(R.id.sys_autonomy, "");
            return;
        }
        v.setTextViewText(R.id.sys_pct, s.batteryPct >= 0 ? s.batteryPct + "%" : "—");
        String status = s.statusText();
        if (!Float.isNaN(s.powerW)) status += " · " + Fmt.one(s.powerW) + " W";
        v.setTextViewText(R.id.sys_status, status);
        v.setTextColor(R.id.sys_status, t.secondary);
        v.setTextViewText(R.id.sys_autonomy, autonomy(c, s));
        v.setTextColor(R.id.sys_autonomy, t.accent);

        v.setProgressBar(R.id.sys_bar, 100, Math.max(0, s.batteryPct), false);
        // Branché : barre verte. En train de charger : une onde la parcourt jusqu'au niveau atteint.
        v.setColorStateList(R.id.sys_bar, "setProgressTintList", s.plugged ? ColorStateList.valueOf(Theme.CHARGE) : accent);
        boolean wave = t.chargeWave && s.status == BatteryManager.BATTERY_STATUS_CHARGING && s.batteryPct > 0;
        if (wave) v.setFloat(R.id.sys_charge, "setWeightSum", 100f / Math.max(5, Math.min(100, s.batteryPct)));
        v.setViewVisibility(R.id.sys_charge, wave ? View.VISIBLE : View.GONE);

        // CPU : valeur, fréquence maximale du moment ; barre unique, ou une barre par cœur (réglage).
        v.setTextViewText(R.id.cpu_val, s.cpuPct >= 0 ? s.cpuPct + "%" : "—");
        v.setTextViewText(R.id.cpu_label, Float.isNaN(s.peakGhz) ? "CPU"
                : "CPU · " + Fmt.one(s.peakGhz) + " GHz");
        if (t.coreBars && s.cores != null) {
            v.setViewVisibility(R.id.cpu_bar, View.GONE);
            v.setViewVisibility(R.id.cpu_cores, View.VISIBLE);
            v.setImageViewBitmap(R.id.cpu_cores, Charts.coreBars(c, s.cores, 80, 14, t.accent));
        } else {
            v.setViewVisibility(R.id.cpu_cores, View.GONE);
            v.setViewVisibility(R.id.cpu_bar, View.VISIBLE);
            v.setProgressBar(R.id.cpu_bar, 100, Math.max(0, s.cpuPct), false);
            v.setColorStateList(R.id.cpu_bar, "setProgressTintList", accent);
        }

        // RAM : pourcentage, ou gigaoctets utilisés (réglage).
        if (t.ramInGb && s.ramTotal > 0) {
            v.setTextViewText(R.id.ram_val, Fmt.gb(s.ramUsed));
            v.setTextViewText(R.id.ram_label, "RAM · " + s.ramPct + " %");
        } else {
            v.setTextViewText(R.id.ram_val, s.ramPct >= 0 ? s.ramPct + "%" : "—");
            v.setTextViewText(R.id.ram_label, "RAM");
        }
        v.setProgressBar(R.id.ram_bar, 100, Math.max(0, s.ramPct), false);
        v.setColorStateList(R.id.ram_bar, "setProgressTintList", accent);

        // Température de la batterie et état thermique.
        boolean hasTemp = !Float.isNaN(s.tempC);
        v.setTextViewText(R.id.temp_val, hasTemp ? Math.round(s.tempC) + "°C" : "—");
        v.setTextViewText(R.id.temp_label, s.thermalText());
        v.setProgressBar(R.id.temp_bar, 100, hasTemp ? scale(s.tempC, 20, 50) : 0, false);
        v.setColorStateList(R.id.temp_bar, "setProgressTintList", accent);

        v.setImageViewBitmap(R.id.sys_spark, Charts.sparkline(c, History.load(c), s.time, 84, 40, t.accent));
    }

    private static String autonomy(Context c, SystemStats s) {
        switch (s.status) {
            case BatteryManager.BATTERY_STATUS_CHARGING:
                return s.chargeTimeMs > 0 ? "Pleine dans " + Fmt.durationShort(s.chargeTimeMs) : "En charge";
            case BatteryManager.BATTERY_STATUS_FULL:
                return "Batterie pleine";
            default:
                List<long[]> pts = History.load(c);
                double rate = History.drainPerHour(pts, s.time);
                if (Double.isNaN(rate) || rate <= 0 || s.batteryPct < 0) return "Autonomie après 1 h";
                long ms = Math.round(s.batteryPct / rate * 3600_000);
                return "≈ " + Fmt.durationShort(ms) + " · −" + Fmt.one(rate) + " %/h";
        }
    }

    private static int scale(double value, double min, double max) {
        return (int) Math.round(Math.max(0, Math.min(100, (value - min) / (max - min) * 100)));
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
