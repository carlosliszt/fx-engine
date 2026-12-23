package io.github.carlosliszt.fx;

/** Conversões das cores RGB usadas pelos efeitos. */
public final class FxColors {

    private FxColors() {
    }

    public static org.bukkit.Color bukkit(java.awt.Color color) {
        return org.bukkit.Color.fromRGB(color.getRGB() & 0xFFFFFF);
    }

    public static java.awt.Color awt(org.bukkit.Color color) {
        return new java.awt.Color(color.asRGB());
    }
}
