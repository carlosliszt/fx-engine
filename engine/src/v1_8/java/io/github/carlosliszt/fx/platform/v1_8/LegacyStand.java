/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import io.github.carlosliszt.fx.platform.FakeStand;
import io.github.carlosliszt.fx.render.StandActor;
import net.minecraft.server.v1_8_R3.EntityArmorStand;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntityLiving;
import net.minecraft.server.v1_8_R3.Vector3f;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/**
 * Armor stand sent in packets, with its equipment.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class LegacyStand extends LegacyEntity<EntityArmorStand> implements FakeStand {

    private final ItemStack[] equipment = new ItemStack[StandActor.Slot.values().length];

    LegacyStand(Location location) {
        super(new EntityArmorStand(Packets.world(location)));
        handle.setInvisible(true);
        handle.setGravity(false);
        place(location, 0F);
    }

    @Override
    public void show(Collection<Player> players) {
        Packets.send(players, new PacketPlayOutSpawnEntityLiving(handle));
        for (int slot = 0; slot < equipment.length; slot++) {
            if (equipment[slot] != null) {
                Packets.send(players, Packets.equipment(handle.getId(), slot, equipment[slot]));
            }
        }
    }

    @Override
    public void flag(Collection<Player> viewers, Flag flag, boolean value) {
        switch (flag) {
            case VISIBLE -> handle.setInvisible(!value);
            case SMALL -> handle.setSmall(value);
            case ARMS -> handle.setArms(value);
            case BASE_PLATE -> handle.setBasePlate(value);
            case MARKER -> handle.n(value);
        }
        Packets.send(viewers, metadata());
    }

    @Override
    public void pose(Collection<Player> viewers, StandActor.Part part, double x, double y, double z) {
        Vector3f angle = new Vector3f((float) x, (float) y, (float) z);
        switch (part) {
            case HEAD -> handle.setHeadPose(angle);
            case BODY -> handle.setBodyPose(angle);
            case LEFT_ARM -> handle.setLeftArmPose(angle);
            case RIGHT_ARM -> handle.setRightArmPose(angle);
            case LEFT_LEG -> handle.setLeftLegPose(angle);
            case RIGHT_LEG -> handle.setRightLegPose(angle);
        }
        Packets.send(viewers, metadata());
    }

    @Override
    public void equip(Collection<Player> viewers, StandActor.Slot slot, ItemStack item) {
        equipment[slot.ordinal()] = item == null ? null : item.clone();
        Packets.send(viewers, Packets.equipment(handle.getId(), slot.ordinal(), equipment[slot.ordinal()]));
    }

    @Override
    public void name(Collection<Player> viewers, String name) {
        handle.setCustomName(name == null ? "" : name);
        handle.setCustomNameVisible(name != null && !name.isEmpty());
        Packets.send(viewers, metadata());
    }
}
