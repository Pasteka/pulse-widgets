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
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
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
                    .appendQueryParameter("withMinutely", "true")
                    .appendQueryParameter("withAlerts", "true")
                    .appendQueryParameter("withNormals", "false")
                    // Intensités de pluie en mm/h quel que soit le réglage d'unité de Breezy.
                    .appendQueryParameter("precipitationUnit", "mm")
                    // Vent en km/h : les seuils d'alerte de Pulse sont dans cette unité.
                    .appendQueryParameter("speedUnit", "kph")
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
            w.gust = unit(current, "wind", "gusts");
            w.humidity = unit(current, "relativeHumidity");
        }

        long now = System.currentTimeMillis();
        JSONArray hourly = json.optJSONArray("hourly");
        if (hourly != null) {
            for (int i = 0; i < hourly.length() && w.hours.size() < 48; i++) {
                JSONObject o = hourly.optJSONObject(i);
                if (o == null) continue;
                long t = o.optLong("date", 0);
                if (t < now - 3600_000L) continue;
                WeatherData.Hour h = new WeatherData.Hour();
                h.t = t;
                h.day = o.optBoolean("isDaylight", true);
                h.code = optStr(o, "weatherCode");
                h.text = optStr(o, "weatherText");
                h.temp = unit(o, "temperature", "temperature");
                h.feels = unit(o, "temperature", "sourceFeelsLike");
                if (Double.isNaN(h.feels)) h.feels = unit(o, "temperature", "computedApparent");
                h.wind = unit(o, "wind", "speed");
                h.gust = unit(o, "wind", "gusts");
                h.humidity = unit(o, "relativeHumidity");
                h.uv = unit(o, "uV");
                w.hours.add(h);
            }
        }

        // Pluie dans l'heure : pas de quelques minutes, intensité en mm/h.
        JSONArray minutely = json.optJSONArray("minutely");
        if (minutely != null) {
            for (int i = 0; i < minutely.length() && w.minutes.size() < 60; i++) {
                JSONObject o = minutely.optJSONObject(i);
                if (o == null) continue;
                long t = o.optLong("date", 0);
                int step = Math.max(1, o.optInt("minuteInterval", 5));
                if (t <= 0 || t + step * 60_000L < now) continue;
                WeatherData.Minute m = new WeatherData.Minute();
                m.t = t;
                m.end = t + step * 60_000L;
                m.mmh = unit(o, "precipitationIntensity");
                w.minutes.add(m);
            }
        }

        // Alertes (vigilances Météo-France, etc.) encore valables.
        JSONArray alerts = json.optJSONArray("alerts");
        if (alerts != null) {
            for (int i = 0; i < alerts.length() && w.alerts.size() < 20; i++) {
                JSONObject o = alerts.optJSONObject(i);
                if (o == null) continue;
                WeatherData.Alert a = new WeatherData.Alert();
                a.start = o.optLong("startDate", 0);
                a.end = o.optLong("endDate", 0);
                if (a.end > 0 && a.end <= now) continue;
                a.headline = shortHeadline(optStr(o, "headline"));
                a.level = alertLevel(optStr(o, "color"), o.optInt("severity", 0));
                w.alerts.add(a);
            }
        }

        JSONObject sources = json.optJSONObject("sources");
        if (sources != null) {
            w.minutelySource = optStr(sources.optJSONObject("minutely"), "text");
            w.alertSource = optStr(sources.optJSONObject("alert"), "text");
            w.pollenSource = optStr(sources.optJSONObject("pollen"), "text");
        }

        // Libellés des niveaux de pollen, du plus bas au plus haut.
        List<String> pollenLabels = new ArrayList<>();
        JSONArray levels = json.optJSONArray("pollenLevels");
        if (levels != null) {
            for (int i = 0; i < levels.length(); i++) pollenLabels.add(optStr(levels.optJSONObject(i), "name"));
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
                d.uv = unit(o, "uV");
                JSONObject pollen = o.optJSONObject("pollen");
                if (pollen != null) {
                    for (Iterator<String> it = pollen.keys(); it.hasNext(); ) {
                        WeatherData.Pollen p = new WeatherData.Pollen();
                        p.id = it.next();
                        p.amount = unit(pollen, p.id, "concentration");
                        p.level = Indicators.pollenLevel(p.id, p.amount,
                                optStr(walk(pollen, p.id, "concentration"), "description"), pollenLabels);
                        d.pollens.add(p);
                    }
                }
                w.days.add(d);
            }
        }
    }

    /** « Vent — Soyez très vigilant » (Météo-France) devient « Vent ». */
    static String shortHeadline(String h) {
        if (h == null) return "";
        h = h.trim();
        for (String sep : new String[] {" — ", " – ", " - "}) {
            int i = h.indexOf(sep);
            if (i > 0) return h.substring(0, i).trim();
        }
        return h;
    }

    /**
     * Niveau d'une alerte, 1 (vert) à 4 (rouge). La couleur est plus fiable que la gravité :
     * Breezy classe le bulletin général de Météo-France en « extrême » pour l'afficher en tête,
     * quelle que soit sa couleur. Sans couleur exploitable, on prend la gravité (0 à 4).
     */
    static int alertLevel(String color, int severity) {
        int rgb = parseRgb(color);
        if (rgb >= 0) {
            float[] hsv = new float[3];
            android.graphics.Color.RGBToHSV((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, hsv);
            if (hsv[1] >= 0.25f && hsv[2] >= 0.25f) {
                float h = hsv[0];
                if (h < 18 || h >= 260) return 4;   // rouge, violet
                if (h < 48) return 3;               // orange
                if (h < 75) return 2;               // jaune
                return 1;                           // vert, bleu
            }
        }
        return Math.max(0, Math.min(4, severity));
    }

    /** « 00ffb82b », « #ffb82b »… : les 6 derniers chiffres hexadécimaux, ou -1. */
    private static int parseRgb(String color) {
        if (color == null) return -1;
        String hex = color.replaceAll("[^0-9A-Fa-f]", "");
        if (hex.length() < 6) return -1;
        try {
            return Integer.parseInt(hex.substring(hex.length() - 6), 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Valeur numérique d'un objet « unité » de Breezy ({value, unit}) au bout du chemin donné. */
    private static double unit(JSONObject o, String... path) {
        JSONObject u = walk(o, path);
        return u == null ? Double.NaN : u.optDouble("value", Double.NaN);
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
