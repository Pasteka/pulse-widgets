package fr.pulse.widgets;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Mise en forme à la française. */
final class Fmt {
    private Fmt() {}

    static String deg(double v) {
        return Double.isNaN(v) ? "—" : Math.round(v) + "°";
    }

    static String hhmm(long t, TimeZone tz) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.FRANCE);
        if (tz != null) f.setTimeZone(tz);
        return f.format(new Date(t));
    }

    static String hhmm(long t) {
        return hhmm(t, null);
    }

    /** « LUN. 21 DÉC. » */
    static String dateLong(long t, TimeZone tz) {
        SimpleDateFormat f = new SimpleDateFormat("EEE d MMM", Locale.FRANCE);
        if (tz != null) f.setTimeZone(tz);
        return f.format(new Date(t)).toUpperCase(Locale.FRANCE);
    }

    /** « LUN » */
    static String dayShort(long t, TimeZone tz) {
        SimpleDateFormat f = new SimpleDateFormat("EEE", Locale.FRANCE);
        if (tz != null) f.setTimeZone(tz);
        return f.format(new Date(t)).replace(".", "").toUpperCase(Locale.FRANCE);
    }

    /** « lun. 21 déc. » (heure locale du téléphone) */
    static String dateBrief(long t) {
        return new SimpleDateFormat("EEE d", Locale.FRANCE).format(new Date(t));
    }

    static String dateMedium(long t) {
        return new SimpleDateFormat("EEE d MMM", Locale.FRANCE).format(new Date(t));
    }

    /** « 15h » */
    static String hourShort(long t, TimeZone tz) {
        SimpleDateFormat f = new SimpleDateFormat("H'h'", Locale.FRANCE);
        if (tz != null) f.setTimeZone(tz);
        return f.format(new Date(t));
    }

    /** Alarme : « 07:30 » dans les 24 h, sinon « mar. 07:30 ». */
    static String alarm(long t, long now) {
        if (t - now < 24 * 3600_000L) return hhmm(t);
        return new SimpleDateFormat("EEE HH:mm", Locale.FRANCE).format(new Date(t));
    }

    /** « 45 min », « 3 h 20 », « 11 h » */
    static String duration(long ms) {
        long min = Math.max(0, ms / 60_000);
        if (min < 60) return min + " min";
        long h = min / 60;
        long m = min % 60;
        if (h >= 10 || m == 0) return h + " h";
        return h + " h " + (m < 10 ? "0" + m : String.valueOf(m));
    }

    /** Âge des données : « 5 h », « 2 j ». */
    static String age(long ms) {
        long h = Math.max(1, ms / 3600_000L);
        return h < 48 ? h + " h" : (h / 24) + " j";
    }

    /** Autonomie compacte : « 4 h 30 » sous 10 h (à la demi-heure), sinon « 13 h ». */
    static String durationShort(long ms) {
        double h = ms / 3600_000.0;
        if (h < 1) return Math.max(1, Math.round(ms / 60_000.0)) + " min";
        if (h >= 10) return Math.round(h) + " h";
        long halves = Math.round(h * 2);
        return (halves / 2) + (halves % 2 == 1 ? " h 30" : " h");
    }

    /** « 12,9 Go » */
    static String gb(long bytes) {
        return one(bytes / 1073741824.0) + " Go";
    }

    static String one(double v) {
        return String.format(Locale.FRANCE, "%.1f", v);
    }

    static String two(double v) {
        return String.format(Locale.FRANCE, "%.2f", v);
    }

    /** Unités de vitesse de Breezy → libellé lisible. */
    static String speedUnit(String u) {
        if (u == null) return "";
        switch (u) {
            case "kph":
                return "km/h";
            case "mps":
                return "m/s";
            case "ftps":
                return "ft/s";
            case "bf":
                return "Bft";
            default:
                return u;
        }
    }
}
