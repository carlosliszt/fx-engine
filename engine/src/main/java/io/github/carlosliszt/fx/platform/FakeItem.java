package io.github.carlosliszt.fx.platform;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

public interface FakeItem extends FakeEntity {

    void item(Collection<Player> viewers, ItemStack item);
}
