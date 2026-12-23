/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxcompat;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.UnsafeValues;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Simulated server built on the Bukkit interfaces. Records calls and spawned entities.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class FakeServer {

    static final int GROUND = 63;

    /** Calls by "Type.method". */
    final Map<String, Integer> calls = new TreeMap<>();
    final List<Entity> alive = new ArrayList<>();
    final Map<UUID, Set<UUID>> visible = new HashMap<>();
    final Map<UUID, Set<UUID>> hidden = new HashMap<>();
    final List<Listener> listeners = new ArrayList<>();
    final Player viewer, stranger;
    final World world;
    final Plugin plugin;
    final Set<UUID> hiddenByDefault = new HashSet<>();
    boolean chunksLoaded = true;
    int spawned;

    private final List<Task> tasks = new ArrayList<>();
    private int nextEntityId = 1;

    private final class Task {

        final Runnable action;
        final long period;
        long wait;
        boolean cancelled;

        Task(Runnable action, long wait, long period) {
            this.action = action;
            this.wait = Math.max(1, wait);
            this.period = period;
        }
    }

    FakeServer() throws Exception {
        File folder = Files.createTempDirectory("fx-compat").toFile();
        folder.deleteOnExit();
        BukkitScheduler scheduler = stub(BukkitScheduler.class, (method, args) -> switch (method.getName()) {
            case "runTaskTimer" -> schedule((Runnable) args[1], (Long) args[2], (Long) args[3]);
            case "runTaskLater" -> schedule((Runnable) args[1], (Long) args[2], 0);
            default -> null;
        });
        PluginManager manager = stub(PluginManager.class, (method, args) -> {
            if (method.getName().equals("registerEvents")) listeners.add((Listener) args[0]);
            return null;
        });
        ItemFactory items = stub(ItemFactory.class, (method, args) -> switch (method.getName()) {
            case "getItemMeta" -> meta((Material) args[0]);
            case "isApplicable" -> true;
            case "asMetaFor" -> args[0];
            case "equals" -> args.length == 1 ? null : args[0] == args[1];
            case "updateMaterial" -> args[1];
            default -> null;
        });
        UnsafeValues unsafe = stub(UnsafeValues.class, (method, args) -> {
            if (!method.getName().equals("fromLegacy")) return null;
            return method.getReturnType() == Material.class ? Material.STONE : blockData(method.getReturnType(), Material.STONE);
        });
        Server server = stub(Server.class, (method, args) -> switch (method.getName()) {
            case "getLogger" -> Logger.getLogger("fake");
            case "getName", "getVersion", "getBukkitVersion" -> "fake";
            case "getScheduler" -> scheduler;
            case "getPluginManager" -> manager;
            case "getItemFactory" -> items;
            case "getUnsafe" -> unsafe;
            case "isPrimaryThread" -> true;
            case "createBlockData" -> blockData(method.getReturnType(), (Material) args[0]);
            case "createPlayerProfile" -> profile(method.getReturnType());
            case "getRegistry" -> registry(method.getReturnType(), (Class<?>) args[0]);
            case "getWorlds" -> Collections.singletonList(world());
            case "getOnlinePlayers" -> players();
            default -> null;
        });
        Bukkit.setServer(server);

        world = stub(World.class, this::world);
        plugin = stub(Plugin.class, (method, args) -> switch (method.getName()) {
            case "getDataFolder" -> folder;
            case "getName" -> "FxCompat";
            case "getLogger" -> Logger.getLogger("FxCompat");
            case "isEnabled" -> true;
            case "getServer" -> server;
            default -> null;
        });
        Location spot = new Location(world, 0.5, GROUND + 1, 0.5);
        viewer = entity(Player.class, spot);
        stranger = entity(Player.class, spot.clone().add(2, 0, 0));
        alive.clear();
        spawned = 0;
    }

    boolean sees(Player player, Entity entity) {
        if (visible.getOrDefault(player.getUniqueId(), Collections.emptySet()).contains(entity.getUniqueId())) return true;
        return !hiddenByDefault.contains(entity.getUniqueId())
                && !hidden.getOrDefault(player.getUniqueId(), Collections.emptySet()).contains(entity.getUniqueId());
    }

    void tick() {
        for (Task task : new ArrayList<>(tasks)) {
            if (task.cancelled || --task.wait > 0) continue;
            if (task.period > 0) {
                task.wait = task.period;
            } else {
                task.cancelled = true;
            }
            task.action.run();
        }
        tasks.removeIf(task -> task.cancelled);
    }

    private BukkitTask schedule(Runnable action, long wait, long period) {
        Task task = new Task(action, wait, period);
        tasks.add(task);
        return stub(BukkitTask.class, (method, args) -> {
            if (method.getName().equals("cancel")) task.cancelled = true;
            return null;
        });
    }

    private World world() {
        return world;
    }

    private List<Player> players() {
        return Arrays.asList(viewer, stranger);
    }

    private Object world(Method method, Object[] args) {
        switch (method.getName()) {
            case "getPlayers":
                return players();
            case "getEntities":
                return new ArrayList<>(alive);
            case "getMaxHeight":
                return 256;
            case "getMinHeight":
                return -64;
            case "isChunkLoaded":
                return chunksLoaded;
            case "getName":
                return "fake";
            case "getBlockAt":
                return args.length == 3 ? block((Integer) args[0], (Integer) args[1], (Integer) args[2])
                        : block(((Location) args[0]).getBlockX(), ((Location) args[0]).getBlockY(), ((Location) args[0]).getBlockZ());
            case "spawn":
                return prepared(entity((Class<?>) args[1], (Location) args[0]), args);
            case "dropItem": {
                Item item = entity(Item.class, (Location) args[0]);
                item.setItemStack((ItemStack) args[1]);
                return prepared(item, args);
            }
            case "spawnFallingBlock":
                return entity(FallingBlock.class, (Location) args[0]);
            default:
                return null;
        }
    }

    private static Object prepared(Object entity, Object[] args) {
        Object last = args[args.length - 1];
        if (args.length < 3) return entity;
        try {
            if (last instanceof Consumer<?>) {
                Consumer.class.getMethod("accept", Object.class).invoke(last, entity);
            } else {
                Class.forName("org.bukkit.util.Consumer").getMethod("accept", Object.class).invoke(last, entity);
            }
            return entity;
        } catch (InvocationTargetException exception) {
            if (exception.getCause() instanceof RuntimeException cause) throw cause;
            throw new IllegalStateException(exception.getCause());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private Block block(int x, int y, int z) {
        Material type = y > GROUND ? Material.AIR : Material.STONE;
        return stub(Block.class, (method, args) -> switch (method.getName()) {
            case "getType" -> type;
            case "getData" -> (byte) 0;
            case "getBlockData" -> blockData(method.getReturnType(), type);
            case "getX" -> x;
            case "getY" -> y;
            case "getZ" -> z;
            case "getWorld" -> world;
            default -> null;
        });
    }

    Chunk chunk() {
        return stub(Chunk.class, (method, args) -> switch (method.getName()) {
            case "getEntities" -> alive.toArray(new Entity[0]);
            case "getWorld" -> world;
            default -> null;
        });
    }

    private <T> T entity(Class<T> type, Location at) {
        UUID id = UUID.randomUUID();
        int number = nextEntityId++;
        Location[] location = {at.clone()};
        boolean[] dead = {false};
        Map<String, Object> state = new HashMap<>();
        EntityEquipment equipment = stub(EntityEquipment.class, (method, args) -> null);
        T entity = stub(type, (method, args) -> switch (method.getName()) {
            case "getUniqueId" -> id;
            case "getEntityId" -> number;
            case "getName" -> type.getSimpleName();
            case "getLocation" -> args.length == 0 ? location[0].clone() : args[0];
            case "getWorld" -> location[0].getWorld();
            case "isOnline" -> true;
            case "isValid" -> !dead[0];
            case "isDead" -> dead[0];
            case "getEquipment" -> equipment;
            case "getFireworkMeta" -> state.getOrDefault("FireworkMeta", meta(FireworkMeta.class));
            case "teleport" -> {
                if (dead[0]) throw new IllegalStateException("teleporting a removed entity");
                location[0] = ((Location) args[0]).clone();
                yield true;
            }
            case "remove" -> {
                dead[0] = true;
                alive.removeIf(other -> other.getUniqueId().equals(id));
                yield null;
            }
            case "showEntity" -> visible.computeIfAbsent(id, ignored -> new HashSet<>()).add(((Entity) args[1]).getUniqueId());
            case "hideEntity" -> hidden.computeIfAbsent(id, ignored -> new HashSet<>()).add(((Entity) args[1]).getUniqueId());
            case "setVisibleByDefault" -> hiddenByDefault.add(id);
            case "getScoreboardTags" -> Collections.singleton(state.getOrDefault("tag", ""));
            case "addScoreboardTag" -> {
                state.put("tag", args[0]);
                yield true;
            }
            default -> {
                if (method.getName().startsWith("set") && args.length == 1) state.put(method.getName().substring(3), args[0]);
                yield method.getName().startsWith("get") && args.length == 0 ? state.get(method.getName().substring(3)) : null;
            }
        });
        if (!(entity instanceof Player)) spawned++;
        alive.add((Entity) entity);
        return entity;
    }

    private ItemMeta meta(Material material) {
        String name = material.name();
        if (name.startsWith("LEATHER_")) return meta(LeatherArmorMeta.class);
        return name.equals("PLAYER_HEAD") || name.equals("SKULL_ITEM") ? meta(SkullMeta.class) : meta(ItemMeta.class);
    }

    private <T extends ItemMeta> T meta(Class<T> type) {
        ItemMeta[] self = new ItemMeta[1];
        T meta = stub(type, (method, args) -> method.getName().equals("clone") ? self[0] : null);
        self[0] = meta;
        return meta;
    }

    private Object blockData(Class<?> type, Material material) {
        return stub(type, (method, args) -> method.getName().equals("getMaterial") ? material : null);
    }

    private Object profile(Class<?> type) {
        return stub(type, (method, args) -> method.getName().equals("getTextures") ? stub(method.getReturnType(), (inner, ignored) -> null) : null);
    }

    /** Recent APIs query the server registries while loading. */
    private Object registry(Class<?> registryType, Class<?> elementType) {
        return stub(registryType, (method, args) -> {
            String name = method.getName();
            if (!name.equals("get") && !name.equals("getOrThrow")) return null;
            if (!elementType.isInterface()) return null;
            boolean sword = String.valueOf(args[0]).contains("sword");
            if (sword && elementType.getSimpleName().equals("BlockType")) return null;
            return stub(elementType, (inner, ignored) -> switch (inner.getName()) {
                case "isOccluding", "isSolid" -> true;
                case "getKey", "getKeyOrThrow" -> args[0];
                case "getMaxStackSize" -> 64;
                default -> null;
            });
        });
    }

    interface Answer {

        Object to(Method method, Object[] args) throws Throwable;
    }

    private <T> T stub(Class<T> type, Answer answer) {
        InvocationHandler handler = (self, method, args) -> {
            if (method.getDeclaringClass() == Object.class || method.getName().equals("equals") && args.length == 1
                    || method.getName().equals("hashCode") && args.length == 0) {
                return switch (method.getName()) {
                    case "equals" -> self == args[0];
                    case "hashCode" -> System.identityHashCode(self);
                    default -> type.getSimpleName() + "@" + System.identityHashCode(self);
                };
            }
            calls.merge(type.getSimpleName() + "." + method.getName(), 1, Integer::sum);
            Object result = answer.to(method, args);
            return result == null ? empty(method.getReturnType()) : result;
        };
        return Stub.of(type, handler);
    }

    private static Object empty(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0D;
        if (type == float.class) return 0F;
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == char.class) return (char) 0;
        if (type == List.class || type == Collection.class) return Collections.emptyList();
        if (type == Set.class) return Collections.emptySet();
        if (type == Map.class) return Collections.emptyMap();
        return null;
    }
}
