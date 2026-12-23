/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import io.github.carlosliszt.fx.platform.FakeEntity;
import net.minecraft.server.v1_8_R3.Entity;
import net.minecraft.server.v1_8_R3.PacketPlayOutAttachEntity;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Collections;

/**
 * Falling blocks and items stay still while riding an armor stand.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
abstract class LegacyRider<E extends Entity> implements FakeEntity {

    final E handle;
    private final LegacyStand holder;

    LegacyRider(Location location, E handle) {
        this.handle = handle;
        this.holder = new LegacyStand(location);
        holder.flag(Collections.emptyList(), LegacyStand.Flag.SMALL, true);
        holder.flag(Collections.emptyList(), LegacyStand.Flag.MARKER, true);
    }

    abstract void spawn(Collection<Player> players);

    @Override
    public int entityId() {
        return handle.getId();
    }

    @Override
    public Location location() {
        return holder.location();
    }

    @Override
    public void show(Collection<Player> players) {
        holder.show(players);
        Location at = holder.location();
        handle.setLocation(at.getX(), at.getY(), at.getZ(), 0F, 0F);
        spawn(players);
        Packets.send(players, new PacketPlayOutAttachEntity(0, handle, holder.handle));
    }

    @Override
    public void hide(Collection<Player> players) {
        Packets.send(players, new PacketPlayOutEntityDestroy(handle.getId()));
        holder.hide(players);
    }

    @Override
    public void move(Collection<Player> viewers, Location location) {
        holder.move(viewers, location);
    }

    @Override
    public void remove(Collection<Player> viewers) {
        hide(viewers);
    }
}
