package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.FakeEntity;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Criatura sem IA, som ou colisão.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class MobActor implements Actor {

    private final Effects effects;
    private final Collection<Player> viewers;
    private final FakeEntity entity;
    private boolean removed;

    /**
     * {@code null} se o tipo não for uma criatura.
     */
    static MobActor spawn(Effects effects, Location location, EntityType type) {
        FakeEntity entity = effects.platform().mob(location, type);
        if (entity == null) return null;
        MobActor actor = new MobActor(effects, effects.audience(location), entity);
        entity.show(actor.viewers);
        return actor;
    }

    /**
     * Id da entidade no cliente; {@code -1} se ela não existir agora.
     */
    public int entityId() {
        return entity.entityId();
    }

    public MobActor moveTo(Location location) {
        if (!removed) entity.move(viewers, location);
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(1);
        entity.remove(viewers);
    }
}
