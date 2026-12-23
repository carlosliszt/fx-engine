/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.math;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Location;
import org.bukkit.util.Vector;

/**
 * Axes relative to a horizontal direction.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@Desugar
public record Frame(Vector forward, Vector right, Vector up) {

    /**
     * Ignores the vertical component.
     */
    public static Frame facing(Vector direction) {
        Vector forward = direction.clone().setY(0);
        if (forward.lengthSquared() < 1e-6) forward = new Vector(0, 0, 1);
        forward.normalize();
        Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        return new Frame(forward, right, new Vector(0, 1, 0));
    }

    public static Frame yaw(float yaw) {
        double radians = Math.toRadians(yaw);
        return facing(new Vector(-Math.sin(radians), 0, Math.cos(radians)));
    }

    public static Frame between(Location from, Location to) {
        return facing(to.toVector().subtract(from.toVector()));
    }

    public Location at(Location origin, double x, double y, double z) {
        return origin.clone().add(right.clone().multiply(x)).add(up.clone().multiply(y)).add(forward.clone().multiply(z));
    }

    public Vector vector(double x, double y, double z) {
        return right.clone().multiply(x).add(up.clone().multiply(y)).add(forward.clone().multiply(z));
    }
}
