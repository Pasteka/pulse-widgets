package fr.pulse.widgets;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Choisit entre le service résident (mode A) et la mise à jour toutes les 15 min (mode B). */
final class ServiceControl {
    private static final String TAG = "Pulse";

    private ServiceControl() {}

    /** Applique le réglage : démarre l'un, arrête l'autre. */
    static void apply(Context c) {
        if (Prefs.unlockMode(c)) {
            if (start(c)) RefreshJob.cancel(c);
        } else {
            c.stopService(new Intent(c, PulseService.class));
            RefreshJob.schedule(c);
        }
    }

    /** S'assure que le mode choisi tourne, sans rien arrêter. */
    static void ensure(Context c) {
        if (Prefs.unlockMode(c)) {
            start(c);
        } else {
            RefreshJob.schedule(c);
        }
    }

    private static boolean start(Context c) {
        try {
            c.startForegroundService(new Intent(c, PulseService.class));
            return true;
        } catch (Exception e) {
            // Android refuse parfois de démarrer un service depuis l'arrière-plan :
            // on se rabat sur la mise à jour périodique jusqu'à la prochaine ouverture de l'appli.
            Log.w(TAG, "Service non démarré : " + e);
            RefreshJob.schedule(c);
            return false;
        }
    }
}
