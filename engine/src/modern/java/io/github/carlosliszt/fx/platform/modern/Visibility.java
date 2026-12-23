/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.FxEngine;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;

/**
 * Per-player entity visibility. Entities can't be hidden before 1.18.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Visibility {

    private static final Api.Call SHOW = Api.method(Player.class, "showEntity", Plugin.class, Entity.class);
    private static final Api.Call HIDE = Api.method(Player.class, "hideEntity", Plugin.class, Entity.class);
    private static final Api.Call BY_DEFAULT = Api.method(Entity.class, "setVisibleByDefault", boolean.class);

    private Visibility() {
    }

    /**
     * Before the entity enters the world.
     */
    static void prepare(Entity entity) {
        if (SHOW.exists()) BY_DEFAULT.on(entity, false);
    }

    /**
     * Right after it enters the world.
     */
    static void spawned(Entity entity, Collection<Player> viewers) {
        if (!SHOW.exists()) return;
        if (BY_DEFAULT.exists()) {
            for (Player viewer : viewers) show(viewer, entity);
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!viewers.contains(player)) hide(player, entity);
        }
    }

    static void show(Player player, Entity entity) {
        if (player.isOnline()) SHOW.on(player, FxEngine.plugin(), entity);
    }

    static void hide(Player player, Entity entity) {
        if (player.isOnline()) HIDE.on(player, FxEngine.plugin(), entity);
    }

    /**
     * In these versions, private entities have to be hidden from players who join.
     */
    static boolean hidesFromNewcomers() {
        return HIDE.exists() && !BY_DEFAULT.exists();
    }
}
