/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.FakeEntity;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Creature without AI, sound or collision.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class MobActor implements Actor {

    private final Effects effects;
    private final Collection<Player> viewers;
    private final FakeEntity entity;
    private boolean removed;

    /**
     * {@code null} if the type isn't a creature.
     */
    static MobActor spawn(Effects effects, Location location, EntityType type) {
        FakeEntity entity = effects.platform().mob(location, type);
        if (entity == null) return null;
        MobActor actor = new MobActor(effects, effects.audience(location), entity);
        entity.show(actor.viewers);
        return actor;
    }

    /**
     * Entity id on the client; {@code -1} if it doesn't exist right now.
     */
    public int entityId() {
        return entity.entityId();
    }

    public MobActor moveTo(Location location) {
        if (!removed) entity.move(viewers, location);
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(1);
        entity.remove(viewers);
    }
}
