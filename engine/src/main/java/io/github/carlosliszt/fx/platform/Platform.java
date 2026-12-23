/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform;

import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxParticle;
import io.github.carlosliszt.fx.FxSkin;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.backend.FxBackend;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Operations that depend on the server version. See {@link Platforms}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface Platform {

    FxBackend createBackend();

    default void start(Plugin plugin) {
    }

    default void tick() {
    }

    default void close() {
    }

    FxSkin skin(Player player);

    /**
     * {@code null} if the particle doesn't exist in this version.
     */
    Consumer<Player> particle(Location location, FxParticle particle, int count, float spreadX, float spreadY,
                              float spreadZ, float speed, int... data);

    Consumer<Player> dust(Location location, Color color);

    String soundKey(FxSound sound);

    void blockAction(Collection<Player> viewers, Location location, Material block, int action, int value);

    void lightning(Collection<Player> viewers, Location location);

    /**
     * @param viewers who sees it; {@code null} for everyone around
     */
    void firework(Collection<Player> viewers, Location location, FireworkEffect effect);

    /**
     * Applies the {@code setPlayerTime} time immediately.
     */
    void syncTime(Collection<Player> viewers, World world, long time);

    // Entities only show up after FakeEntity.show.

    FakeStand stand(Location location);

    /**
     * {@code null} if the type isn't a creature.
     */
    FakeEntity mob(Location location, EntityType type);

    FakeItem item(Location location, ItemStack item);

    /**
     * @param base center of the block's bottom face
     */
    FakeEntity block(Location base, FxBlock block);

    /**
     * @param armor boots, leggings, chestplate and helmet; items may be null
     */
    FakeBody body(Location location, FxVictim victim, ItemStack[] armor);

    default void remove(Collection<Player> viewers, Collection<? extends FakeEntity> entities) {
        for (FakeEntity entity : entities) entity.remove(viewers);
    }

    /**
     * Base64 texture.
     */
    ItemStack skull(String texture);

    /**
     * {@code null} if the block doesn't exist.
     */
    ItemStack blockItem(FxBlock block);

    boolean occluding(FxBlock block);

    /**
     * {@code null} if the block doesn't exist.
     */
    Object blockState(FxBlock block);

    Object blockState(Block block);

    int minHeight(World world);

    /**
     * Sends blocks of a single chunk.
     *
     * @param states position ({@link BlockKey}) and state of each block
     */
    void sendBlocks(World world, Collection<Player> viewers, int chunkX, int chunkZ, Map<Long, Object> states);

    boolean supportsSections();

    /**
     * Sends whole chunk sections, with {@code fakes} on top of the real blocks.
     *
     * @param mask      one bit per section
     * @param fakes     fake blocks in this chunk; may be null
     * @param withTiles also sends signs, skulls and other tile entities in these sections
     * @return {@code false} if the sections couldn't be built (nothing was sent)
     */
    boolean sendSections(World world, Collection<Player> viewers, int chunkX, int chunkZ, int mask,
                         Map<Long, Object> fakes, boolean withTiles);
}
