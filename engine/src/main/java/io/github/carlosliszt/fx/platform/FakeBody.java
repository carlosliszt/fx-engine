/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Player model of a {@link io.github.carlosliszt.fx.render.Corpse}, with its animations.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface FakeBody extends FakeEntity {

    /**
     * Removes it from the player list.
     */
    void unlist(Collection<Player> viewers);

    void helmet(Collection<Player> viewers, Material material);

    void hurt(Collection<Player> viewers);

    void swing(Collection<Player> viewers);

    void fall(Collection<Player> viewers);

    void sleep(Collection<Player> viewers);

    void ignite(Collection<Player> viewers);
}
