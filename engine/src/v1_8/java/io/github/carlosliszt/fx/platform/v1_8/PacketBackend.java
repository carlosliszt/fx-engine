/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import io.github.carlosliszt.fx.backend.FxBackend;
import net.minecraft.server.v1_8_R3.Packet;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;

/**
 * Sends packets through the player's connection.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class PacketBackend implements FxBackend {

    @Override
    public void send(Player player, Object packet) {
        if (player instanceof CraftPlayer craft && craft.getHandle().playerConnection != null) {
            craft.getHandle().playerConnection.sendPacket((Packet<?>) packet);
        }
    }
}
