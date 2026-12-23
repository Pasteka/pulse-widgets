package fr.pulse.widgets;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** Météo lue chez Breezy Weather, ou la raison pour laquelle elle manque. */
final class WeatherData {
    static final int OK = 0;
    static final int NOT_INSTALLED = 1;
    static final int NO_PERMISSION = 2;
    static final int NO_LOCATION = 3;
    static final int NO_DATA = 4;
    static final int INCOMPATIBLE = 5;
    static final int ERROR = 6;

    int state = ERROR;
    String error = "";

    String place = "";
    double lat = Double.NaN, lon = Double.NaN;
    TimeZone tz = TimeZone.getDefault();
    long refreshTime;

    String text;
    String code;
    double temp = Double.NaN;
    double feels = Double.NaN;
    /** Vent moyen et rafales, en km/h. */
    double windSpeed = Double.NaN;
    double gust = Double.NaN;
    double humidity = Double.NaN;

    final List<Hour> hours = new ArrayList<>();
    final List<Day> days = new ArrayList<>();
    /** Pluie minute par minute (souvent par pas de 5 à 15 min), si la source en donne. */
    final List<Minute> minutes = new ArrayList<>();
    final List<Alert> alerts = new ArrayList<>();
    /** Nom des sources choisies dans Breezy pour la pluie dans l'heure et les alertes (null : aucune). */
    String minutelySource;
    String alertSource;
    String pollenSource;

    static final class Minute {
        long t;
        long end;
        /** Intensité en mm/h. */
        double mmh = Double.NaN;
    }

    static final class Alert {
        long start;
        long end;
        String headline;
        /** 1 vert, 2 jaune, 3 orange, 4 rouge ; 0 inconnu. */
        int level;
    }

    static final class Hour {
        long t;
        boolean day = true;
        String code;
        String text;
        double temp = Double.NaN;
        double feels = Double.NaN;
        double wind = Double.NaN;
        double gust = Double.NaN;
        double humidity = Double.NaN;
        double uv = Double.NaN;
    }

    static final class Pollen {
        String id;
        /** Grains par m³, si la source la donne. */
        double amount = Double.NaN;
        /** Voir Indicators.pollenLevel : -1 absent … 4 très élevé. */
        int level = -1;
    }

    static final class Day {
        long t;
        String code;
        double max = Double.NaN;
        double min = Double.NaN;
        double pop = Double.NaN;
        double uv = Double.NaN;
        final List<Pollen> pollens = new ArrayList<>();
    }

    /** Conditions à afficher maintenant. */
    static final class Now {
        String code;
        String text;
        double temp, feels, wind, gust, humidity;
    }

    /** Au-delà, les « conditions actuelles » de Breezy ne le sont plus : on prend la prévision de l'heure. */
    private static final long CURRENT_MAX_AGE = 2 * 3600_000L;
    /** Au-delà, on indique en plus l'âge des données. */
    private static final long WARN_AGE = 4 * 3600_000L;

    /**
     * Conditions actuelles ou, si Breezy ne s'est pas mis à jour depuis un moment, prévision de l'heure
     * en cours. L'âge des données remplace alors la description du ciel au bout de 4 h.
     */
    Now at(long now) {
        Now n = new Now();
        n.code = code;
        n.text = text;
        n.temp = temp;
        n.feels = Double.isNaN(feels) ? temp : feels;
        n.wind = windSpeed;
        n.gust = gust;
        n.humidity = humidity;
        Hour h = hour(now);
        long age = refreshTime > 0 ? now - refreshTime : 0;
        if (h != null) {
            if (age > CURRENT_MAX_AGE && !Double.isNaN(h.temp)) {
                n.code = h.code;
                n.text = h.text;
                n.temp = h.temp;
                n.feels = Double.isNaN(h.feels) ? h.temp : h.feels;
                n.wind = h.wind;
                n.gust = h.gust;
                n.humidity = h.humidity;
            } else if (Double.isNaN(n.gust)) {
                n.gust = h.gust;
            }
        }
        if (age > WARN_AGE) n.text = "Màj il y a " + Fmt.age(age);
        return n;
    }

    /** Vrai si les données sont trop vieilles pour s'afficher sans leur âge. */
    boolean stale(long now) {
        return refreshTime > 0 && now - refreshTime > WARN_AGE;
    }

    /** Prévision de l'heure en cours, ou null. */
    private Hour hour(long now) {
        for (Hour h : hours) if (h.t <= now && now < h.t + 3600_000L) return h;
        return null;
    }

    /** Prévision d'aujourd'hui, ou null. */
    Day day(long now) {
        long today = Sun.dayStart(now, tz);
        for (Day d : days) if (Math.abs(d.t - today) < 3 * 3600_000L) return d;
        return null;
    }

    String problem() {
        switch (state) {
            case NOT_INSTALLED:
                return "Breezy Weather n'est pas installé";
            case NO_PERMISSION:
                return "Touchez pour autoriser l'accès à Breezy Weather";
            case NO_LOCATION:
                return "Aucun lieu enregistré dans Breezy Weather";
            case NO_DATA:
                return "Breezy Weather n'a pas encore de données";
            case INCOMPATIBLE:
                return "Format Breezy non pris en charge : Pulse doit être mis à jour";
            case ERROR:
                return "Lecture impossible (" + error + ")";
            default:
                return "";
        }
    }
}
