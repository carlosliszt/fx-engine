/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxParticle;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.MaterialData;

import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Sends particles through the Bukkit API, with the data each version expects.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class ModernParticles {

    private static final Class<?> DUST_OPTIONS = Api.type("org.bukkit.Particle$DustOptions");
    private static final Class<?> SPELL = Api.type("org.bukkit.Particle$Spell");
    private static final Class<?> BLOCK_DATA = Api.type("org.bukkit.block.data.BlockData");
    /**
     * Since 1.21.4, the normal call only reaches 32 blocks.
     */
    private static final Api.Call FORCED = Api.method(Player.class, "spawnParticle", Particle.class, Location.class,
            int.class, double.class, double.class, double.class, double.class, Object.class, boolean.class);

    private static final Map<String, Particle> BY_NAME = new HashMap<>();

    static {
        for (Particle particle : Particle.class.getEnumConstants()) BY_NAME.put(particle.name(), particle);
    }

    private ModernParticles() {
    }

    static Particle find(FxParticle particle) {
        for (String name : particle.names()) {
            Particle found = BY_NAME.get(name);
            if (found != null) return found;
        }
        return null;
    }

    static Consumer<Player> prepare(Location location, FxParticle type, int count, float x, float y, float z,
                                    float speed, int... data) {
        Particle particle = find(type);
        if (particle == null) return null;
        Color color = count == 0 ? Color.fromRGB(channel(x), channel(y), channel(z)) : Color.WHITE;
        Optional<Object> payload = payload(particle.getDataType(), color, data);
        return payload == null ? null : send(location, particle, count, x, y, z, speed, payload.orElse(null));
    }

    static Consumer<Player> dust(Location location, Color color) {
        Particle particle = find(FxParticle.REDSTONE);
        if (DUST_OPTIONS != null) return send(location, particle, 1, 0, 0, 0, 0, create(DUST_OPTIONS, color, 1F));
        // With red at 0, the client uses the default color.
        return send(location, particle, 0, Math.max(0.001, color.getRed() / 255D), color.getGreen() / 255D, color.getBlue() / 255D, 1, null);
    }

    private static Consumer<Player> send(Location at, Particle particle, int count, double x, double y, double z,
                                         double speed, Object payload) {
        Location location = at.clone();
        if (FORCED.exists()) return player -> FORCED.on(player, particle, location, count, x, y, z, speed, payload, true);
        return player -> player.spawnParticle(particle, location, count, x, y, z, speed, payload);
    }

    private static int channel(float value) {
        return Math.round(Math.max(0F, Math.min(1F, value)) * 255F);
    }

    /**
     * {@code null} if the required data can't be created.
     */
    @SuppressWarnings("deprecation")
    private static Optional<Object> payload(Class<?> type, Color color, int[] data) {
        if (type == Void.class) return Optional.empty();
        if (type == DUST_OPTIONS) return Optional.of(create(type, color, 1F));
        if (type == SPELL) return Optional.of(create(type, color, 1F));
        if (type == Color.class) return Optional.of(color);
        if (type == Float.class) return Optional.of(1F);
        if (type == Integer.class) return Optional.of(data.length > 0 ? data[0] : 0);
        if (type == ItemStack.class) {
            return wrap(data.length == 0 ? new ItemStack(Material.STONE) : ModernBlocks.item(data[0], data.length > 1 ? data[1] : 0));
        }
        if (type == BLOCK_DATA || type == MaterialData.class) {
            Object state = ModernBlocks.state(data.length == 0 ? FxBlock.of(Material.STONE) : FxBlock.legacy(data[0] & 0xFFF, data[0] >> 12));
            return wrap(state instanceof LegacyState legacy ? new MaterialData(legacy.material(), legacy.data()) : state);
        }
        return null;
    }

    private static Optional<Object> wrap(Object value) {
        return value == null ? null : Optional.of(value);
    }

    private static Object create(Class<?> type, Color color, float value) {
        try {
            Constructor<?> constructor = type.getConstructor(Color.class, float.class);
            return constructor.newInstance(color, value);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(type.getName(), exception);
        }
    }
}
