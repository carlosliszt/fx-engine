/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Actor that can be sent again to players who walked away, respawned or changed worlds.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
interface Persistent {

    Location where();

    boolean shownTo(Player player);

    void showTo(Player player);

    void hideFrom(Player player);

    /**
     * The client has already discarded the actor; sends nothing.
     */
    void forget(Player player);

    boolean isRemoved();
}
