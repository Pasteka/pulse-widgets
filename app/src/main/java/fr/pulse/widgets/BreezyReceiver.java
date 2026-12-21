package fr.pulse.widgets;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Breezy Weather signale de nouvelles données : on relit simplement la météo. */
public class BreezyReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        if (!"org.breezyweather.ACTION_UPDATE_NOTIFIER".equals(intent.getAction())) return;
        PendingResult r = goAsync();
        Updater.requestAsync(c, r::finish);
    }
}
