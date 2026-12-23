/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Effect entities that are alive. Also removes the ones left behind by a server crash.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class EntityRegistry {

    private static final Api.Call TAGS = Api.method(Entity.class, "getScoreboardTags");
    private static final Api.Call PERSISTENT = Api.method(Entity.class, "setPersistent", boolean.class);

    private final Map<UUID, Entry> entries = new HashMap<>();
    private String tag = "fx-engine";

    private static final class Entry {

        final Entity entity;
        final ModernEntity<?> owner;

        Entry(Entity entity, ModernEntity<?> owner) {
            this.entity = entity;
            this.owner = owner;
        }
    }

    /**
     * Identifies entities left behind by a server crash (up to 1.12).
     */
    String tag() {
        return tag;
    }

    void start(Plugin plugin) {
        tag = "fx-engine:" + plugin.getName();
        if (savesEntities()) {
            for (World world : Bukkit.getWorlds()) removeLeftovers(world.getEntities());
        }
    }

    static boolean savesEntities() {
        return !PERSISTENT.exists();
    }

    void removeLeftovers(Collection<Entity> entities) {
        for (Entity entity : entities) {
            if (TAGS.on(entity) instanceof Collection<?> tags && tags.contains(tag) && !owns(entity)) entity.remove();
        }
    }

    void add(Entity entity, ModernEntity<?> owner) {
        entries.put(entity.getUniqueId(), new Entry(entity, owner));
    }

    void remove(Entity entity) {
        entries.remove(entity.getUniqueId());
    }

    boolean owns(Entity entity) {
        return entity != null && entries.containsKey(entity.getUniqueId());
    }

    void keep() {
        for (Entry entry : new ArrayList<>(entries.values())) entry.owner.keep();
    }

    void unload(Chunk chunk) {
        if (entries.isEmpty()) return;
        List<Entity> inside = Arrays.asList(chunk.getEntities());
        for (Entity entity : inside) {
            Entry entry = entries.get(entity.getUniqueId());
            if (entry != null) entry.owner.unload();
        }
    }

    void hideFromNewcomer(Player player) {
        for (Entry entry : entries.values()) {
            if (!entry.owner.shownTo(player)) Visibility.hide(player, entry.entity);
        }
    }

    void clear() {
        for (Entry entry : new ArrayList<>(entries.values())) entry.owner.unload();
    }
}
