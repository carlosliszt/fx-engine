/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import com.github.bsideup.jabel.Desugar;
import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxBudget;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxParticle;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.FxStats;
import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.Scene;
import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.Platform;
import lombok.Getter;
import lombok.experimental.Accessors;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

/**
 * Particles, sounds and actors of an effect.
 * Inside a {@link Scene}, it follows the scene's clock and budget, and everything is removed at the end. Outside
 * one, it uses the Bukkit scheduler.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class Effects {

    /**
     * Active nights per player; the time is only restored when the last one ends.
     */
    private static final Map<UUID, Integer> NIGHTS = new HashMap<>();

    private static final double VIEW_DISTANCE = 48;
    private static final double AUDIENCE_MARGIN = 64;
    private static final double ANCHOR_RADIUS = VIEW_DISTANCE + AUDIENCE_MARGIN;

    @Desugar
    private record Audience(Location anchor, List<Player> worldPlayers, List<Player> nearAnchor) {
    }

    private final Collection<Player> viewers;
    @Getter
    @Accessors(fluent = true)
    private final Scene scene;
    private final Predicate<Player> filter;
    private final Map<World, Audience> audienceByWorld = new IdentityHashMap<>();
    private long audienceTick = Long.MIN_VALUE;
    private final Map<String, Color> colors = new HashMap<>();

    private Effects(Collection<Player> viewers, Scene scene, Predicate<Player> filter) {
        this.viewers = viewers;
        this.scene = scene;
        this.filter = filter;
    }

    /**
     * @param viewers who sees the effects; {@code null} for everyone near each effect
     */
    public static Effects of(Collection<Player> viewers) {
        return new Effects(viewers, Scene.current(), null);
    }

    public static Effects forScene(Collection<Player> viewers, Scene scene) {
        return new Effects(viewers, scene, null);
    }

    /**
     * Limits the audience to players accepted by {@code filter}. Chained filters add up.
     */
    public Effects only(Predicate<Player> filter) {
        if (filter == null) return this;
        return new Effects(viewers, scene, this.filter == null ? filter : this.filter.and(filter));
    }

    /**
     * Opposite of {@link #only}.
     */
    public Effects except(Predicate<Player> filter) {
        return filter == null ? this : only(filter.negate());
    }

    private boolean accepts(Player player) {
        return filter == null || filter.test(player);
    }

    private FxStats stats() {
        return scene == null ? null : scene.stats();
    }

    Collection<Player> audience(Location location) {
        List<Player> players = new ArrayList<>();

        if (location == null || location.getWorld() == null) {
            return players;
        }

        Collection<? extends Player> candidates = viewers != null ? viewers
                : scene == null ? location.getWorld().getPlayers() : scene.fx().audienceCandidates(location);

        for (Player player : candidates) {
            if (player.isOnline() && player.getWorld() == location.getWorld()
                    && player.getLocation().distanceSquared(location) <= VIEW_DISTANCE * VIEW_DISTANCE
                    && accepts(player)) {
                players.add(player);
            }
        }

        return players;
    }

    private List<Player> audienceCandidates(Location location) {
        long tick = FxBudget.tick();
        if (audienceTick != tick) {
            audienceTick = tick;
            audienceByWorld.clear();
        }

        World world = location.getWorld();
        Audience audience = audienceByWorld.computeIfAbsent(world, this::scanAudience);
        Location anchor = audience.anchor();
        // List already looked up for the anchor.
        if (anchor.getWorld() != world || anchor.distanceSquared(location) > AUDIENCE_MARGIN * AUDIENCE_MARGIN) {
            return audience.worldPlayers();
        }
        return audience.nearAnchor();
    }

    private Audience scanAudience(World world) {
        Location anchor = scene.context().anchor();
        List<Player> players = new ArrayList<>(world.getPlayers());
        List<Player> nearby = new ArrayList<>();
        if (anchor.getWorld() == world) {
            for (Player player : players) {
                if (player.getWorld() == world && player.getLocation().distanceSquared(anchor) <= ANCHOR_RADIUS * ANCHOR_RADIUS) {
                    nearby.add(player);
                }
            }
        }
        return new Audience(anchor, players, nearby);
    }

    public Collection<Player> viewersAt(Location location) {
        return audience(location);
    }

    Platform platform() {
        return FxEngine.platform();
    }

    private void sendParticles(Location location, Consumer<Player> particle, int cost) {
        if (particle == null) return;
        FxStats stats = stats();
        for (Player player : audience(location)) {
            if (stats != null && !stats.takeParticles(player, cost)) continue;
            particle.accept(player);
        }
    }

    boolean takeEntities(int count) {
        FxStats stats = stats();
        return stats == null || stats.takeEntities(count);
    }

    void releaseEntities(int count) {
        FxStats stats = stats();
        if (stats != null) stats.releaseEntities(count);
    }

    boolean takeBlock() {
        FxStats stats = stats();
        return stats == null || stats.takeBlock();
    }

    void releaseBlocks(int count) {
        FxStats stats = stats();
        if (stats != null) stats.releaseBlocks(count);
    }

    private <A extends Actor> A track(A actor) {
        return scene == null || actor == null ? actor : scene.track(actor, this);
    }

    public void burst(Location location, FxParticle particle, int count, float spread, float speed) {
        burst(location, particle, count, spread, spread, spread, speed);
    }

    public void burst(Location location, FxParticle particle, int count, float spreadX, float spreadY, float spreadZ, float speed, int... data) {
        if (location == null || location.getWorld() == null) return;
        sendParticles(location, platform().particle(location, particle, count, spreadX, spreadY, spreadZ, speed, data),
                Math.max(1, count));
    }

    public Color color(String key, Color fallback) {
        if (scene == null) return fallback;
        return colors.computeIfAbsent(key, ignored -> scene.params().color(key, fallback));
    }

    public Color[] colors(String key, Color[] defaults) {
        Color[] colors = new Color[defaults.length];
        for (int index = 0; index < defaults.length; index++) {
            colors[index] = color(key + "-" + (index + 1), defaults[index]);
        }
        return colors;
    }

    public void dust(Location location, Color color) {
        if (location == null || location.getWorld() == null) return;
        sendParticles(location, platform().dust(location, color), 1);
    }

    public void ring(Location center, double radius, int points, FxParticle particle) {
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            burst(center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), particle, 1, 0F, 0F);
        }
    }

    /**
     * One point every {@code spacing} blocks.
     */
    public void dustLine(Location from, Location to, double spacing, Color color) {
        if (from == null || to == null) return;
        double length = from.distance(to);
        int points = Math.max(1, (int) Math.ceil(length / Math.max(0.05, spacing)));
        for (int i = 0; i <= points; i++) {
            double t = i / (double) points;
            dust(new Location(from.getWorld(), from.getX() + (to.getX() - from.getX()) * t,
                    from.getY() + (to.getY() - from.getY()) * t, from.getZ() + (to.getZ() - from.getZ()) * t), color);
        }
    }

    public void dustPath(World world, List<Vector> points, double spacing, Color color) {
        for (int i = 1; i < points.size(); i++) {
            dustLine(points.get(i - 1).toLocation(world), points.get(i).toLocation(world), spacing, color);
        }
    }

    public void dustRing(Location center, double radius, int points, Color color) {
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            dust(center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), color);
        }
    }

    /**
     * Block animation, such as a chest lid ({@code action = 1}, {@code value = 1} opens it). Outside 1.8, it only
     * works on real chests, since 1.16, and everyone sees it.
     */
    public void blockAction(Location location, Material block, int action, int value) {
        if (location == null || location.getWorld() == null) return;
        platform().blockAction(audience(location), location, block, action, value);
    }

    /**
     * Names change between versions; prefer {@link FxSound}.
     */
    public void sound(Location location, Sound sound, float volume, float pitch) {
        eachListener(location, player -> FxEngine.backend().sound(player, location, sound, volume, pitch));
    }

    public void sound(Location location, FxSound sound, float volume, float pitch) {
        String key = platform().soundKey(sound);
        eachListener(location, player -> FxEngine.backend().sound(player, location, key, volume, pitch));
    }

    private void eachListener(Location location, Consumer<Player> play) {
        FxStats stats = stats();
        for (Player player : audience(location)) {
            play.accept(player);
            if (stats != null) stats.countSound();
        }
    }

    public void lightning(Location location) {
        if (location == null || location.getWorld() == null) return;

        // Bukkit lightning is visible to everyone.
        if (viewers == null && filter == null) {
            location.getWorld().strikeLightningEffect(location);
            return;
        }

        platform().lightning(audience(location), location);
        sound(location, FxSound.THUNDER, 1F, 1F);
    }

    public void firework(Location location, FireworkEffect effect) {
        if (location == null || location.getWorld() == null) return;

        platform().firework(viewers == null && filter == null ? null : audience(location), location, effect);
    }

    public static FireworkEffect fireworkEffect(Color color, FireworkEffect.Type type) {
        return FireworkEffect.builder().with(type).withColor(color).withFade(Color.WHITE).trail(true).flicker(true).build();
    }

    /**
     * Turns the audience's time to night and restores it later.
     */
    public void night(Location location, int durationTicks) {
        if (location == null || location.getWorld() == null) return;
        World world = location.getWorld();
        // The server sends the time again every second, hence setPlayerTime.
        List<Player> players = new ArrayList<>(viewersAt(location));
        for (Player player : players) {
            if (NIGHTS.merge(player.getUniqueId(), 1, Integer::sum) == 1) player.setPlayerTime(18000L, false);
        }
        platform().syncTime(players, world, 18000L);

        Actor restore = new Actor() {
            boolean done;

            @Override
            public void despawn() {
                if (done) return;
                done = true;
                for (Player player : players) {
                    Integer left = NIGHTS.computeIfPresent(player.getUniqueId(), (id, count) -> count <= 1 ? null : count - 1);
                    if (left == null && player.isOnline()) player.resetPlayerTime();
                }
            }
        };
        track(restore);
        later(Math.max(1, durationTicks), restore::despawn);
    }

    /**
     * {@code null} without a victim or budget.
     */
    public Corpse corpse(FxVictim victim, Location location, Color teamColor, int durationTicks) {
        if (victim == null || location == null || location.getWorld() == null || !takeEntities(1)) {
            return null;
        }
        Corpse corpse = track(Corpse.spawn(this, victim, location, teamColor));
        later(Math.max(1, durationTicks), corpse::remove);
        return corpse;
    }

    /**
     * {@code null} if over the entity limit.
     */
    public HeadModel heads(Location anchor, Location center, String texture, double[][] offsets) {
        if (anchor == null || anchor.getWorld() == null || center == null || center.getWorld() == null
                || !takeEntities(offsets.length)) {
            return null;
        }
        return track(HeadModel.spawn(this, anchor, center, platform().skull(texture), offsets));
    }

    /**
     * Cubes with {@link HeadModel#CUBE} long edges. {@code null} if over the entity limit or if the block
     * doesn't exist.
     */
    public HeadModel cubes(Location anchor, Location center, FxBlock block, double[][] offsets) {
        if (anchor == null || anchor.getWorld() == null || center == null || center.getWorld() == null) return null;
        ItemStack item = platform().blockItem(block);
        if (item == null || !takeEntities(offsets.length)) return null;
        return track(HeadModel.spawn(this, anchor, center, item, offsets));
    }

    public HeadModel cubes(Location anchor, Location center, int id, int data, double[][] offsets) {
        return cubes(anchor, center, FxBlock.legacy(id, data), offsets);
    }

    public StandActor stand(Location location) {
        return stand(location, location);
    }

    /**
     * The audience is based on {@code audienceAt}, not on the stand's position.
     */
    public StandActor stand(Location location, Location audienceAt) {
        if (location == null || location.getWorld() == null || audienceAt == null || !takeEntities(1)) return null;
        return track(StandActor.spawn(this, location, audienceAt));
    }

    /**
     * {@code null} if the type isn't a creature.
     */
    public MobActor mob(Location location, EntityType type) {
        if (location == null || location.getWorld() == null || type == null || !takeEntities(1)) return null;
        MobActor actor = MobActor.spawn(this, location, type);
        if (actor == null) {
            releaseEntities(1);
            return null;
        }
        return track(actor);
    }

    public ItemActor item(Location location, ItemStack item) {
        if (location == null || location.getWorld() == null || item == null || !takeEntities(ItemActor.ENTITIES)) return null;
        return track(ItemActor.spawn(this, location, item));
    }

    /**
     * {@code base} is the center of the bottom face.
     */
    public BlockActor block(Location base, FxBlock look) {
        if (base == null || base.getWorld() == null || platform().blockState(look) == null || !takeEntities(BlockActor.ENTITIES)) {
            return null;
        }
        return track(BlockActor.spawn(this, base, look));
    }

    public BlockActor block(Location base, int id, int data) {
        return id <= 0 ? null : block(base, FxBlock.legacy(id, data));
    }

    /**
     * The first line is at the top.
     */
    public Hologram hologram(Location location, String... lines) {
        if (location == null || location.getWorld() == null || !takeEntities(Math.max(1, lines.length))) return null;
        return track(Hologram.spawn(this, location, lines));
    }

    public FakeBlocks fakeBlocks(World world) {
        return track(new FakeBlocks(this, world, () -> {
            List<Player> players = viewers != null ? new ArrayList<>(viewers) : new ArrayList<>(world.getPlayers());
            if (filter != null) players.removeIf(player -> !filter.test(player));
            return players;
        }));
    }

    /**
     * Stops when {@code step} returns {@code false} or the duration is over.
     */
    public void repeat(int period, int durationTicks, IntPredicate step) {
        if (scene != null) {
            scene.ticker(period, durationTicks, step);
            return;
        }
        new BukkitRunnable() {
            int index = 0;

            @Override
            public void run() {
                if (index * period >= durationTicks || !step.test(index++)) {
                    cancel();
                }
            }
        }.runTaskTimer(FxEngine.plugin(), 0L, Math.max(1, period));
    }

    public void later(int ticks, Runnable action) {
        if (scene != null) {
            scene.later(ticks, action);
            return;
        }
        Bukkit.getScheduler().runTaskLater(FxEngine.plugin(), action, Math.max(1, ticks));
    }
}
