/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.platform.FakeStand;
import io.github.carlosliszt.fx.render.StandActor;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.EulerAngle;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Armor stand that keeps its flags, poses and equipment to be spawned again.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ModernStand extends ModernEntity<ArmorStand> implements FakeStand {

    private final Map<Flag, Boolean> flags = new EnumMap<>(Flag.class);
    private final Map<StandActor.Part, EulerAngle> poses = new EnumMap<>(StandActor.Part.class);
    private final Map<StandActor.Slot, ItemStack> equipment = new EnumMap<>(StandActor.Slot.class);
    private String name;

    ModernStand(EntityRegistry registry, Location location) {
        super(registry, location);
        flags.put(Flag.VISIBLE, false);
    }

    @Override
    ArmorStand spawn(Location location, Consumer<ArmorStand> prepare) {
        return Spawner.spawn(location, ArmorStand.class, prepare);
    }

    @Override
    void configure(ArmorStand stand) {
        stand.setGravity(false);
        flags.forEach((flag, value) -> apply(stand, flag, value));
        poses.forEach((part, angle) -> apply(stand, part, angle));
        equipment.forEach((slot, item) -> equip(stand.getEquipment(), slot, item));
        applyName(stand);
    }

    @Override
    public void flag(Collection<Player> viewers, Flag flag, boolean value) {
        flags.put(flag, value);
        update(stand -> apply(stand, flag, value));
    }

    private static void apply(ArmorStand stand, Flag flag, boolean value) {
        switch (flag) {
            case VISIBLE -> stand.setVisible(value);
            case SMALL -> stand.setSmall(value);
            case ARMS -> stand.setArms(value);
            case BASE_PLATE -> stand.setBasePlate(value);
            case MARKER -> stand.setMarker(value);
        }
    }

    @Override
    public void pose(Collection<Player> viewers, StandActor.Part part, double x, double y, double z) {
        EulerAngle angle = new EulerAngle(Math.toRadians(x), Math.toRadians(y), Math.toRadians(z));
        poses.put(part, angle);
        update(stand -> apply(stand, part, angle));
    }

    private static void apply(ArmorStand stand, StandActor.Part part, EulerAngle angle) {
        switch (part) {
            case HEAD -> stand.setHeadPose(angle);
            case BODY -> stand.setBodyPose(angle);
            case LEFT_ARM -> stand.setLeftArmPose(angle);
            case RIGHT_ARM -> stand.setRightArmPose(angle);
            case LEFT_LEG -> stand.setLeftLegPose(angle);
            case RIGHT_LEG -> stand.setRightLegPose(angle);
        }
    }

    @Override
    public void equip(Collection<Player> viewers, StandActor.Slot slot, ItemStack item) {
        ItemStack copy = item == null ? null : item.clone();
        equipment.put(slot, copy);
        update(stand -> equip(stand.getEquipment(), slot, copy));
    }

    static void equip(EntityEquipment equipment, StandActor.Slot slot, ItemStack item) {
        switch (slot) {
            case HAND -> equipment.setItemInMainHand(item);
            case BOOTS -> equipment.setBoots(item);
            case LEGGINGS -> equipment.setLeggings(item);
            case CHESTPLATE -> equipment.setChestplate(item);
            case HELMET -> equipment.setHelmet(item);
        }
    }

    @Override
    public void name(Collection<Player> viewers, String name) {
        this.name = name;
        update(this::applyName);
    }

    private void applyName(ArmorStand stand) {
        boolean visible = name != null && !name.isEmpty();
        stand.setCustomName(visible ? name : null);
        stand.setCustomNameVisible(visible);
    }
}
