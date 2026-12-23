package fr.pulse.widgets;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

/** Accueil des réglages : de grandes catégories, comme dans les Réglages d'Android. */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui ui = new Ui(this);
        LinearLayout box = ui.screen("Pulse", "Widgets d'écran d'accueil", false);

        LinearLayout card = ui.card(box);
        ui.navRow(card, R.drawable.ic_palette, "Apparence", "Effet verre, couleur, animations",
                () -> open(SectionActivity.APPEARANCE));
        ui.navRow(card, R.drawable.ic_clock, "Horloge", "Style des chiffres, minutes en couleur",
                () -> open(SectionActivity.CLOCK));
        ui.navRow(card, R.drawable.ic_user, "Profil", "Bouton pour changer de profil",
                () -> open(SectionActivity.PROFILE));
        ui.navRow(card, R.drawable.ic_wx_cloudy, "Météo", "Breezy Weather, pollens, vigilances",
                () -> open(SectionActivity.WEATHER));
        ui.navRow(card, R.drawable.ic_activity, "Système", "Processeur, mémoire, batterie",
                () -> open(SectionActivity.SYSTEM));
        ui.navRow(card, R.drawable.ic_battery, "Mise à jour et consommation", "Déverrouillage, temps de calcul",
                () -> open(SectionActivity.UPDATES));
        ui.navRow(card, R.drawable.ic_shield, "Confidentialité et à propos", "Permissions, licences, version",
                () -> open(SectionActivity.ABOUT));

        ui.caption(box, "Deux façons d'utiliser Pulse");
        LinearLayout ways = ui.card(box);
        ui.info(ways, "Tout-en-un : un seul grand widget, avec l'horloge et trois pages au toucher. "
                + "Pour Niagara et tous les lanceurs Android.", true);
        ui.info(ways, "Pulse Set : quatre widgets assortis. Placez « Horloge » en haut, puis « Météo », "
                + "« Prévisions » et « Système » dans une pile de widgets, à faire glisser. Dans Grace Launcher, "
                + "réglez la hauteur de l'horloge sur 120 et celle de la pile sur 196.", true);
        ui.info(ways, "Pour les ajouter : appui long sur l'écran d'accueil → Widgets → Pulse.", true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ServiceControl.apply(this);
        Updater.requestAsync(this, null);
    }

    private void open(String section) {
        startActivity(new Intent(this, SectionActivity.class).putExtra(SectionActivity.EXTRA, section));
    }
}
