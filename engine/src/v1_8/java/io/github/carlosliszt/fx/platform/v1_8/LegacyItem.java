/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import io.github.carlosliszt.fx.platform.FakeItem;
import net.minecraft.server.v1_8_R3.EntityItem;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityMetadata;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntity;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/**
 * Floating item, sent as a dropped item.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class LegacyItem extends LegacyRider<EntityItem> implements FakeItem {

    LegacyItem(Location location, ItemStack item) {
        super(location, new EntityItem(Packets.world(location), location.getX(), location.getY(), location.getZ(), CraftItemStack.asNMSCopy(item)));
    }

    @Override
    void spawn(Collection<Player> players) {
        Packets.send(players, new PacketPlayOutSpawnEntity(handle, 2, 1), metadata());
    }

    @Override
    public void item(Collection<Player> viewers, ItemStack item) {
        handle.setItemStack(CraftItemStack.asNMSCopy(item));
        Packets.send(viewers, metadata());
    }

    private PacketPlayOutEntityMetadata metadata() {
        return new PacketPlayOutEntityMetadata(handle.getId(), handle.getDataWatcher(), true);
    }
}
