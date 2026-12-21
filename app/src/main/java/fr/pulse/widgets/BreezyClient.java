package fr.pulse.widgets;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.TimeZone;
import java.util.zip.GZIPInputStream;

/**
 * Lecture de la météo déjà récupérée par Breezy Weather, via son fournisseur de contenu
 * (disponible depuis Breezy 6.1.0, format 0.x). Pulse ne contacte aucun serveur.
 */
final class BreezyClient {
    static final String PKG = "org.breezyweather";
    static final String PERMISSION = PKG + ".READ_PROVIDER";
    private static final String AUTHORITY = PKG + ".provider.weather";

    private BreezyClient() {}

    static boolean installed(Context c) {
        try {
            c.getPackageManager().getPackageInfo(PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    static boolean permitted(Context c) {
        return c.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    static WeatherData read(Context c) {
        WeatherData w = new WeatherData();
        if (!installed(c)) {
            w.state = WeatherData.NOT_INSTALLED;
            return w;
        }
        if (!permitted(c)) {
            w.state = WeatherData.NO_PERMISSION;
            return w;
        }
        ContentResolver cr = c.getContentResolver();
        try {
            try (Cursor cur = cr.query(Uri.parse("content://" + AUTHORITY + "/version"), null, null, null, null)) {
                if (cur != null && cur.moveToFirst()) {
                    int major = cur.getInt(cur.getColumnIndexOrThrow("major"));
                    if (major != 0) {
                        w.state = WeatherData.INCOMPATIBLE;
                        w.error = "v" + major;
                        return w;
                    }
                }
            }

            String id;
            Uri locations = Uri.parse("content://" + AUTHORITY + "/locations").buildUpon()
                    .appendQueryParameter("limit", "1").build();
            try (Cursor cur = cr.query(locations, null, null, null, null)) {
                if (cur == null || !cur.moveToFirst()) {
                    w.state = WeatherData.NO_LOCATION;
                    return w;
                }
                id = cur.getString(cur.getColumnIndexOrThrow("id"));
            }

            Uri weather = Uri.parse("content://" + AUTHORITY + "/weather").buildUpon()
                    .appendQueryParameter("withMinutely", "false")
                    .appendQueryParameter("withAlerts", "false")
                    .appendQueryParameter("withNormals", "false")
                    .build();
            try (Cursor cur = cr.query(weather, null, "id=" + id, null, null)) {
                if (cur == null || !cur.moveToFirst()) {
                    w.state = WeatherData.NO_DATA;
                    return w;
                }
                w.lat = cur.getDouble(cur.getColumnIndexOrThrow("latitude"));
                w.lon = cur.getDouble(cur.getColumnIndexOrThrow("longitude"));
                String tz = str(cur, "timezone");
                if (tz != null) w.tz = TimeZone.getTimeZone(tz);
                String custom = str(cur, "custom_name");
                String city = str(cur, "city");
                w.place = notEmpty(custom) ? custom : (notEmpty(city) ? city : "");

                int col = cur.getColumnIndexOrThrow("weather");
                if (cur.isNull(col)) {
                    w.state = WeatherData.NO_DATA;
                    return w;
                }
                parse(w, new JSONObject(gunzip(cur.getBlob(col))));
            }
            w.state = WeatherData.OK;
        } catch (SecurityException e) {
            w.state = WeatherData.NO_PERMISSION;
        } catch (Exception e) {
            w.state = WeatherData.ERROR;
            w.error = e.getClass().getSimpleName();
        }
        return w;
    }

    private static void parse(WeatherData w, JSONObject json) {
        w.refreshTime = json.optLong("refreshTime", 0);

        JSONObject current = json.optJSONObject("current");
        if (current != null) {
            w.text = optStr(current, "weatherText");
            w.code = optStr(current, "weatherCode");
            w.temp = unit(current, "temperature", "temperature");
            w.feels = unit(current, "temperature", "sourceFeelsLike");
            if (Double.isNaN(w.feels)) w.feels = unit(current, "temperature", "computedApparent");
            w.windSpeed = unit(current, "wind", "speed");
            w.windUnit = unitName(current, "wind", "speed");
            w.humidity = unit(current, "relativeHumidity");
        }

        long now = System.currentTimeMillis();
        JSONArray hourly = json.optJSONArray("hourly");
        if (hourly != null) {
            for (int i = 0; i < hourly.length() && w.hours.size() < 13; i++) {
                JSONObject o = hourly.optJSONObject(i);
                if (o == null) continue;
                long t = o.optLong("date", 0);
                if (t < now - 3600_000L) continue;
                WeatherData.Hour h = new WeatherData.Hour();
                h.t = t;
                h.day = o.optBoolean("isDaylight", true);
                h.code = optStr(o, "weatherCode");
                h.temp = unit(o, "temperature", "temperature");
                h.pop = unit(o, "precipitationProbability", "total");
                w.hours.add(h);
            }
        }

        long today = Sun.dayStart(now, w.tz);
        JSONArray daily = json.optJSONArray("daily");
        if (daily != null) {
            for (int i = 0; i < daily.length() && w.days.size() < 5; i++) {
                JSONObject o = daily.optJSONObject(i);
                if (o == null) continue;
                long t = o.optLong("date", 0);
                if (t < today - 3600_000L) continue;
                WeatherData.Day d = new WeatherData.Day();
                d.t = t;
                d.code = optStr(o.optJSONObject("day"), "weatherCode");
                d.max = unit(o, "day", "temperature", "temperature");
                d.min = unit(o, "night", "temperature", "temperature");
                d.pop = unit(o, "day", "precipitationProbability", "total");
                w.days.add(d);
            }
        }
    }

    /** Valeur numérique d'un objet « unité » de Breezy ({value, unit}) au bout du chemin donné. */
    private static double unit(JSONObject o, String... path) {
        JSONObject u = walk(o, path);
        return u == null ? Double.NaN : u.optDouble("value", Double.NaN);
    }

    private static String unitName(JSONObject o, String... path) {
        return optStr(walk(o, path), "unit");
    }

    private static JSONObject walk(JSONObject o, String... path) {
        JSONObject cur = o;
        for (String k : path) {
            if (cur == null) return null;
            cur = cur.optJSONObject(k);
        }
        return cur;
    }

    private static String optStr(JSONObject o, String key) {
        if (o == null) return null;
        Object v = o.opt(key);
        return v instanceof String ? (String) v : null;
    }

    private static String str(Cursor c, String column) {
        int i = c.getColumnIndex(column);
        return (i < 0 || c.isNull(i)) ? null : c.getString(i);
    }

    private static boolean notEmpty(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static String gunzip(byte[] data) throws IOException {
        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(data));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
