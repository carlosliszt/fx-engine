package io.github.carlosliszt.fx.render;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import io.github.carlosliszt.fx.actor.Actor;
import net.minecraft.server.v1_8_R3.Entity;
import net.minecraft.server.v1_8_R3.EntityLiving;
import net.minecraft.server.v1_8_R3.EntityTypes;
import net.minecraft.server.v1_8_R3.MathHelper;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntity;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityHeadRotation;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityTeleport;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntityLiving;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Criatura de verdade (bruxa, morcego, zumbi...) que só existe no cliente de quem vê: sem IA, sem som e sem
 * colisão, parada até alguém mover. Desenhada pelo próprio modelo do jogo.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class MobActor implements Actor {

    private final Effects effects;
    private final Collection<Player> viewers;
    private final EntityLiving entity;
    private boolean removed;

    /**
     * {@code null} se o tipo não for uma criatura que o 1.8 saiba criar.
     */
    @SuppressWarnings("deprecation")
    static MobActor spawn(Effects effects, Location location, EntityType type) {
        Entity created = EntityTypes.a(type.getTypeId(), ((CraftWorld) location.getWorld()).getHandle());
        if (!(created instanceof EntityLiving living)) return null;
        living.setLocation(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
        living.aK = location.getYaw(); // cabeça
        living.aI = location.getYaw(); // corpo
        living.b(true); // silenciosa
        MobActor actor = new MobActor(effects, effects.audience(location), living);
        effects.sendTo(actor.viewers, new PacketPlayOutSpawnEntityLiving(living));
        return actor;
    }

    public int entityId() {
        return entity.getId();
    }

    /**
     * Move e vira (corpo e cabeça pelo yaw da posição).
     */
    public MobActor moveTo(Location location) {
        if (removed) return this;
        entity.setLocation(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
        byte yaw = (byte) MathHelper.d(location.getYaw() * 256.0F / 360.0F);
        effects.sendTo(viewers, new PacketPlayOutEntityTeleport(entity), new PacketPlayOutEntityHeadRotation(entity, yaw),
                new PacketPlayOutEntity.PacketPlayOutEntityLook(entity.getId(), yaw,
                        (byte) MathHelper.d(location.getPitch() * 256.0F / 360.0F), false));
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(1);
        effects.sendTo(viewers, new PacketPlayOutEntityDestroy(entity.getId()));
    }
}
