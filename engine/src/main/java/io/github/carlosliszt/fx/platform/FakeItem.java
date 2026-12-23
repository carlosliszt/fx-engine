/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/**
 * Item whose stack can be changed while it is shown.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface FakeItem extends FakeEntity {

    void item(Collection<Player> viewers, ItemStack item);
}
