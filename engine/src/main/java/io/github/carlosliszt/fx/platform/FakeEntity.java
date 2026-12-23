/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Entity of an effect. Keeps its own state so it can be shown to other players later.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface FakeEntity {

    /**
     * Entity id on the client; {@code -1} if it doesn't exist right now.
     */
    int entityId();

    Location location();

    void show(Collection<Player> players);

    void hide(Collection<Player> players);

    void move(Collection<Player> viewers, Location location);

    void remove(Collection<Player> viewers);
}
