package io.github.carlosliszt.fx;

import org.bukkit.Color;

public final class FxColors {

    private FxColors() {
    }

    /**
     * Cor a partir de {@code 0xRRGGBB}.
     */
    public static Color rgb(int rgb) {
        return Color.fromRGB(rgb & 0xFFFFFF);
    }
}
