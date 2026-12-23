/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import org.bukkit.Color;

/**
 * Creates Bukkit colors from hexadecimal values.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class FxColors {

    private FxColors() {
    }

    /**
     * Color from {@code 0xRRGGBB}.
     */
    public static Color rgb(int rgb) {
        return Color.fromRGB(rgb & 0xFFFFFF);
    }
}
