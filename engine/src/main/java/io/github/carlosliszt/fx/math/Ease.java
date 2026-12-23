package io.github.carlosliszt.fx.math;

import java.util.function.DoubleUnaryOperator;

/**
 * Curvas de aceleração: recebem o progresso (0 a 1) e devolvem o progresso "sentido".
 */
public enum Ease {

    LINEAR(t -> t),
    /** Começa devagar e acelera (queda). */
    IN(t -> t * t),
    /** Começa rápido e freia (explosão se abrindo). */
    OUT(t -> 1 - (1 - t) * (1 - t)),
    IN_OUT(t -> t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2),
    /** Como {@link #IN}, mais marcado. */
    IN_CUBIC(t -> t * t * t),
    /** Como {@link #OUT}, mais marcado: sai disparado e para devagar. */
    OUT_CUBIC(t -> 1 - Math.pow(1 - t, 3)),
    IN_OUT_CUBIC(t -> t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2),
    /** Passa um pouco do fim e volta. */
    BACK(t -> 1 + 2.70158 * Math.pow(t - 1, 3) + 1.70158 * Math.pow(t - 1, 2)),
    BOUNCE(Ease::bounce);

    private final DoubleUnaryOperator curve;

    Ease(DoubleUnaryOperator curve) {
        this.curve = curve;
    }

    public double apply(double progress) {
        return curve.applyAsDouble(Math.max(0, Math.min(1, progress)));
    }

    /**
     * Aceleração com expoente livre: {@code pow(t, 1.6)} acelera menos que {@link #IN}.
     */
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
