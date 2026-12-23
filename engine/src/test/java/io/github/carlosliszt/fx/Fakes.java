/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.backend.FxBackend;
import io.github.carlosliszt.fx.testing.Headless;
import io.github.carlosliszt.fx.timeline.Timeline;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Simulated world and player.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Fakes {

    private Fakes() {
    }

    static World world() {
        return (World) Proxy.newProxyInstance(Fakes.class.getClassLoader(), new Class<?>[]{World.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getName" -> "test";
            case "getPlayers" -> List.of();
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            case "toString" -> "FakeWorld";
            default -> defaultValue(method.getReturnType());
        });
    }

    /**
     * The 1.8.8 Player can't be proxied: it has two {@code getLastDamage()} with different return types.
     */
    static Player player(World world, Location at) {
        FxBackend chosen = FxEngine.backend();
        Headless.install();
        FxEngine.useBackend(chosen);
        Location position = at.clone();
        position.setWorld(world);
        return Headless.player(position);
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == void.class) return null;
        if (type == double.class) return 0D;
        if (type == float.class) return 0F;
        if (type == long.class) return 0L;
        return 0;
    }

    static FxAnimation animation(String id, BiConsumer<Timeline, FxContext> build, String... signals) {
        return new FxAnimation() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public void build(Timeline timeline, FxContext context) {
                build.accept(timeline, context);
            }

            @Override
            public Set<String> signals() {
                return Set.of(signals);
            }
        };
    }

    /**
     * Returns how many ticks the scene took.
     */
    static int runToEnd(Scene scene, int limit) {
        int ticks = 0;
        while (scene.update() && ticks < limit) {
            FxBudget.newTick();
            ticks++;
        }
        return ticks;
    }
}
