package fr.pulse.widgets;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/** Breezy Weather signale de nouvelles données : on relit simplement la météo. */
public class BreezyReceiver extends BroadcastReceiver {
    private static long last = -10_000;

    @Override
    public void onReceive(Context c, Intent intent) {
        if (!"org.breezyweather.ACTION_UPDATE_NOTIFIER".equals(intent.getAction())) return;
        // Ce signal peut venir de n'importe quelle appli : au plus une lecture toutes les 10 secondes.
        long t = SystemClock.elapsedRealtime();
        if (t - last < 10_000) return;
        last = t;
        PendingResult r = goAsync();
        Updater.requestAsync(c, r::finish);
    }
}
