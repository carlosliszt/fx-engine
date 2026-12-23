/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import lombok.Getter;
import lombok.experimental.Accessors;
import org.bukkit.entity.Player;

/**
 * Resource usage of a scene.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@Accessors(fluent = true)
public final class FxStats {

    private int particlesThisTick;
    @Getter
    private int particlesLastTick;
    private int peakParticles;
    @Getter
    private long totalParticles, droppedParticles, droppedEntities, droppedBlocks;
    @Getter
    private int entities, peakEntities, blocks;
    @Getter
    private int sounds;
    private int blockLimit = -1;

    void rollTick() {
        particlesLastTick = particlesThisTick;
        peakParticles = Math.max(peakParticles, particlesThisTick);
        particlesThisTick = 0;
    }

    public boolean takeParticles(Player player, int cost) {
        if (particlesThisTick + cost > FxBudget.particlesPerScene() || !FxBudget.takePlayerParticles(player, cost)) {
            droppedParticles += cost;
            return false;
        }
        particlesThisTick += cost;
        totalParticles += cost;
        return true;
    }

    public boolean takeEntities(int count) {
        if (entities + count > FxBudget.entitiesPerScene()) {
            droppedEntities += count;
            return false;
        }
        entities += count;
        peakEntities = Math.max(peakEntities, entities);
        return true;
    }

    public void releaseEntities(int count) {
        entities = Math.max(0, entities - count);
    }

    public boolean takeBlock() {
        if (blocks >= (blockLimit >= 0 ? blockLimit : FxBudget.blocksPerScene())) {
            droppedBlocks++;
            return false;
        }
        blocks++;
        return true;
    }

    /**
     * Block limit for this scene; a negative value uses the one from {@link FxBudget}.
     */
    public void limitBlocks(int max) {
        blockLimit = max;
    }

    public void releaseBlocks(int count) {
        blocks = Math.max(0, blocks - count);
    }

    public void countSound() {
        sounds++;
    }

    public int peakParticles() {
        return Math.max(peakParticles, particlesThisTick);
    }

    public long dropped() {
        return droppedParticles + droppedEntities + droppedBlocks;
    }
}
