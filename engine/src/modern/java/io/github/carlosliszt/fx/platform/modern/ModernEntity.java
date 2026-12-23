/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.platform.FakeEntity;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Real entity, protected by {@link EntityGuard}. Spawned again with the same state if its chunk is unloaded.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
abstract class ModernEntity<E extends Entity> implements FakeEntity {

    static final Api.Call GRAVITY = Api.method(Entity.class, "setGravity", boolean.class);
    private static final Api.Call PERSISTENT = Api.method(Entity.class, "setPersistent", boolean.class);
    private static final Api.Call TAG = Api.method(Entity.class, "addScoreboardTag", String.class);

    final EntityRegistry registry;
    private final Set<Player> shown = new LinkedHashSet<>();
    private Location at;
    private E entity;
    private boolean removed;
    /**
     * Spawn cancelled by another plugin; only retried for a new player.
     */
    private boolean refused;

    ModernEntity(EntityRegistry registry, Location at) {
        this.registry = registry;
        this.at = at.clone();
    }

    abstract E spawn(Location location, Consumer<E> prepare);

    abstract void configure(E entity);

    void maintain(E entity) {
    }

    private boolean alive() {
        return entity != null && entity.isValid();
    }

    /**
     * Spawns the entity again if needed; {@code null} if that isn't possible.
     */
    final E current() {
        if (alive()) return entity;
        if (removed || refused || shown.isEmpty() || !loaded(at)) return null;
        if (entity != null) forget();

        E spawned = spawn(at.clone(), created -> {
            Visibility.prepare(created);
            PERSISTENT.on(created, false);
            GRAVITY.on(created, false);
            created.setSilent(true);
            created.setInvulnerable(true);
            if (!PERSISTENT.exists()) TAG.on(created, registry.tag());
            configure(created);
        });
        if (spawned == null || !spawned.isValid()) {
            if (spawned != null) spawned.remove();
            refused = true;
            return null;
        }
        entity = spawned;
        registry.add(entity, this);
        Visibility.spawned(entity, shown);
        return entity;
    }

    private static boolean loaded(Location location) {
        return location.getWorld() != null && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    final void update(Consumer<E> change) {
        E current = current();
        if (current != null) change.accept(current);
    }

    /**
     * Removes it from the world without ending the actor.
     */
    final void unload() {
        if (entity != null) {
            entity.remove();
            forget();
        }
    }

    private void forget() {
        registry.remove(entity);
        entity = null;
    }

    final void keep() {
        if (alive()) maintain(entity);
    }

    final void hold(E entity) {
        entity.setVelocity(new Vector());
        if (entity.getLocation().distanceSquared(at) > 1.0E-6) entity.teleport(at);
    }

    final boolean shownTo(Player player) {
        return shown.contains(player);
    }

    @Override
    public final int entityId() {
        return alive() ? entity.getEntityId() : -1;
    }

    @Override
    public final Location location() {
        return at.clone();
    }

    @Override
    public void show(Collection<Player> players) {
        shown.addAll(players);
        refused = false;
        boolean existed = alive();
        E current = current();
        if (current != null && existed) {
            for (Player player : players) Visibility.show(player, current);
        }
    }

    @Override
    public final void hide(Collection<Player> players) {
        shown.removeAll(players);
        if (alive()) {
            for (Player player : players) Visibility.hide(player, entity);
        }
    }

    @Override
    public void move(Collection<Player> viewers, Location location) {
        at = location.clone();
        update(entity -> {
            if (loaded(at)) entity.teleport(at);
        });
    }

    @Override
    public final void remove(Collection<Player> viewers) {
        removed = true;
        shown.clear();
        unload();
    }
}
