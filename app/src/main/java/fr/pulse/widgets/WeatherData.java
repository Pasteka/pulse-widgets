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
    double windSpeed = Double.NaN;
    String windUnit;
    double humidity = Double.NaN;

    final List<Hour> hours = new ArrayList<>();
    final List<Day> days = new ArrayList<>();
    /** Pluie minute par minute (souvent par pas de 5 à 15 min), si la source en donne. */
    final List<Minute> minutes = new ArrayList<>();
    final List<Alert> alerts = new ArrayList<>();
    /** Nom des sources choisies dans Breezy pour la pluie dans l'heure et les alertes (null : aucune). */
    String minutelySource;
    String alertSource;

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
        double temp = Double.NaN;
        double pop = Double.NaN;
    }

    static final class Day {
        long t;
        String code;
        double max = Double.NaN;
        double min = Double.NaN;
        double pop = Double.NaN;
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
