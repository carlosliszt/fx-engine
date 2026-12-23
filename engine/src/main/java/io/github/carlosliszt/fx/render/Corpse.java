/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.FakeBody;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.Arrays;
import java.util.Collection;

/**
 * Model of a dead player, with their skin and equipment.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class Corpse implements Actor {

    /**
     * Distance between the feet and the head when lying down.
     */
    public static final double SLEEPING_HEAD_DISTANCE = 1.55;

    private final Effects effects;
    private final Collection<Player> viewers;
    private final FakeBody body;
    private Location location;
    private boolean removed;
    /**
     * Direction of the head while sleeping; {@code null} when standing.
     */
    private int[] headSide;

    /**
     * Without armor, wears leather in the given color.
     */
    static Corpse spawn(Effects effects, FxVictim victim, Location location, Color teamColor) {
        FakeBody body = effects.platform().body(location, victim, armor(victim, teamColor));
        Corpse corpse = new Corpse(effects, effects.audience(location), body);
        corpse.location = location.clone();
        body.show(corpse.viewers);
        // The client has to load the skin first.
        effects.later(20, () -> {
            if (!corpse.removed) body.unlist(corpse.viewers);
        });
        return corpse;
    }

    private static ItemStack[] armor(FxVictim victim, Color teamColor) {
        ItemStack[] armor = victim.armor();
        boolean dressed = armor != null && Arrays.stream(armor).anyMatch(item -> item != null && item.getType() != Material.AIR);
        if (dressed || (armor != null && !victim.nameTag().isEmpty())) return armor;
        return new ItemStack[]{leather(Material.LEATHER_BOOTS, teamColor), leather(Material.LEATHER_LEGGINGS, teamColor),
                leather(Material.LEATHER_CHESTPLATE, teamColor), null};
    }

    private static ItemStack leather(Material material, Color color) {
        ItemStack item = new ItemStack(material);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        meta.setColor(color);
        item.setItemMeta(meta);
        return item;
    }

    public Location getLocation() {
        return location.clone();
    }

    public Location head() {
        return head(SLEEPING_HEAD_DISTANCE);
    }

    public Location head(double sleepingDistance) {
        if (headSide == null) return location.clone().add(0, 1.62, 0);
        return location.clone().add(headSide[0] * sleepingDistance, 0.25, headSide[1] * sleepingDistance);
    }

    public void moveTo(Location target) {
        if (removed) return;
        location = target.clone();
        body.move(viewers, target);
    }

    public void helmet(Material material) {
        if (!removed) body.helmet(viewers, material);
    }

    public void hurt() {
        if (!removed) body.hurt(viewers);
    }

    public void swing() {
        if (!removed) body.swing(viewers);
    }

    public void fall() {
        if (!removed) body.fall(viewers);
    }

    /**
     * The head points to where the body was facing.
     */
    public void sleep() {
        if (removed) return;
        body.sleep(viewers);
        headSide = switch ((int) Math.floor(location.getYaw() / 90 + 0.5) & 3) {
            case 0 -> new int[]{0, 1};   // south
            case 1 -> new int[]{-1, 0};  // west
            case 2 -> new int[]{0, -1};  // north
            default -> new int[]{1, 0};  // east
        };
        // Sent again because the client may still be laying the body down.
        effects.later(2, () -> moveTo(location));
    }

    public void ignite() {
        if (!removed) body.ignite(viewers);
    }

    @Override
    public void despawn() {
        remove();
    }

    public void remove() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(1);
        body.remove(viewers);
    }
}
