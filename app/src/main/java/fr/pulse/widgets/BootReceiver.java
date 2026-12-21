package fr.pulse.widgets;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Après un redémarrage ou une mise à jour de Pulse : relance le mode choisi et redessine. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String a = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        ServiceControl.ensure(c);
        PendingResult r = goAsync();
        Updater.requestAsync(c, r::finish);
    }
}
