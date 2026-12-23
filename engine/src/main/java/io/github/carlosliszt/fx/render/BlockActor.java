/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.FakeEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Collections;

/**
 * Floating block. Its position is the center of the bottom face.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class BlockActor implements Actor, Persistent {

    static final int ENTITIES = 2;

    private final Effects effects;
    private final Collection<Player> viewers;
    private final FakeEntity block;
    @Getter(onMethod_ = @Override)
    private boolean removed;

    /**
     * @param base center of the block's bottom face
     */
    static BlockActor spawn(Effects effects, Location base, FxBlock look) {
        BlockActor actor = new BlockActor(effects, effects.audience(base), effects.platform().block(base, look));
        actor.block.show(actor.viewers);
        return actor;
    }

    public BlockActor moveTo(Location base) {
        if (!removed) block.move(viewers, base);
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(ENTITIES);
        block.remove(viewers);
    }

    @Override
    public Location where() {
        return block.location();
    }

    @Override
    public boolean shownTo(Player player) {
        return viewers.contains(player);
    }

    @Override
    public void showTo(Player player) {
        if (removed || viewers.contains(player)) return;
        viewers.add(player);
        block.show(Collections.singletonList(player));
    }

    @Override
    public void hideFrom(Player player) {
        if (viewers.remove(player)) block.hide(Collections.singletonList(player));
    }

    @Override
    public void forget(Player player) {
        viewers.remove(player);
    }
}
