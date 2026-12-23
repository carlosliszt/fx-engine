package io.github.carlosliszt.fx.platform.modern;

import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

final class ModernMob extends ModernEntity<LivingEntity> {

    private final Class<? extends LivingEntity> type;

    private ModernMob(EntityRegistry registry, Location location, Class<? extends LivingEntity> type) {
        super(registry, location);
        this.type = type;
    }

    static ModernMob create(EntityRegistry registry, Location location, EntityType type) {
        Class<?> entity = type.getEntityClass();
        if (entity == null || !type.isSpawnable() || !LivingEntity.class.isAssignableFrom(entity)
                || Player.class.isAssignableFrom(entity)) {
            return null;
        }
        return new ModernMob(registry, location, entity.asSubclass(LivingEntity.class));
    }

    @Override
    LivingEntity spawn(Location location, Consumer<LivingEntity> prepare) {
        return spawn(location, type, prepare);
    }

    private static <T extends LivingEntity> T spawn(Location location, Class<T> type, Consumer<LivingEntity> prepare) {
        return Spawner.spawn(location, type, prepare::accept);
    }

    @Override
    void configure(LivingEntity mob) {
        mob.setAI(false);
        mob.setCollidable(false);
        mob.setCanPickupItems(false);
        mob.setRemoveWhenFarAway(false);
    }
}
