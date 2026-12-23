package fr.pulse.widgets;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** Comportement commun aux widgets du set : lancer le service, mettre à jour, suivre la taille. */
abstract class SetWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        ServiceControl.ensure(c);
        PendingResult r = goAsync();
        Updater.requestAsync(c, r::finish);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        PendingResult r = goAsync();
        Updater.redrawAsync(c, r::finish);
    }
}
