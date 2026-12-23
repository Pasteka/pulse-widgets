package fr.pulse.widgets;

/**
 * Mesures du widget Horloge. En grand (d'un bord à l'autre) ou en moyen (alignées sur le texte des cartes),
 * l'heure et la photo remplissent la hauteur donnée au widget dans le lanceur : agrandir le widget agrandit l'heure.
 */
final class ClockSize {
    /** Valeurs du réglage « clock_size » (l'ordre d'affichage est dans SectionActivity). */
    static final int LARGE = 0, NORMAL = 1, MEDIUM = 2;

    /** L'heure la plus large (00:40), rapportée à la hauteur des chiffres. */
    static final float WIDEST = 3.28f;
    /** Taille de référence : 17 sp de texte pour des chiffres de 76 dp. */
    private static final float TEXT_RATIO = 17f / 76f;
    /** Hauteur d'une ligne de texte, rapportée à sa taille. */
    private static final float LINE = 1.33f;

    /** Hauteur des chiffres et diamètre de la photo, en dp. */
    final float digits, photo;
    /** Date et alarme, en sp. */
    final float textSp;
    /** Marge à gauche et à droite, en dp. */
    final int side;

    private ClockSize(float digits, float photo, float textSp, int side) {
        this.digits = digits;
        this.photo = photo;
        this.textSp = textSp;
        this.side = side;
    }

    /** Taille d'origine : alignée sur le texte des cartes. normal : hauteur des chiffres en dp. */
    static ClockSize normal(int widthDp, float normal) {
        return new ClockSize(Math.max(20, Math.min(normal, (widthDp - 110) / WIDEST)), 52, 13, 20);
    }

    /** side : marge de chaque côté, 0 (grand) ou 20 dp (moyen). */
    static ClockSize fill(int widthDp, int heightDp, boolean withPhoto, float fontScale, int side) {
        // En largeur : heure, 12 dp d'écart, photo aussi haute que l'heure.
        float w = withPhoto ? (widthDp - 2 * side - 14) / (WIDEST + 1) : (widthDp - 2 * side - 2) / WIDEST;
        // En hauteur : marges de 4 dp, 3,5 dp autour de l'image, 4 dp d'écart, puis la ligne de texte.
        float room = heightDp - 15.5f;
        float h = room / (1 + LINE * TEXT_RATIO * fontScale);
        float text = h * TEXT_RATIO;
        if (text < 13) {
            text = 13;
            h = room - LINE * 13 * fontScale;
        }
        float digits = Math.max(30, Math.min(96, Math.min(w, h)));
        return new ClockSize(digits, digits, Math.max(13, Math.min(20, digits * TEXT_RATIO)), side);
    }
}
