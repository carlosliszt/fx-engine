/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.FakeItem;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/**
 * Floating item that can't be picked up.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ItemActor implements Actor {

    static final int ENTITIES = 2;

    private final Effects effects;
    private final Collection<Player> viewers;
    private final FakeItem item;
    private boolean removed;

    static ItemActor spawn(Effects effects, Location location, ItemStack stack) {
        ItemActor actor = new ItemActor(effects, effects.audience(location), effects.platform().item(location, stack));
        actor.item.show(actor.viewers);
        return actor;
    }

    public ItemActor setItem(ItemStack stack) {
        if (!removed) item.item(viewers, stack);
        return this;
    }

    public ItemActor moveTo(Location location) {
        if (!removed) item.move(viewers, location);
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(ENTITIES);
        item.remove(viewers);
    }
}
