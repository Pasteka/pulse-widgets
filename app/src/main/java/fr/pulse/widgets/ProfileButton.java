package fr.pulse.widgets;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.TextView;

import java.util.Collection;

/**
 * Retrouve le bouton « Changer d'utilisateur » dans le widget système des profils.
 *
 * Ce widget est dessiné par Glance, qui sépare le bouton en deux vues : le libellé est sur la vue
 * intérieure, le clic sur le cadre qui l'entoure. On part donc du libellé et on remonte.
 */
final class ProfileButton {
    private ProfileButton() {}

    /** Vue à toucher, ou null. {@code root} est le cadre du widget : on n'en sort jamais. */
    static View find(View root, Collection<String> labels) {
        if (!(root instanceof ViewGroup)) return null;
        ViewGroup g = (ViewGroup) root;
        for (int i = 0; i < g.getChildCount(); i++) {
            View f = search(g.getChildAt(i), root, labels);
            if (f != null) return f;
        }
        return null;
    }

    private static View search(View v, View root, Collection<String> labels) {
        if (v == null || v.getVisibility() != View.VISIBLE) return null;
        if (labelled(v, labels)) {
            View c = target(v, root);
            if (c != null) return c;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = search(g.getChildAt(i), root, labels);
                if (f != null) return f;
            }
        }
        return null;
    }

    private static boolean labelled(View v, Collection<String> labels) {
        CharSequence d = v.getContentDescription();
        if (d != null && labels.contains(d.toString())) return true;
        if (!(v instanceof TextView)) return false;
        CharSequence t = ((TextView) v).getText();
        return t != null && labels.contains(t.toString());
    }

    /** La vue du libellé, sinon le cadre cliquable le plus proche, s'il ne contient que ce bouton. */
    private static View target(View v, View root) {
        if (v.hasOnClickListeners()) return v;
        for (ViewParent p = v.getParent(); p instanceof View && p != root; p = p.getParent()) {
            View w = (View) p;
            if (w.hasOnClickListeners()) return clickables(w) == 1 ? w : null;
        }
        return clickables(v) == 1 ? inside(v) : null;
    }

    private static int clickables(View v) {
        int n = v.hasOnClickListeners() ? 1 : 0;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += clickables(g.getChildAt(i));
        }
        return n;
    }

    private static View inside(View v) {
        if (v.hasOnClickListeners()) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = inside(g.getChildAt(i));
                if (f != null) return f;
            }
        }
        return null;
    }
}
