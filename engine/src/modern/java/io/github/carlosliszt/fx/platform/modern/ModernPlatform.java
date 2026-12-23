/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxParticle;
import io.github.carlosliszt.fx.FxSkin;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.backend.FxBackend;
import io.github.carlosliszt.fx.math.Shapes;
import io.github.carlosliszt.fx.platform.FakeBody;
import io.github.carlosliszt.fx.platform.FakeEntity;
import io.github.carlosliszt.fx.platform.FakeItem;
import io.github.carlosliszt.fx.platform.FakeStand;
import io.github.carlosliszt.fx.platform.Platform;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.EntityEffect;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Bukkit API implementation, for 1.9 and later.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class ModernPlatform implements Platform {

    private static final Api.Call MIN_HEIGHT = Api.method(World.class, "getMinHeight");
    private static final Class<?> LIDDED = Api.type("org.bukkit.block.Lidded");
    private static final Api.Call OPEN = Api.method(LIDDED, "open");
    private static final Api.Call CLOSE = Api.method(LIDDED, "close");

    private static final int KEEP_EVERY = 10;
    private static final int BOLT_HEIGHT = 24;

    private final EntityRegistry registry = new EntityRegistry();
    private final Random random = new Random();
    private int ticks;

    @Override
    public FxBackend createBackend() {
        return (player, packet) -> {
            throw new UnsupportedOperationException("packets are not available on this server version");
        };
    }

    @Override
    public void start(Plugin plugin) {
        registry.start(plugin);
        Bukkit.getPluginManager().registerEvents(new EntityGuard(registry), plugin);
    }

    @Override
    public void tick() {
        // On 1.9, items and blocks ignore setGravity.
        if (++ticks % (ModernEntity.GRAVITY.exists() ? KEEP_EVERY : 1) == 0) registry.keep();
    }

    @Override
    public void close() {
        registry.clear();
    }

    @Override
    public FxSkin skin(Player player) {
        return ModernSkins.of(player);
    }

    @Override
    public Consumer<Player> particle(Location location, FxParticle particle, int count, float spreadX, float spreadY,
                                     float spreadZ, float speed, int... data) {
        return ModernParticles.prepare(location, particle, count, spreadX, spreadY, spreadZ, speed, data);
    }

    @Override
    public Consumer<Player> dust(Location location, Color color) {
        return ModernParticles.dust(location, color);
    }

    @Override
    public String soundKey(FxSound sound) {
        return ModernBlocks.FLATTENED ? sound.modern() : sound.middle();
    }

    /**
     * The API only animates real blocks.
     */
    @Override
    public void blockAction(Collection<Player> viewers, Location location, Material block, int action, int value) {
        if (action != 1 || !OPEN.exists()) return;
        BlockState state = location.getBlock().getState();
        if (LIDDED.isInstance(state)) (value > 0 ? OPEN : CLOSE).on(state);
    }

    /**
     * Real lightning would be visible to everyone.
     */
    @Override
    public void lightning(Collection<Player> viewers, Location location) {
        Vector ground = location.toVector();
        List<Vector> points = Shapes.bolt(ground.clone().add(new Vector(0, BOLT_HEIGHT, 0)), ground, 8, 1.2, random);
        for (int i = 1; i < points.size(); i++) {
            Vector from = points.get(i - 1), step = points.get(i).clone().subtract(from);
            int dots = Math.max(1, (int) Math.ceil(step.length() / 0.3));
            for (int dot = 0; dot < dots; dot++) {
                Vector at = from.clone().add(step.clone().multiply(dot / (double) dots));
                Consumer<Player> particle = ModernParticles.prepare(at.toLocation(location.getWorld()),
                        FxParticle.FIREWORKS_SPARK, 1, 0F, 0F, 0F, 0F);
                if (particle != null) viewers.forEach(particle);
            }
        }
    }

    @Override
    public void firework(Collection<Player> viewers, Location location, FireworkEffect effect) {
        Firework firework = Spawner.spawn(location, Firework.class, entity -> {
            if (viewers != null) Visibility.prepare(entity);
            FireworkMeta meta = entity.getFireworkMeta();
            meta.addEffect(effect);
            meta.setPower(1);
            entity.setFireworkMeta(meta);
            entity.setSilent(true);
        });
        if (viewers != null) Visibility.spawned(firework, viewers);
        // Detonating the rocket would deal damage. It is real: it must be removed even if the scene stops.
        Bukkit.getScheduler().runTaskLater(FxEngine.plugin(), () -> {
            if (firework.isValid()) firework.playEffect(EntityEffect.FIREWORK_EXPLODE);
            firework.remove();
        }, 1L);
    }

    @Override
    public void syncTime(Collection<Player> viewers, World world, long time) {
        // The server already sends the time every second.
    }

    @Override
    public FakeStand stand(Location location) {
        return new ModernStand(registry, location);
    }

    @Override
    public FakeEntity mob(Location location, EntityType type) {
        return ModernMob.create(registry, location, type);
    }

    @Override
    public FakeItem item(Location location, ItemStack item) {
        return new ModernItem(registry, location, item);
    }

    @Override
    public FakeEntity block(Location base, FxBlock block) {
        return new ModernBlock(registry, base, ModernBlocks.state(block));
    }

    @Override
    public FakeBody body(Location location, FxVictim victim, ItemStack[] armor) {
        return MannequinBody.available()
                ? new MannequinBody(registry, location, victim, armor)
                : new StandBody(registry, location, victim, armor);
    }

    @Override
    public ItemStack skull(String texture) {
        return ModernSkins.skull(texture);
    }

    @Override
    public ItemStack blockItem(FxBlock block) {
        return ModernBlocks.item(block);
    }

    @Override
    public boolean occluding(FxBlock block) {
        return ModernBlocks.occluding(block);
    }

    @Override
    public Object blockState(FxBlock block) {
        return ModernBlocks.state(block);
    }

    @Override
    public Object blockState(Block block) {
        return ModernBlocks.state(block);
    }

    @Override
    public int minHeight(World world) {
        return MIN_HEIGHT.on(world) instanceof Integer height ? height : 0;
    }

    @Override
    public void sendBlocks(World world, Collection<Player> viewers, int chunkX, int chunkZ, Map<Long, Object> states) {
        ModernBlocks.send(world, viewers, states);
    }

    @Override
    public boolean supportsSections() {
        return false;
    }

    @Override
    public boolean sendSections(World world, Collection<Player> viewers, int chunkX, int chunkZ, int mask,
                                Map<Long, Object> fakes, boolean withTiles) {
        return false;
    }
}
