package fr.pulse.widgets;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** Petits éléments d'interface façon « Réglages » d'Android, sans bibliothèque externe. */
final class Ui {
    static final int BG = 0xFF0E1420;
    static final int CARD = 0xFF182034;
    static final int WHITE = 0xFFFFFFFF;
    static final int MUTED = 0xFFAFC0DA;
    static final int ACCENT = 0xFFA8C7FA;
    private static final int DIVIDER = 0x14FFFFFF;

    private final Activity a;
    private final float d;

    Ui(Activity a) {
        this.a = a;
        this.d = a.getResources().getDisplayMetrics().density;
    }

    int px(float dp) {
        return Math.round(dp * d);
    }

    /** Écran défilant avec grand titre (et flèche retour) ; renvoie le conteneur du contenu. */
    LinearLayout screen(String title, String subtitle, boolean back) {
        ScrollView scroll = new ScrollView(a);
        scroll.setBackgroundColor(BG);
        scroll.setClipToPadding(false);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(16), px(8), px(16), px(32));
        scroll.addView(box);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets i = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
        a.setContentView(scroll);

        if (back) {
            ImageView arrow = new ImageView(a);
            arrow.setImageResource(R.drawable.ic_chevron);
            arrow.setRotation(180);
            arrow.setColorFilter(WHITE);
            arrow.setPadding(px(10), px(10), px(10), px(10));
            arrow.setContentDescription("Retour");
            arrow.setBackground(ripple(null));
            arrow.setOnClickListener(v -> a.finish());
            box.addView(arrow, new LinearLayout.LayoutParams(px(44), px(44)));
        }
        TextView t = new TextView(a);
        t.setText(title);
        t.setTextColor(WHITE);
        t.setTextSize(32);
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setPadding(px(8), px(back ? 8 : 28), px(8), px(4));
        box.addView(t);
        if (subtitle != null) {
            TextView s = new TextView(a);
            s.setText(subtitle);
            s.setTextColor(MUTED);
            s.setTextSize(14);
            s.setPadding(px(8), 0, px(8), px(12));
            box.addView(s);
        }
        return box;
    }

    /** Titre de groupe, au-dessus d'une carte. */
    void caption(LinearLayout parent, String text) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextColor(ACCENT);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(px(12), px(20), px(12), px(8));
        parent.addView(t);
    }

    /** Carte arrondie qui regroupe des lignes de réglages. */
    LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(px(24));
        c.setBackground(g);
        c.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(4);
        parent.addView(c, lp);
        return c;
    }

    private void divider(LinearLayout card) {
        if (card.getChildCount() == 0) return;
        View v = new View(a);
        v.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, px(1)));
        lp.leftMargin = px(16);
        lp.rightMargin = px(16);
        card.addView(v, lp);
    }

    private RippleDrawable ripple(GradientDrawable content) {
        return new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), content, new ColorDrawable(0xFFFFFFFF));
    }

    private LinearLayout texts(String title, String sub) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(a);
        t.setText(title);
        t.setTextColor(WHITE);
        t.setTextSize(17);
        col.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = new TextView(a);
            s.setText(sub);
            s.setTextColor(MUTED);
            s.setTextSize(14);
            s.setPadding(0, px(2), 0, 0);
            col.addView(s);
        }
        return col;
    }

    /** Ligne de catégorie : icône dans une pastille, titre, sous-titre, chevron. */
    void navRow(LinearLayout card, int icon, String title, String sub, Runnable onClick) {
        divider(card);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(76));
        row.setPadding(px(16), px(12), px(12), px(12));
        row.setBackground(ripple(null));
        row.setOnClickListener(v -> onClick.run());

        FrameLayout badge = new FrameLayout(a);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0x2EA8C7FA);
        badge.setBackground(g);
        ImageView iv = new ImageView(a);
        iv.setImageResource(icon);
        iv.setColorFilter(ACCENT);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(px(22), px(22), Gravity.CENTER);
        badge.addView(iv, ip);
        row.addView(badge, new LinearLayout.LayoutParams(px(42), px(42)));

        LinearLayout col = texts(title, sub);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        cp.leftMargin = px(16);
        row.addView(col, cp);

        ImageView chev = new ImageView(a);
        chev.setImageResource(R.drawable.ic_chevron);
        chev.setColorFilter(MUTED);
        row.addView(chev, new LinearLayout.LayoutParams(px(20), px(20)));
        card.addView(row);
    }

    /** Ligne avec interrupteur ; toute la ligne est touchable. */
    Switch switchRow(LinearLayout card, String title, String sub, boolean checked, Switch.OnCheckedChangeListener l) {
        divider(card);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(20), px(14), px(16), px(14));
        row.setBackground(ripple(null));
        row.addView(texts(title, sub), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch sw = new Switch(a);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(l);
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());
        card.addView(row);
        return sw;
    }

    /** Texte d'information dans une carte. */
    TextView info(LinearLayout card, String text, boolean muted) {
        divider(card);
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextColor(muted ? MUTED : WHITE);
        t.setTextSize(muted ? 14 : 15);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(px(20), px(14), px(20), px(14));
        card.addView(t);
        return t;
    }

    /** Choix exclusifs (boutons radio) dans une carte. */
    RadioGroup choices(LinearLayout card, String[] names, int current, IntConsumer onPick) {
        divider(card);
        RadioGroup g = new RadioGroup(a);
        g.setPadding(px(12), px(6), px(12), px(6));
        for (int i = 0; i < names.length; i++) {
            RadioButton rb = new RadioButton(a);
            rb.setId(View.generateViewId());
            rb.setText(names[i]);
            rb.setTextColor(WHITE);
            rb.setTextSize(16);
            rb.setPadding(px(8), px(10), px(8), px(10));
            rb.setButtonTintList(ColorStateList.valueOf(ACCENT));
            rb.setTag(i);
            g.addView(rb);
            if (i == current) rb.setChecked(true);
        }
        g.setOnCheckedChangeListener((group, checkedId) -> {
            View rb = group.findViewById(checkedId);
            if (rb != null && rb.getTag() instanceof Integer) onPick.accept((Integer) rb.getTag());
        });
        card.addView(g);
        return g;
    }

    /** Bouton dans une carte. */
    Button button(LinearLayout card, String text, View.OnClickListener l) {
        divider(card);
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(ACCENT);
        b.setBackground(ripple(null));
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setPadding(px(20), px(14), px(20), px(14));
        b.setTextSize(16);
        b.setOnClickListener(l);
        card.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    /** Zone libre dans une carte (aperçu, pastilles…). */
    void custom(LinearLayout card, View v) {
        divider(card);
        card.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }
}
