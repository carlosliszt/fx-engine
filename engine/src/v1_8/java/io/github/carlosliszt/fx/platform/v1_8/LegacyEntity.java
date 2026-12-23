/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import io.github.carlosliszt.fx.platform.FakeEntity;
import net.minecraft.server.v1_8_R3.Entity;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityMetadata;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityTeleport;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * NMS entity that is never added to the world.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
abstract class LegacyEntity<E extends Entity> implements FakeEntity {

    final E handle;

    LegacyEntity(E handle) {
        this.handle = handle;
    }

    @Override
    public int entityId() {
        return handle.getId();
    }

    @Override
    public Location location() {
        return new Location(handle.world.getWorld(), handle.locX, handle.locY, handle.locZ, handle.yaw, handle.pitch);
    }

    void place(Location location, float pitch) {
        handle.setLocation(location.getX(), location.getY(), location.getZ(), location.getYaw(), pitch);
    }

    @Override
    public void move(Collection<Player> viewers, Location location) {
        place(location, 0F);
        Packets.send(viewers, new PacketPlayOutEntityTeleport(handle));
    }

    @Override
    public void hide(Collection<Player> players) {
        Packets.send(players, new PacketPlayOutEntityDestroy(handle.getId()));
    }

    @Override
    public void remove(Collection<Player> viewers) {
        hide(viewers);
    }

    PacketPlayOutEntityMetadata metadata() {
        return new PacketPlayOutEntityMetadata(handle.getId(), handle.getDataWatcher(), true);
    }
}
