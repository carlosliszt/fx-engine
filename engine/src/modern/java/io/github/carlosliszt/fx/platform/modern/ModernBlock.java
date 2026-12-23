/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.util.Collection;
import java.util.function.Consumer;

/**
 * Block display since 1.19.4; falling block before that.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ModernBlock extends ModernEntity<Entity> {

    private static final Class<?> BLOCK_DATA = Api.type("org.bukkit.block.data.BlockData");
    private static final Class<?> DISPLAY = Api.type("org.bukkit.entity.BlockDisplay");
    private static final Class<?> TRANSFORMATION = Api.type("org.bukkit.util.Transformation");
    private static final Api.Call SET_BLOCK = Api.method(DISPLAY, "setBlock", BLOCK_DATA);
    private static final Api.Call SET_TRANSFORMATION = Api.method(DISPLAY, "setTransformation", TRANSFORMATION);
    private static final Api.Call SET_TELEPORT_DURATION = Api.method(DISPLAY, "setTeleportDuration", int.class);
    private static final Api.Call SPAWN_FALLING = Api.method(World.class, "spawnFallingBlock", Location.class, BLOCK_DATA);
    private static final Api.Call SPAWN_FALLING_LEGACY = Api.method(World.class, "spawnFallingBlock", Location.class, Material.class, byte.class);

    private final Object state;

    ModernBlock(EntityRegistry registry, Location base, Object state) {
        super(registry, upright(base));
        this.state = state;
    }

    private static Location upright(Location location) {
        return new Location(location.getWorld(), location.getX(), location.getY(), location.getZ());
    }

    @Override
    public void move(Collection<Player> viewers, Location location) {
        super.move(viewers, upright(location));
    }

    @Override
    Entity spawn(Location location, Consumer<Entity> prepare) {
        if (DISPLAY != null) return Spawner.spawn(location, DISPLAY.asSubclass(Entity.class), prepare::accept);
        Entity block = (Entity) (state instanceof LegacyState legacy
                ? SPAWN_FALLING_LEGACY.on(location.getWorld(), location, legacy.material(), legacy.data())
                : SPAWN_FALLING.on(location.getWorld(), location, state));
        prepare.accept(block);
        return block;
    }

    @Override
    void configure(Entity block) {
        if (block instanceof FallingBlock falling) {
            falling.setDropItem(false);
            falling.setHurtEntities(false);
            maintain(block);
            return;
        }
        SET_BLOCK.on(block, state);
        // The display's origin is the corner of the block.
        SET_TRANSFORMATION.on(block, translation(-0.5F, 0F, -0.5F));
        SET_TELEPORT_DURATION.on(block, 2);
    }

    /**
     * JOML only exists on servers with displays.
     */
    private static Object translation(float x, float y, float z) {
        try {
            for (Constructor<?> constructor : TRANSFORMATION.getConstructors()) {
                Class<?>[] types = constructor.getParameterTypes();
                if (types.length != 4 || !types[1].getSimpleName().equals("Quaternionf")) continue;
                Constructor<?> vector = types[0].getConstructor(float.class, float.class, float.class);
                Constructor<?> rotation = types[1].getConstructor();
                return constructor.newInstance(vector.newInstance(x, y, z), rotation.newInstance(),
                        vector.newInstance(1F, 1F, 1F), rotation.newInstance());
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
        throw new IllegalStateException("org.bukkit.util.Transformation has changed");
    }

    @Override
    void maintain(Entity block) {
        if (!(block instanceof FallingBlock)) return;
        // Falling blocks disappear after 30 seconds.
        block.setTicksLived(1);
        hold(block);
    }
}
