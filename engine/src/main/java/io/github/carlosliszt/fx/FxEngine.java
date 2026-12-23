/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.backend.FxBackend;
import io.github.carlosliszt.fx.platform.Platform;
import io.github.carlosliszt.fx.platform.Platforms;
import io.github.carlosliszt.fx.render.PersistentActors;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;

/**
 * Runs the scenes, updating them once per server tick.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class FxEngine implements Listener {

    private static final Map<String, FxAnimation> REGISTRY = new LinkedHashMap<>();
    private static FxEngine instance;
    private static Plugin plugin;
    private static Platform platform;
    private static FxBackend backend;
    private static Consumer<Throwable> errorListener;

    private final List<Scene> scenes = new ArrayList<>();
    private BukkitTask task;
    private int ticks;

    private FxEngine() {
        Bukkit.getPluginManager().registerEvents(this, plugin());
    }

    /**
     * Must be called once, in {@code onEnable}.
     */
    public static void init(Plugin owner) {
        plugin = owner;
        platform().start(owner);
        FxConfig.load(new File(owner.getDataFolder(), "fx.yml"));
    }

    public static Plugin plugin() {
        if (plugin == null) throw new IllegalStateException("FxEngine.init(plugin) was not called");
        return plugin;
    }

    public static Platform platform() {
        if (platform == null) platform = Platforms.detect();
        return platform;
    }

    public static FxBackend backend() {
        if (backend == null) backend = platform().createBackend();
        return backend;
    }

    /**
     * {@code null} restores the platform backend.
     */
    public static void useBackend(FxBackend replacement) {
        backend = replacement;
    }

    /**
     * Receives exceptions thrown by effects, in addition to the log.
     */
    public static void onError(Consumer<Throwable> listener) {
        errorListener = listener;
    }

    public static void log(Throwable throwable) {
        if (errorListener != null) {
            errorListener.accept(throwable);
            return;
        }
        if (plugin != null) {
            plugin.getLogger().log(Level.SEVERE, "[fx] error in an effect", throwable);
        } else {
            throwable.printStackTrace();
        }
    }

    public static synchronized FxEngine getInstance() {
        if (instance == null) instance = new FxEngine();
        return instance;
    }

    public static void register(FxAnimation... animations) {
        for (FxAnimation animation : animations) {
            REGISTRY.put(animation.id().toLowerCase(), animation);
        }
    }

    public static FxAnimation get(String id) {
        return id == null ? null : REGISTRY.get(id.toLowerCase());
    }

    public static Collection<String> ids() {
        return Collections.unmodifiableSet(REGISTRY.keySet());
    }

    /**
     * Tick 0 runs inside this call.
     */
    public Scene play(FxAnimation animation, FxContext context) {
        Scene scene = new Scene(animation, context);
        try {
            scene.build();
        } catch (Throwable throwable) {
            log(throwable);
            scene.stop();
            return scene;
        }
        if (scene.update()) {
            scenes.add(scene);
            start();
        }
        return scene;
    }

    public List<Scene> scenes() {
        return Collections.unmodifiableList(scenes);
    }

    public void stop(Predicate<Scene> filter) {
        for (Scene scene : new ArrayList<>(scenes)) {
            if (filter.test(scene)) scene.stop();
        }
        scenes.removeIf(Scene::isStopped);
    }

    public void stopAll() {
        stop(scene -> true);
    }

    private void start() {
        if (task != null) return;
        task = Bukkit.getScheduler().runTaskTimer(plugin(), this::tick, 1L, 1L);
    }

    /**
     * Stops every scene.
     */
    public static void shutdown() {
        if (instance != null) {
            instance.stopAll();
            PersistentActors.clear();
            if (instance.task != null) {
                instance.task.cancel();
                instance.task = null;
            }
        }
        if (platform != null) platform.close();
    }

    private void tick() {
        FxBudget.newTick();
        platform().tick();
        for (Scene scene : new ArrayList<>(scenes)) {
            if (!scene.update()) scenes.remove(scene);
        }
        if (++ticks % 10 == 0) PersistentActors.refresh();
        if (scenes.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        stop(scene -> scene.world() == event.getWorld());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        PersistentActors.forget(player);
        // Nobody sees the scene anymore.
        stop(scene -> scene.context().viewers() != null && scene.context().viewers().stream().allMatch(viewer -> viewer == player));
    }

    /* The client lost the fake entities: the next refresh sends the persistent actors again. */

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        PersistentActors.forget(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangeWorld(PlayerChangedWorldEvent event) {
        PersistentActors.forget(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        // The client discards entities when changing chunks.
        if (event.getFrom().getWorld() != event.getTo().getWorld()
                || event.getFrom().distanceSquared(event.getTo()) > 64 * 64) {
            PersistentActors.forget(event.getPlayer());
        }
    }
}
