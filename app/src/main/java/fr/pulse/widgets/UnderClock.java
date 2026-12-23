package fr.pulse.widgets;

/** Ligne sous l'heure du widget Horloge : la date au début, l'alarme calée sur la fin de l'heure. */
final class UnderClock {
    interface Measure {
        float of(String s);
    }

    final String date;
    /** Largeur de la ligne, en pixels. */
    final float width;

    private UnderClock(String date, float width) {
        this.date = date;
        this.width = width;
    }

    /**
     * clock : largeur de l'heure en pixels (0 : inconnue) ; d : pixels par dp ; icon : taille du réveil en dp.
     * Date complète si elle tient, sinon sans le mois (« mer. 23 ») ; en dernier recours la ligne déborde.
     */
    static UnderClock fit(float clock, float d, float icon, String full, String brief, String alarm,
                          Measure bold, Measure plain) {
        // Marge de 1 dp à gauche, 6 dp entre les deux, icône et ses 4 dp.
        float rest = 2 * d + (alarm == null ? 0 : (6 + icon + 4) * d + plain.of(alarm));
        float all = bold.of(full) + rest;
        if (clock <= 0 || all <= clock) return new UnderClock(full, Math.max(all, clock));
        // Sans alarme, rien à droite : la date peut dépasser l'heure sans gêner.
        if (alarm == null) return new UnderClock(full, all);
        return new UnderClock(brief, Math.max(clock, bold.of(brief) + rest));
    }
}
