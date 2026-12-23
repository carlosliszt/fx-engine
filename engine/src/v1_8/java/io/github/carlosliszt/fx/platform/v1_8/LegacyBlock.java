/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import net.minecraft.server.v1_8_R3.Block;
import net.minecraft.server.v1_8_R3.EntityFallingBlock;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntity;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Floating block, sent as a falling block.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class LegacyBlock extends LegacyRider<EntityFallingBlock> {

    private final int combined;

    LegacyBlock(Location base, int combined) {
        super(base, new EntityFallingBlock(Packets.world(base), base.getX(), base.getY(), base.getZ(), Block.getByCombinedId(combined)));
        this.combined = combined;
    }

    @Override
    void spawn(Collection<Player> players) {
        Packets.send(players, new PacketPlayOutSpawnEntity(handle, 70, combined));
    }
}
