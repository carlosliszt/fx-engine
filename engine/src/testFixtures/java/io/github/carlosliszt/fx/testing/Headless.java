/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.testing;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxBudget;
import io.github.carlosliszt.fx.FxConfig;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxStats;
import io.github.carlosliszt.fx.Scene;
import io.github.carlosliszt.fx.backend.RecordingBackend;
import net.minecraft.server.v1_8_R3.DispenserRegistry;
import net.minecraft.server.v1_8_R3.WorldServer;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * Runs effects without a server, on a stone island, with the {@link RecordingBackend}. Call {@link #install()}
 * before {@link #run}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Headless {

    public static final int GROUND = 63;
    public static final int ISLAND = 24;
    public static final int DEPTH = 6;

    private static RecordingBackend backend;

    private Headless() {
    }

    public static synchronized RecordingBackend install() {
        if (backend == null) {
            backend = new RecordingBackend();
            if (Bukkit.getServer() == null) Bukkit.setServer(HeadlessServer.create());
            // WorldServer depends on the block and item registries.
            DispenserRegistry.c();
        }
        backend.clear();
        FxEngine.useBackend(backend);
        FxConfig.load(null);
        return backend;
    }

    /**
     * @param ticks    server ticks the scene took
     * @param finished {@code true} if the scene ended within the limit
     * @param errors   exceptions thrown by the effect (the engine catches them and stops the scene)
     */
    public record Run(int ticks, boolean finished, List<Throwable> errors, FxStats stats, long packets) {
    }

    /**
     * Stops the scene if it exceeds {@code limit} ticks.
     */
    public static Run run(FxAnimation animation, FxContext context, int limit) {
        return run(animation, context, limit, tick -> {});
    }

    public static Run run(FxAnimation animation, FxContext context, int limit, IntConsumer afterTick) {
        List<Throwable> errors = new ArrayList<>();
        FxEngine.onError(errors::add);
        long before = backend == null ? 0 : backend.sent().size();
        Scene scene = new Scene(animation, context);
        int ticks = 0;
        try {
            try {
                scene.build();
            } catch (Throwable throwable) {
                errors.add(throwable);
                scene.stop();
            }
            FxBudget.newTick();
            boolean running = !scene.isStopped() && scene.update();
            afterTick.accept(ticks);
            while (running && ticks < limit) {
                FxBudget.newTick();
                ticks++;
                running = scene.update();
                afterTick.accept(ticks);
            }
            boolean finished = !running;
            if (!finished) {
                scene.stop();
                afterTick.accept(ticks + 1);
            }
            long packets = backend == null ? 0 : backend.sent().size() - before;
            return new Run(ticks, finished, errors, scene.stats(), packets);
        } finally {
            FxEngine.onError(null);
        }
    }

    public static World world() {
        try {
            HeadlessWorld world = (HeadlessWorld) allocate(HeadlessWorld.class);
            world.handle = HeadlessWorldServer.create();
            world.players = List.of();
            world.id = UUID.randomUUID();
            return world;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("could not create the headless world", exception);
        }
    }

    public static void worldPlayers(World world, List<Player> players) {
        ((HeadlessWorld) world).players = List.copyOf(players);
    }

    public static int playerQueries(World world) {
        return ((HeadlessWorld) world).playerQueries;
    }

    /**
     * Only implements what the effects use.
     */
    static final class HeadlessWorld extends CraftWorld {

        WorldServer handle;
        UUID id;
        List<Player> players;
        int playerQueries;

        private HeadlessWorld() {
            super(null, null, null);
        }

        @Override
        public WorldServer getHandle() {
            return handle;
        }

        @Override
        public Block getBlockAt(int x, int y, int z) {
            return block(this, x, y, z);
        }

        @Override
        public Block getBlockAt(Location location) {
            return getBlockAt(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        }

        @Override
        public int getHighestBlockYAt(int x, int z) {
            return onIsland(x, z) ? GROUND + 1 : 0;
        }

        @Override
        public int getHighestBlockYAt(Location location) {
            return getHighestBlockYAt(location.getBlockX(), location.getBlockZ());
        }

        @Override
        public Block getHighestBlockAt(int x, int z) {
            return getBlockAt(x, getHighestBlockYAt(x, z), z);
        }

        @Override
        public Block getHighestBlockAt(Location location) {
            return getHighestBlockAt(location.getBlockX(), location.getBlockZ());
        }

        @Override
        public boolean isChunkLoaded(int x, int z) {
            return true;
        }

        @Override
        public Chunk getChunkAt(int x, int z) {
            // Forces blocks to be sent one by one.
            throw new UnsupportedOperationException("the headless world has no chunks");
        }

        @Override
        public String getName() {
            return "headless";
        }

        @Override
        public UUID getUID() {
            return id;
        }

        @Override
        public Environment getEnvironment() {
            return Environment.NORMAL;
        }

        @Override
        public int getMaxHeight() {
            return 256;
        }

        @Override
        public int getSeaLevel() {
            return 64;
        }

        @Override
        public long getTime() {
            return 6000;
        }

        @Override
        public long getFullTime() {
            return 6000;
        }

        @Override
        public List<Player> getPlayers() {
            playerQueries++;
            return players;
        }

        @Override
        public List<Entity> getEntities() {
            return List.of();
        }

        @Override
        public Collection<Entity> getNearbyEntities(Location location, double x, double y, double z) {
            return List.of();
        }

        @Override
        public boolean equals(Object other) {
            return this == other;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }

        @Override
        public String toString() {
            return "HeadlessWorld";
        }
    }

    private static boolean onIsland(int x, int z) {
        return Math.abs(x) <= ISLAND && Math.abs(z) <= ISLAND;
    }

    static Material typeAt(int x, int y, int z) {
        if (y > GROUND || y <= GROUND - DEPTH || !onIsland(x, z)) return Material.AIR;
        return y == GROUND ? Material.GRASS : Material.STONE;
    }

    private static Block block(World world, int x, int y, int z) {
        Material type = typeAt(x, y, z);
        return (Block) Proxy.newProxyInstance(Headless.class.getClassLoader(), new Class<?>[]{Block.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getType" -> type;
            case "getTypeId" -> type.getId();
            case "getData" -> (byte) 0;
            case "getX" -> x;
            case "getY" -> y;
            case "getZ" -> z;
            case "getWorld" -> world;
            case "getLocation" -> {
                if (args == null || args.length == 0) yield new Location(world, x, y, z);
                Location target = (Location) args[0];
                if (target != null) {
                    target.setWorld(world);
                    target.setX(x);
                    target.setY(y);
                    target.setZ(z);
                    target.setYaw(0);
                    target.setPitch(0);
                }
                yield target;
            }
            case "getRelative" -> relative(world, x, y, z, args);
            case "isEmpty" -> type == Material.AIR;
            case "isLiquid" -> false;
            case "getLightLevel", "getLightFromSky" -> (byte) 15;
            case "getLightFromBlocks" -> (byte) 0;
            case "getBiome" -> Biome.PLAINS;
            case "hashCode" -> ((x * 31) + y) * 31 + z;
            case "equals" -> args[0] instanceof Block other && other.getWorld() == world && other.getX() == x
                    && other.getY() == y && other.getZ() == z;
            case "toString" -> "Block(" + type + " " + x + "," + y + "," + z + ")";
            default -> defaultValue(method);
        });
    }

    private static Block relative(World world, int x, int y, int z, Object[] args) {
        if (args[0] instanceof BlockFace face) {
            int distance = args.length > 1 ? (int) args[1] : 1;
            return block(world, x + face.getModX() * distance, y + face.getModY() * distance, z + face.getModZ() * distance);
        }
        return block(world, x + (int) args[0], y + (int) args[1], z + (int) args[2]);
    }

    public static Player player(Location at) {
        return HeadlessPlayer.create(at);
    }

    static Object defaultValue(Method method) {
        Class<?> type = method.getReturnType();
        if (type == List.class || type == Collection.class) return List.of();
        if (type == Set.class) return Set.of();
        if (type == Map.class) return Map.of();
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == void.class) return null;
        if (type == double.class) return 0D;
        if (type == float.class) return 0F;
        if (type == long.class) return 0L;
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == char.class) return (char) 0;
        return 0;
    }

    /**
     * Creates an instance without calling the constructor.
     */
    public static Object blank(Class<?> type) {
        try {
            return allocate(type);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    static Object allocate(Class<?> type) throws ReflectiveOperationException {
        Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type);
    }

    static void set(Class<?> owner, Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

}
