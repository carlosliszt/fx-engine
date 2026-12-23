/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.math;

import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Points relative to the center of each shape.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Shapes {

    private Shapes() {
    }

    public static List<Vector> ring(double radius, int points) {
        List<Vector> result = new ArrayList<>(points);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            result.add(new Vector(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
        }
        return result;
    }

    /**
     * Fibonacci spiral.
     */
    public static List<Vector> sphere(double radius, int points) {
        List<Vector> result = new ArrayList<>(points);
        double golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < points; i++) {
            double y = 1 - (i / (double) Math.max(1, points - 1)) * 2;
            double r = Math.sqrt(1 - y * y);
            double angle = golden * i;
            result.add(new Vector(Math.cos(angle) * r * radius, y * radius, Math.sin(angle) * r * radius));
        }
        return result;
    }

    public static List<Vector> helix(double radius, double height, double turns, int points) {
        List<Vector> result = new ArrayList<>(points);
        for (int i = 0; i < points; i++) {
            double t = i / (double) Math.max(1, points - 1);
            double angle = Math.PI * 2 * turns * t;
            result.add(new Vector(Math.cos(angle) * radius, t * height, Math.sin(angle) * radius));
        }
        return result;
    }

    /**
     * Flat polar rose, {@code r = radius·cos(k·θ)}: even k gives 2k petals, odd k gives k.
     */
    public static List<Vector> rose(double radius, int k, int points) {
        List<Vector> result = new ArrayList<>(points);
        for (int i = 0; i < points; i++) {
            double theta = Math.PI * 2 * i / points;
            double r = radius * Math.cos(k * theta);
            result.add(new Vector(Math.cos(theta) * r, 0, Math.sin(theta) * r));
        }
        return result;
    }

    /**
     * Each bend is shifted by up to {@code jitter} blocks.
     */
    public static List<Vector> bolt(Vector from, Vector to, int segments, double jitter, Random random) {
        List<Vector> points = new ArrayList<>(segments + 1);
        Vector step = to.clone().subtract(from).multiply(1D / Math.max(1, segments));
        points.add(from.clone());
        for (int i = 1; i < segments; i++) {
            points.add(from.clone().add(step.clone().multiply(i)).add(new Vector(
                    (random.nextDouble() * 2 - 1) * jitter, (random.nextDouble() * 2 - 1) * jitter, (random.nextDouble() * 2 - 1) * jitter)));
        }
        points.add(to.clone());
        return points;
    }

    public static List<Vector> spiral(double radius, int arms, double turns, int pointsPerArm, double rotation) {
        List<Vector> result = new ArrayList<>(arms * pointsPerArm);
        for (int arm = 0; arm < arms; arm++) {
            for (int i = 0; i < pointsPerArm; i++) {
                double t = (i + 1) / (double) pointsPerArm;
                double angle = rotation + arm * Math.PI * 2 / arms + t * turns * Math.PI * 2;
                result.add(new Vector(Math.cos(angle) * radius * t, 0, Math.sin(angle) * radius * t));
            }
        }
        return result;
    }

    /**
     * The center, 6 points on the axes and 8 on the diagonals.
     */
    public static double[][] headBall(double axis, double corner) {
        return new double[][]{
                {0, 0, 0},
                {axis, 0, 0}, {-axis, 0, 0}, {0, axis, 0}, {0, -axis, 0}, {0, 0, axis}, {0, 0, -axis},
                {corner, corner, corner}, {corner, corner, -corner}, {-corner, corner, corner}, {-corner, corner, -corner},
                {corner, -corner, corner}, {corner, -corner, -corner}, {-corner, -corner, corner}, {-corner, -corner, -corner}
        };
    }
}
