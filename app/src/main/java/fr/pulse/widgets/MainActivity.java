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
        LinearLayout box = ui.screen("Pulse", "Widgets Pulse, Météo et System Pulse", false);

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

        ui.caption(box, "Ajouter un widget");
        ui.info(ui.card(box), "Appui long sur l'écran d'accueil → Widgets → Pulse. "
                + "Le widget « Pulse » réunit l'horloge et trois pages au toucher ; "
                + "« Météo » et « System Pulse » existent aussi séparément.", true);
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
