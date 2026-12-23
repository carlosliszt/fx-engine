/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.backend;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Sends sounds and, on 1.8, packets.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface FxBackend {

    void send(Player player, Object packet);

    default void sound(Player player, Location location, Sound sound, float volume, float pitch) {
        player.playSound(location, sound, volume, pitch);
    }

    default void sound(Player player, Location location, String key, float volume, float pitch) {
        player.playSound(location, key, volume, pitch);
    }
}
