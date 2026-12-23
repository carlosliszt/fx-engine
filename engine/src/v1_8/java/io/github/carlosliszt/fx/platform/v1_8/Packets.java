/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import io.github.carlosliszt.fx.FxEngine;
import net.minecraft.server.v1_8_R3.Packet;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityEquipment;
import net.minecraft.server.v1_8_R3.World;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/**
 * Shortcuts to create and send packets.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Packets {

    private Packets() {
    }

    static void send(Collection<Player> players, Packet<?>... packets) {
        for (Player player : players) {
            if (!player.isOnline()) continue;
            for (Packet<?> packet : packets) {
                FxEngine.backend().send(player, packet);
            }
        }
    }

    static World world(Location location) {
        return ((CraftWorld) location.getWorld()).getHandle();
    }

    static PacketPlayOutEntityEquipment equipment(int entityId, int slot, ItemStack item) {
        return new PacketPlayOutEntityEquipment(entityId, slot, CraftItemStack.asNMSCopy(item));
    }
}
