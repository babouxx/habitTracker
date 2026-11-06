package com.baboux.perso.habittracker.category;

import java.util.List;

/** Couleurs attribuées aux tags créés côté serveur, en tournant. */
final class TagPalette {

    private static final List<String> COLORS = List.of("#3155D4", "#1F8A4C", "#C2570C", "#C62F2F", "#7A3FC4", "#0E7C86");

    private TagPalette() {
    }

    static String colorAt(int index) {
        return COLORS.get(Math.floorMod(index, COLORS.size()));
    }
}
