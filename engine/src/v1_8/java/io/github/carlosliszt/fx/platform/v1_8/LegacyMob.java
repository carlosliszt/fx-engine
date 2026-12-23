/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import net.minecraft.server.v1_8_R3.Entity;
import net.minecraft.server.v1_8_R3.EntityLiving;
import net.minecraft.server.v1_8_R3.EntityTypes;
import net.minecraft.server.v1_8_R3.MathHelper;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntity;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityHeadRotation;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityTeleport;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntityLiving;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Creature created by its type and only sent in packets.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class LegacyMob extends LegacyEntity<EntityLiving> {

    private LegacyMob(EntityLiving handle) {
        super(handle);
    }

    @SuppressWarnings("deprecation")
    static LegacyMob create(Location location, EntityType type) {
        Entity created = EntityTypes.a(type.getTypeId(), Packets.world(location));
        if (!(created instanceof EntityLiving living)) return null;
        LegacyMob mob = new LegacyMob(living);
        mob.place(location, location.getPitch());
        living.aK = location.getYaw(); // head
        living.aI = location.getYaw(); // body
        living.b(true); // silent
        return mob;
    }

    @Override
    public void show(Collection<Player> players) {
        Packets.send(players, new PacketPlayOutSpawnEntityLiving(handle));
    }

    @Override
    public void move(Collection<Player> viewers, Location location) {
        place(location, location.getPitch());
        byte yaw = (byte) MathHelper.d(location.getYaw() * 256.0F / 360.0F);
        Packets.send(viewers, new PacketPlayOutEntityTeleport(handle), new PacketPlayOutEntityHeadRotation(handle, yaw),
                new PacketPlayOutEntity.PacketPlayOutEntityLook(handle.getId(), yaw,
                        (byte) MathHelper.d(location.getPitch() * 256.0F / 360.0F), false));
    }
}
