/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.platform.FakeBody;
import io.github.carlosliszt.fx.platform.FakeStand;
import io.github.carlosliszt.fx.render.StandActor;
import org.bukkit.EntityEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.Collections;

/**
 * Armor stand with the victim's head, used up to 1.21.8. Disappears when falling and sits down to sleep.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class StandBody implements FakeBody {

    private static final double SEAT = 0.6;

    private final ModernStand stand;
    private Location feet;
    private boolean asleep, raised;

    StandBody(EntityRegistry registry, Location location, FxVictim victim, ItemStack[] armor) {
        feet = location.clone();
        stand = new ModernStand(registry, location);
        Collection<Player> nobody = Collections.emptyList();
        stand.flag(nobody, FakeStand.Flag.VISIBLE, true);
        stand.flag(nobody, FakeStand.Flag.ARMS, true);
        stand.flag(nobody, FakeStand.Flag.BASE_PLATE, false);
        StandActor.Slot[] slots = {StandActor.Slot.BOOTS, StandActor.Slot.LEGGINGS, StandActor.Slot.CHESTPLATE, StandActor.Slot.HELMET};
        for (int i = 0; i < slots.length && i < armor.length; i++) stand.equip(nobody, slots[i], armor[i]);
        if (victim.skin() != null) stand.equip(nobody, StandActor.Slot.HELMET, ModernSkins.skull(victim.skin().value()));
        stand.equip(nobody, StandActor.Slot.HAND, victim.hand());
        stand.name(nobody, victim.nameTag());
    }

    @Override
    public int entityId() {
        return stand.entityId();
    }

    @Override
    public Location location() {
        return feet.clone();
    }

    @Override
    public void show(Collection<Player> players) {
        stand.show(players);
    }

    @Override
    public void hide(Collection<Player> players) {
        stand.hide(players);
    }

    @Override
    public void move(Collection<Player> viewers, Location location) {
        feet = location.clone();
        stand.move(viewers, asleep ? feet.clone().subtract(0, SEAT, 0) : feet);
    }

    @Override
    public void remove(Collection<Player> viewers) {
        stand.remove(viewers);
    }

    @Override
    public void unlist(Collection<Player> viewers) {
    }

    @Override
    public void helmet(Collection<Player> viewers, Material material) {
        stand.equip(viewers, StandActor.Slot.HELMET, new ItemStack(material));
    }

    @Override
    public void hurt(Collection<Player> viewers) {
        stand.update(entity -> entity.playEffect(EntityEffect.HURT));
    }

    /**
     * Alternates the arm pose.
     */
    @Override
    public void swing(Collection<Player> viewers) {
        raised = !raised;
        stand.pose(viewers, StandActor.Part.RIGHT_ARM, raised ? -80 : -15, 0, raised ? 0 : 10);
    }

    @Override
    public void fall(Collection<Player> viewers) {
        stand.flag(viewers, FakeStand.Flag.VISIBLE, false);
        for (StandActor.Slot slot : StandActor.Slot.values()) stand.equip(viewers, slot, null);
        stand.name(viewers, null);
    }

    @Override
    public void sleep(Collection<Player> viewers) {
        asleep = true;
        stand.pose(viewers, StandActor.Part.HEAD, 30, 0, 0);
        stand.pose(viewers, StandActor.Part.LEFT_LEG, -90, -8, 0);
        stand.pose(viewers, StandActor.Part.RIGHT_LEG, -90, 8, 0);
        move(viewers, feet);
    }

    @Override
    public void ignite(Collection<Player> viewers) {
        stand.update((ArmorStand entity) -> entity.setFireTicks(Integer.MAX_VALUE));
    }
}
