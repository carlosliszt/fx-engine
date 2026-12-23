/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.math;

import org.bukkit.Location;
import org.bukkit.util.Vector;

/**
 * Position as a function of {@code t}, from 0 to 1.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@FunctionalInterface
public interface Path {

    Location at(double t);

    static Path line(Location from, Location to) {
        Location a = from.clone(), b = to.clone();
        return t -> a.clone().add((b.getX() - a.getX()) * t, (b.getY() - a.getY()) * t, (b.getZ() - a.getZ()) * t);
    }

    /**
     * Quadratic Bézier, {@code height} blocks high.
     */
    static Path arc(Location from, Location to, double height) {
        Location a = from.clone(), b = to.clone();
        Location control = a.clone().add(b).multiply(0.5).add(0, height, 0);
        return t -> {
            double u = 1 - t;
            return new Location(a.getWorld(),
                    u * u * a.getX() + 2 * u * t * control.getX() + t * t * b.getX(),
                    u * u * a.getY() + 2 * u * t * control.getY() + t * t * b.getY(),
                    u * u * a.getZ() + 2 * u * t * control.getZ() + t * t * b.getZ());
        };
    }

    default Path eased(Ease ease) {
        return t -> at(ease.apply(t));
    }

    /**
     * Angle in radians.
     */
    static Vector horizontal(double angle, double distance) {
        return new Vector(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
    }
}
