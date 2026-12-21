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
