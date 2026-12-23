/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.FakeStand;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.Collections;

/**
 * Armor stand with pose and equipment. Spawns invisible and without gravity; angles in degrees.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class StandActor implements Actor, Persistent {

    public enum Part {
        HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG
    }

    /**
     * In 1.8 packet order.
     */
    public enum Slot {
        HAND, BOOTS, LEGGINGS, CHESTPLATE, HELMET
    }

    private final Effects effects;
    private final Collection<Player> viewers;
    private final FakeStand stand;
    @Getter(onMethod_ = @Override)
    private boolean removed;

    static StandActor spawn(Effects effects, Location location) {
        return spawn(effects, location, location);
    }

    /**
     * @param audienceAt players near this point see the stand (for models that spawn far away, in the sky)
     */
    static StandActor spawn(Effects effects, Location location, Location audienceAt) {
        StandActor actor = new StandActor(effects, effects.audience(audienceAt), effects.platform().stand(location));
        actor.stand.show(actor.viewers);
        return actor;
    }

    /**
     * Entity id on the client; {@code -1} if it doesn't exist right now.
     */
    public int entityId() {
        return stand.entityId();
    }

    public StandActor pose(Part part, double x, double y, double z) {
        if (!removed) stand.pose(viewers, part, x, y, z);
        return this;
    }

    public StandActor equip(Slot slot, ItemStack item) {
        if (!removed) stand.equip(viewers, slot, item);
        return this;
    }

    public StandActor visible(boolean visible) {
        return flag(FakeStand.Flag.VISIBLE, visible);
    }

    public StandActor small(boolean small) {
        return flag(FakeStand.Flag.SMALL, small);
    }

    public StandActor arms(boolean arms) {
        return flag(FakeStand.Flag.ARMS, arms);
    }

    public StandActor basePlate(boolean basePlate) {
        return flag(FakeStand.Flag.BASE_PLATE, basePlate);
    }

    /**
     * No collision box; the name sits at foot height.
     */
    public StandActor marker(boolean marker) {
        return flag(FakeStand.Flag.MARKER, marker);
    }

    private StandActor flag(FakeStand.Flag flag, boolean value) {
        if (!removed) stand.flag(viewers, flag, value);
        return this;
    }

    /**
     * {@code null} hides the name.
     */
    public StandActor name(String name) {
        if (!removed) stand.name(viewers, name);
        return this;
    }

    public StandActor moveTo(Location location) {
        if (!removed) stand.move(viewers, location);
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(1);
        stand.remove(viewers);
    }

    @Override
    public Location where() {
        return stand.location();
    }

    @Override
    public boolean shownTo(Player player) {
        return viewers.contains(player);
    }

    @Override
    public void showTo(Player player) {
        if (removed || viewers.contains(player)) return;
        viewers.add(player);
        stand.show(Collections.singletonList(player));
    }

    @Override
    public void hideFrom(Player player) {
        if (viewers.remove(player)) stand.hide(Collections.singletonList(player));
    }

    @Override
    public void forget(Player player) {
        viewers.remove(player);
    }
}
