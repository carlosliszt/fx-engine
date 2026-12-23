/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import com.github.bsideup.jabel.Desugar;
import io.github.carlosliszt.fx.actor.Actor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Actors of scenes created with {@code Timeline.persist()}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class PersistentActors {

    /**
     * Larger than the normal range, so actors don't flicker at the edge.
     */
    static final double HIDE_DISTANCE = 64;
    private static final List<Entry> ENTRIES = new ArrayList<>();

    private PersistentActors() {
    }

    public static void add(Actor candidate, Effects effects) {
        if (!(candidate instanceof Persistent actor)) return;
        for (Entry entry : ENTRIES) {
            if (entry.actor() == actor) return;
        }
        ENTRIES.add(new Entry(actor, effects));
    }

    public static int size() {
        return ENTRIES.size();
    }

    /**
     * Shows the actors to players who came close and hides them from those who left.
     */
    public static void refresh() {
        for (Iterator<Entry> iterator = ENTRIES.iterator(); iterator.hasNext(); ) {
            Entry entry = iterator.next();
            Persistent actor = entry.actor();
            if (actor.isRemoved()) {
                iterator.remove();
                continue;
            }
            Location where = actor.where();
            if (where.getWorld() == null) continue;

            for (Player player : where.getWorld().getPlayers()) {
                if (!player.isOnline() || !actor.shownTo(player)) continue;
                if (player.getLocation().distanceSquared(where) > HIDE_DISTANCE * HIDE_DISTANCE) actor.hideFrom(player);
            }
            for (Player player : entry.effects().audience(where)) {
                if (!actor.shownTo(player)) actor.showTo(player);
            }
        }
    }

    /**
     * The next {@link #refresh()} sends the actors to {@code player} again.
     */
    public static void forget(Player player) {
        for (Entry entry : ENTRIES) {
            entry.actor().forget(player);
        }
    }

    public static void clear() {
        ENTRIES.clear();
    }

    @Desugar
    private record Entry(Persistent actor, Effects effects) {
    }
}
