/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

/**
 * Spawns entities already configured when the version allows it.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Spawner {

    private static final Api.Call SPAWN = Api.configurable(World.class, "spawn", Location.class, Class.class);
    private static final Api.Call DROP = Api.configurable(World.class, "dropItem", Location.class, ItemStack.class);

    private Spawner() {
    }

    static <E extends Entity> E spawn(Location location, Class<E> type, Consumer<E> prepare) {
        if (SPAWN.exists()) {
            return type.cast(SPAWN.on(location.getWorld(), location, type,
                    Api.consumer(SPAWN, entity -> prepare.accept(type.cast(entity)))));
        }
        E entity = location.getWorld().spawn(location, type);
        prepare.accept(entity);
        return entity;
    }

    static Item drop(Location location, ItemStack item, Consumer<Item> prepare) {
        if (DROP.exists()) {
            return (Item) DROP.on(location.getWorld(), location, item,
                    Api.consumer(DROP, entity -> prepare.accept((Item) entity)));
        }
        Item entity = location.getWorld().dropItem(location, item);
        prepare.accept(entity);
        return entity;
    }
}
