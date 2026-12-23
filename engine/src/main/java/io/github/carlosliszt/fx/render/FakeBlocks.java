/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.BlockKey;
import io.github.carlosliszt.fx.platform.Platform;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Fake blocks, visible only to the effect's audience.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class FakeBlocks implements Actor {

    /**
     * Number of blocks from which they are restored by section.
     */
    public static final int SECTION_RESTORE_THRESHOLD = 512;

    private final Effects effects;
    private final World world;
    private final Supplier<Collection<Player>> audience;

    /**
     * Changes not sent yet, by chunk.
     */
    private final Map<Long, Map<Long, Object>> pending = new HashMap<>();

    /**
     * Current state of each position, by chunk.
     */
    private final Map<Long, Map<Long, Object>> current = new HashMap<>();

    private final Set<Long> touched = new HashSet<>();

    private static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    private static long chunkOf(long key) {
        return chunkKey(BlockKey.x(key) >> 4, BlockKey.z(key) >> 4);
    }

    private void queue(long key, Object state) {
        pending.computeIfAbsent(chunkOf(key), ignored -> new HashMap<>()).put(key, state);
    }

    private Object realState(long key) {
        return effects.platform().blockState(world.getBlockAt(BlockKey.x(key), BlockKey.y(key), BlockKey.z(key)));
    }

    public FakeBlocks set(int x, int y, int z, FxBlock look) {
        Platform platform = effects.platform();
        if (y < platform.minHeight(world) || y >= world.getMaxHeight()) return this;
        Object state = platform.blockState(look);
        if (state == null) return this;
        long key = BlockKey.of(x, y, z);
        if (!touched.contains(key) && !effects.takeBlock()) return this;
        touched.add(key);
        queue(key, state);
        current.computeIfAbsent(chunkOf(key), ignored -> new HashMap<>()).put(key, state);
        return this;
    }

    public FakeBlocks set(int x, int y, int z, Material material, int data) {
        return set(x, y, z, FxBlock.of(material, data));
    }

    public FakeBlocks set(int x, int y, int z, int id, int data) {
        return set(x, y, z, FxBlock.legacy(id, data));
    }

    public FakeBlocks set(Block block, Material material, int data) {
        return set(block.getX(), block.getY(), block.getZ(), material, data);
    }

    public boolean isTouched(int x, int y, int z) {
        return touched.contains(BlockKey.of(x, y, z));
    }

    public FakeBlocks revert(Collection<Block> blocks) {
        for (Block block : blocks) {
            long key = BlockKey.of(block.getX(), block.getY(), block.getZ());
            if (touched.remove(key)) {
                effects.releaseBlocks(1);
                queue(key, effects.platform().blockState(block));
                Map<Long, Object> fakes = current.get(chunkOf(key));
                if (fakes != null) fakes.remove(key);
            }
        }
        return this;
    }

    public FakeBlocks revertAll() {
        for (long key : touched) queue(key, realState(key));
        effects.releaseBlocks(touched.size());
        touched.clear();
        current.clear();
        return this;
    }

    @Override
    public void despawn() {
        if (touched.size() >= SECTION_RESTORE_THRESHOLD) {
            restoreSections();
        } else {
            revertAll().flush();
        }
    }

    /**
     * Restores the blocks by section, with the server's light. Outside 1.8, restores them one by one.
     */
    public FakeBlocks restoreSections() {
        Platform platform = effects.platform();
        if (!platform.supportsSections()) {
            revertAll().flush();
            return this;
        }
        Map<Long, Integer> masks = new HashMap<>();
        for (long key : touched) masks.merge(chunkOf(key), 1 << (BlockKey.y(key) >> 4), (a, b) -> a | b);
        Set<Long> keys = new HashSet<>(touched);
        effects.releaseBlocks(touched.size());
        touched.clear();
        current.clear();
        pending.clear();

        List<Player> viewers = viewers();
        if (viewers.isEmpty()) return this;

        masks.forEach((chunk, mask) -> {
            int chunkX = (int) (chunk >> 32), chunkZ = (int) (long) chunk;
            if (platform.sendSections(world, viewers, chunkX, chunkZ, mask, null, true)) return;
            // Unloaded chunk or unknown format.
            boolean loaded = world.isChunkLoaded(chunkX, chunkZ);
            for (long key : keys) {
                if (chunkOf(key) == chunk) queue(key, loaded ? realState(key) : platform.blockState(FxBlock.of(Material.AIR)));
            }
        });
        flush();
        return this;
    }

    /**
     * Sends whole sections, so the client doesn't recalculate the light of each block. Meant for thousands of
     * blocks. Outside 1.8, same as {@link #flush()}.
     */
    public void flushAsSections() {
        Platform platform = effects.platform();
        if (platform.supportsSections() && !pending.isEmpty()) {
            List<Player> viewers = viewers();
            pending.entrySet().removeIf(chunk -> {
                int mask = 0;
                for (long key : chunk.getValue().keySet()) mask |= 1 << (BlockKey.y(key) >> 4);
                return platform.sendSections(world, viewers, (int) (chunk.getKey() >> 32), (int) (long) chunk.getKey(),
                        mask, current.get(chunk.getKey()), false);
            });
        }
        flush();
    }

    private List<Player> viewers() {
        List<Player> viewers = new ArrayList<>();
        for (Player player : audience.get()) {
            if (player.isOnline() && player.getWorld() == world) viewers.add(player);
        }
        return viewers;
    }

    public int touchedCount() {
        return touched.size();
    }

    public void flush() {
        if (pending.isEmpty()) return;
        List<Player> viewers = viewers();
        if (!viewers.isEmpty()) {
            pending.forEach((chunk, states) ->
                    effects.platform().sendBlocks(world, viewers, (int) (chunk >> 32), (int) (long) chunk, states));
        }
        pending.clear();
    }
}
