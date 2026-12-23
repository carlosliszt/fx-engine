/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.math;

import java.util.function.DoubleUnaryOperator;

/**
 * Easing curves, from 0 to 1.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public enum Ease {

    LINEAR(t -> t),
    IN(t -> t * t),
    OUT(t -> 1 - (1 - t) * (1 - t)),
    IN_OUT(t -> t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2),
    IN_CUBIC(t -> t * t * t),
    OUT_CUBIC(t -> 1 - Math.pow(1 - t, 3)),
    IN_OUT_CUBIC(t -> t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2),
    /** Overshoots the end and comes back. */
    BACK(t -> 1 + 2.70158 * Math.pow(t - 1, 3) + 1.70158 * Math.pow(t - 1, 2)),
    BOUNCE(Ease::bounce);

    private final DoubleUnaryOperator curve;

    Ease(DoubleUnaryOperator curve) {
        this.curve = curve;
    }

    public double apply(double progress) {
        return curve.applyAsDouble(Math.max(0, Math.min(1, progress)));
    }

    public static double pow(double progress, double exponent) {
        return Math.pow(Math.max(0, Math.min(1, progress)), exponent);
    }

    private static double bounce(double t) {
        double n = 7.5625, d = 2.75;
        if (t < 1 / d) return n * t * t;
        if (t < 2 / d) return n * (t -= 1.5 / d) * t + 0.75;
        if (t < 2.5 / d) return n * (t -= 2.25 / d) * t + 0.9375;
        return n * (t -= 2.625 / d) * t + 0.984375;
    }
}
