package fr.pulse.widgets;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Lever et coucher du soleil calculés sur le téléphone (algorithme de l'Almanac for Computers,
 * précision de l'ordre de la minute). Aucune donnée réseau nécessaire.
 */
final class Sun {
    private static final double ZENITH = 90.833;

    private Sun() {}

    /** Début du jour local (00:00) contenant l'instant t. */
    static long dayStart(long t, TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz);
        cal.setTimeInMillis(t);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** {lever, coucher} en ms pour le jour local contenant t ; -1 si le soleil ne se lève / couche pas. */
    static long[] times(double lat, double lon, TimeZone tz, long t) {
        long start = dayStart(t, tz);
        Calendar local = Calendar.getInstance(tz);
        local.setTimeInMillis(start);
        int doy = local.get(Calendar.DAY_OF_YEAR);

        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        long utcMidnight = utc.getTimeInMillis();

        return new long[] {
            toLocalDay(calc(true, doy, lat, lon), utcMidnight, start),
            toLocalDay(calc(false, doy, lat, lon), utcMidnight, start)
        };
    }

    private static long toLocalDay(double utHours, long utcMidnight, long start) {
        if (Double.isNaN(utHours)) return -1;
        long ms = utcMidnight + Math.round(utHours * 3600_000);
        while (ms < start) ms += 86_400_000L;
        while (ms >= start + 86_400_000L) ms -= 86_400_000L;
        return ms;
    }

    private static double calc(boolean rise, int doy, double lat, double lon) {
        double lngHour = lon / 15.0;
        double t = doy + ((rise ? 6 : 18) - lngHour) / 24.0;
        double m = 0.9856 * t - 3.289;
        double l = norm360(m + 1.916 * sin(m) + 0.020 * sin(2 * m) + 282.634);
        double ra = norm360(Math.toDegrees(Math.atan(0.91764 * tan(l))));
        ra += Math.floor(l / 90) * 90 - Math.floor(ra / 90) * 90;
        ra /= 15.0;
        double sinDec = 0.39782 * sin(l);
        double cosDec = Math.cos(Math.asin(sinDec));
        double cosH = (cos(ZENITH) - sinDec * sin(lat)) / (cosDec * cos(lat));
        if (cosH > 1 || cosH < -1) return Double.NaN;
        double h = rise ? 360 - Math.toDegrees(Math.acos(cosH)) : Math.toDegrees(Math.acos(cosH));
        h /= 15.0;
        double localT = h + ra - 0.06571 * t - 6.622;
        double ut = localT - lngHour;
        ut %= 24;
        if (ut < 0) ut += 24;
        return ut;
    }

    private static double sin(double deg) {
        return Math.sin(Math.toRadians(deg));
    }

    private static double cos(double deg) {
        return Math.cos(Math.toRadians(deg));
    }

    private static double tan(double deg) {
        return Math.tan(Math.toRadians(deg));
    }

    private static double norm360(double d) {
        d %= 360;
        return d < 0 ? d + 360 : d;
    }
}
