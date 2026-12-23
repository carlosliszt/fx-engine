/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import lombok.Getter;
import lombok.experimental.Accessors;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Limits for particles (per tick), entities and blocks (per scene). The excess is dropped and counted in {@link
 * FxStats#dropped()}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@Accessors(fluent = true)
public final class FxBudget {

    @Getter
    private static int particlesPerScene = 600;
    @Getter
    private static int particlesPerPlayer = 1500;
    @Getter
    private static int entitiesPerScene = 160;
    @Getter
    private static int blocksPerScene = 6000;

    private static final Map<UUID, Integer> playerParticles = new HashMap<>();
    @Getter
    private static long tick;

    private FxBudget() {
    }

    public static void configure(int scene, int player, int entities, int blocks) {
        particlesPerScene = Math.max(1, scene);
        particlesPerPlayer = Math.max(1, player);
        entitiesPerScene = Math.max(1, entities);
        blocksPerScene = Math.max(1, blocks);
    }

    public static void newTick() {
        tick++;
        playerParticles.clear();
    }

    /**
     * Returns {@code false} if the player would exceed the limit this tick.
     */
    static boolean takePlayerParticles(Player player, int cost) {
        UUID id = player.getUniqueId();
        int used = playerParticles.getOrDefault(id, 0);
        if (used + cost > particlesPerPlayer) return false;
        playerParticles.put(id, used + cost);
        return true;
    }
}
