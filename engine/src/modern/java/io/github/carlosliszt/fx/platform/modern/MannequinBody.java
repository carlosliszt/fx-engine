/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.platform.FakeBody;
import io.github.carlosliszt.fx.render.StandActor;
import org.bukkit.EntityEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.function.Consumer;

/**
 * Uses the mannequin, available since 1.21.9.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class MannequinBody extends ModernEntity<LivingEntity> implements FakeBody {

    private static final Class<?> MANNEQUIN = Api.type("org.bukkit.entity.Mannequin");
    private static final Class<?> POSE = Api.type("org.bukkit.entity.Pose");
    private static final Api.Call SET_PROFILE = Api.method(MANNEQUIN, "setPlayerProfile", Api.type("org.bukkit.profile.PlayerProfile"));
    private static final Api.Call SET_POSE = Api.method(MANNEQUIN, "setPose", POSE);
    private static final Api.Call SET_IMMOVABLE = Api.method(MANNEQUIN, "setImmovable", boolean.class);
    private static final Api.Call HIDE_DESCRIPTION = Api.method(MANNEQUIN, "setHideDescription", boolean.class);
    private static final Api.Call HURT = Api.method(LivingEntity.class, "playHurtAnimation", float.class);
    private static final Api.Call SWING = Api.method(LivingEntity.class, "swingMainHand");
    private static final Api.Call FIRE = Api.method(Entity.class, "setVisualFire", boolean.class);

    private final FxVictim victim;
    private final ItemStack[] equipment = new ItemStack[5];
    private Location feet;
    private boolean asleep, burning;

    MannequinBody(EntityRegistry registry, Location location, FxVictim victim, ItemStack[] armor) {
        super(registry, location);
        this.victim = victim;
        this.feet = location.clone();
        System.arraycopy(armor, 0, equipment, 0, Math.min(4, armor.length));
        equipment[4] = victim.hand();
    }

    static boolean available() {
        return SET_PROFILE.exists() && ModernSkins.hasProfiles();
    }

    @Override
    LivingEntity spawn(Location location, Consumer<LivingEntity> prepare) {
        return Spawner.spawn(location, MANNEQUIN.asSubclass(LivingEntity.class), prepare::accept);
    }

    @Override
    void configure(LivingEntity body) {
        if (victim.skin() != null) SET_PROFILE.on(body, ModernSkins.profile(victim.skin().value()));
        HIDE_DESCRIPTION.on(body, true);
        SET_IMMOVABLE.on(body, true);
        body.setCollidable(false);
        boolean named = !victim.nameTag().isEmpty();
        body.setCustomName(named ? victim.nameTag() : null);
        body.setCustomNameVisible(named);
        dress(body);
        if (asleep) SET_POSE.on(body, pose("SLEEPING"));
        if (burning) FIRE.on(body, true);
    }

    private void dress(LivingEntity body) {
        StandActor.Slot[] slots = {StandActor.Slot.BOOTS, StandActor.Slot.LEGGINGS, StandActor.Slot.CHESTPLATE,
                StandActor.Slot.HELMET, StandActor.Slot.HAND};
        for (int i = 0; i < slots.length; i++) ModernStand.equip(body.getEquipment(), slots[i], equipment[i]);
    }

    private static Object pose(String name) {
        for (Object pose : POSE.getEnumConstants()) {
            if (((Enum<?>) pose).name().equals(name)) return pose;
        }
        throw new IllegalStateException("pose " + name);
    }

    @Override
    public void unlist(Collection<Player> viewers) {
    }

    @Override
    public void helmet(Collection<Player> viewers, Material material) {
        equipment[3] = new ItemStack(material);
        update(this::dress);
    }

    @Override
    public void hurt(Collection<Player> viewers) {
        update(body -> HURT.on(body, 0F));
    }

    @Override
    public void swing(Collection<Player> viewers) {
        update(SWING::on);
    }

    @Override
    public void fall(Collection<Player> viewers) {
        // The equipment doesn't follow the animation.
        for (int i = 0; i < equipment.length; i++) equipment[i] = null;
        update(body -> {
            dress(body);
            body.playEffect(EntityEffect.DEATH);
        });
    }

    @Override
    public void sleep(Collection<Player> viewers) {
        asleep = true;
        update(body -> SET_POSE.on(body, pose("SLEEPING")));
        move(viewers, feet);
    }

    @Override
    public void move(Collection<Player> viewers, Location location) {
        feet = location.clone();
        Location target = feet.clone();
        // Without a bed, the body lies along its yaw.
        if (asleep) target.setYaw(90 - Math.round(feet.getYaw() / 90) * 90);
        super.move(viewers, target);
    }

    @Override
    public void ignite(Collection<Player> viewers) {
        burning = true;
        update(body -> FIRE.on(body, true));
    }
}
