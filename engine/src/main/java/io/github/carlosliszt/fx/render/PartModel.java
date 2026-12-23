/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import com.github.bsideup.jabel.Desugar;
import io.github.carlosliszt.fx.actor.Actor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * Model made of blocks and heads on armor stands. All parts rotate together in {@link #place}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class PartModel implements Actor {

    /**
     * Neck height of a normal stand; a small one has half of it.
     */
    private static final double NECK = 1.44;

    /**
     * Part of the model.
     *
     * @param right position on the right axis
     * @param up    position on the up axis
     * @param front position on the front axis
     * @param small small stand (half-size part)
     */
    @Desugar
    public record Part(double right, double up, double front, ItemStack item, boolean small) {

        public static Part block(double right, double up, double front, Material material, int data) {
            return new Part(right, up, front, new ItemStack(material, 1, (short) data), false);
        }

        public static Part smallBlock(double right, double up, double front, Material material, int data) {
            return new Part(right, up, front, new ItemStack(material, 1, (short) data), true);
        }

        /**
         * Distance from the neck to the center of the item.
         */
        double lift() {
            double lift = isSkull(item.getType()) ? 0.3 : 0.25;
            return small ? lift / 2 : lift;
        }

        private static boolean isSkull(Material material) {
            String name = material.name();
            return name.equals("SKULL_ITEM") || name.endsWith("_HEAD") || name.endsWith("_SKULL");
        }
    }

    private final List<Part> parts = new ArrayList<>();
    private final List<StandActor> stands = new ArrayList<>();
    private double lastPitch = Double.NaN;
    private boolean removed;

    private PartModel() {
    }

    /**
     * Parts over the budget are skipped.
     */
    public static PartModel spawn(Effects effects, Location origin, List<Part> parts) {
        return spawn(effects, origin, origin, parts);
    }

    /**
     * The audience is based on {@code anchor}, not on {@code origin}.
     */
    public static PartModel spawn(Effects effects, Location anchor, Location origin, List<Part> parts) {
        PartModel model = new PartModel();
        for (Part part : parts) {
            StandActor stand = effects.stand(origin, anchor);
            if (stand == null) break;
            stand.small(part.small()).equip(StandActor.Slot.HELMET, part.item());
            model.parts.add(part);
            model.stands.add(stand);
        }
        model.place(origin, origin.getYaw(), 0);
        return model;
    }

    public int size() {
        return stands.size();
    }

    /**
     * {@code yaw} in degrees, {@code pitch} in radians.
     */
    public PartModel place(Location origin, double yaw, double pitch) {
        if (removed) return this;
        double radians = Math.toRadians(yaw);
        Vector forward = new Vector(-Math.sin(radians), 0, Math.cos(radians));
        Vector right = new Vector(-Math.cos(radians), 0, -Math.sin(radians));
        double cos = Math.cos(pitch), sin = Math.sin(pitch);
        Vector tiltedUp = new Vector(0, cos, 0).add(forward.clone().multiply(sin));

        boolean poseChanged = Double.isNaN(lastPitch) || Math.abs(lastPitch - pitch) > 1.0E-3;
        lastPitch = pitch;
        float degrees = (float) Math.toDegrees(pitch);

        for (int i = 0; i < stands.size(); i++) {
            Part part = parts.get(i);
            double up = part.up() * cos - part.front() * sin;
            double front = part.up() * sin + part.front() * cos;
            Location center = origin.clone()
                    .add(right.clone().multiply(part.right()))
                    .add(0, up, 0)
                    .add(forward.clone().multiply(front));
            Location feet = center.subtract(tiltedUp.clone().multiply(part.lift()))
                    .subtract(0, part.small() ? NECK / 2 : NECK, 0);
            feet.setYaw((float) yaw);
            StandActor stand = stands.get(i);
            if (poseChanged) stand.pose(StandActor.Part.HEAD, degrees, 0, 0);
            stand.moveTo(feet);
        }
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        for (StandActor stand : stands) stand.despawn();
    }
}
