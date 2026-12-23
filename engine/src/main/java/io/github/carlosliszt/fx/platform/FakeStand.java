/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform;

import io.github.carlosliszt.fx.render.StandActor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/**
 * Spawns invisible and without gravity.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface FakeStand extends FakeEntity {

    enum Flag {
        VISIBLE, SMALL, ARMS, BASE_PLATE, MARKER
    }

    void flag(Collection<Player> viewers, Flag flag, boolean value);

    /**
     * Angles in degrees.
     */
    void pose(Collection<Player> viewers, StandActor.Part part, double x, double y, double z);

    void equip(Collection<Player> viewers, StandActor.Slot slot, ItemStack item);

    /**
     * Floating name; {@code null} or empty hides it.
     */
    void name(Collection<Player> viewers, String name);
}
