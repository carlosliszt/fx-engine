/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.platform.FakeItem;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.function.Consumer;

/**
 * Dropped item that can't be picked up and doesn't disappear.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ModernItem extends ModernEntity<Item> implements FakeItem {

    /**
     * Value that keeps the item from being picked up or merged.
     */
    private static final int NEVER = Short.MAX_VALUE;

    private ItemStack item;

    ModernItem(EntityRegistry registry, Location location, ItemStack item) {
        super(registry, location);
        this.item = item.clone();
    }

    @Override
    Item spawn(Location location, Consumer<Item> prepare) {
        return Spawner.drop(location, item, prepare);
    }

    @Override
    void configure(Item entity) {
        entity.setItemStack(item);
        entity.setPickupDelay(NEVER);
        entity.setVelocity(new Vector());
    }

    @Override
    void maintain(Item entity) {
        // Items disappear after five minutes.
        entity.setTicksLived(1);
        hold(entity);
    }

    @Override
    public void item(Collection<Player> viewers, ItemStack item) {
        this.item = item.clone();
        update(entity -> entity.setItemStack(this.item));
    }
}
