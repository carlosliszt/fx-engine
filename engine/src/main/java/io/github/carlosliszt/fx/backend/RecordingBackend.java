/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.backend;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Records what would be sent instead of sending it. For tests.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class RecordingBackend implements FxBackend {

    /**
     * @param sound the {@link Sound} or the sound key; {@code null} for packets
     */
    @Desugar
    public record Sent(Player player, Object packet, Object sound, Location location, float volume, float pitch) {
    }

    private final List<Sent> sent = new ArrayList<>();

    @Override
    public void send(Player player, Object packet) {
        sent.add(new Sent(player, packet, null, null, 0, 0));
    }

    @Override
    public void sound(Player player, Location location, Sound sound, float volume, float pitch) {
        sent.add(new Sent(player, null, sound, location.clone(), volume, pitch));
    }

    @Override
    public void sound(Player player, Location location, String key, float volume, float pitch) {
        sent.add(new Sent(player, null, key, location.clone(), volume, pitch));
    }

    public List<Sent> sent() {
        return Collections.unmodifiableList(sent);
    }

    public long packets(Class<?> type) {
        return sent.stream().filter(entry -> type.isInstance(entry.packet())).count();
    }

    public long sounds() {
        return sent.stream().filter(entry -> entry.sound() != null).count();
    }

    public void clear() {
        sent.clear();
    }
}
