package fr.pulse.widgets;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Signaux du système reçus même quand Pulse dort :
 *  - redémarrage ou mise à jour de Pulse : relance le mode choisi et met tout à jour ;
 *  - alarme, heure, fuseau ou langue modifiés : redessine l'en-tête.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String a = intent.getAction();
        if (a == null) return;
        PendingResult r = goAsync();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            ServiceControl.ensure(c);
            Updater.requestAsync(c, r::finish);
        } else {
            Updater.redrawAsync(c, r::finish);
        }
    }
}
