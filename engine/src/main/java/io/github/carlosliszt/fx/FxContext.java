/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Data for one run of an effect.
 *
 * @author Carlos Miguel
 * @param anchor  reference position; {@link #anchor()} returns a copy
 * @param owner   owner of the effect; may be null
 * @param color   main color
 * @param viewers who sees it; {@code null} for everyone nearby
 * @param victim  player shown in the effect; may be null
 * @param hooks   actions for each signal, such as {@code "meteor.impact"}
 * @since 1.0.0
 */
@Desugar
public record FxContext(Location anchor, Player owner, Color color, Collection<Player> viewers,
                        FxVictim victim, Map<String, Runnable> hooks) {

    public FxContext {
        if (anchor == null || anchor.getWorld() == null) {
            throw new IllegalArgumentException("FxContext requires a location with a world");
        }
        anchor = anchor.clone();
        color = color == null ? Color.WHITE : color;
        viewers = viewers == null ? null : Collections.unmodifiableList(new ArrayList<>(viewers));
        hooks = hooks == null ? Collections.emptyMap() : Collections.unmodifiableMap(new HashMap<>(hooks));
    }

    public FxContext(Location anchor, Player owner, Color color, Collection<Player> viewers) {
        this(anchor, owner, color, viewers, null, null);
    }

    @Override
    public Location anchor() {
        return anchor.clone();
    }


    public Location feet() {
        return owner != null ? owner.getLocation() : anchor();
    }

    /**
     * The owner's eyes, or 1.62 above the anchor without an owner.
     */
    public Location eye() {
        return owner != null ? owner.getEyeLocation() : anchor().add(0, 1.62, 0);
    }

    public Location chest() {
        return eye().subtract(0, 0.42, 0);
    }

    /**
     * Approximate position of the right hand.
     */
    public Location hand() {
        Location eye = eye();
        double yaw = Math.toRadians(eye.getYaw());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        return eye.add(forwardX * 0.8 - forwardZ * 0.35, -0.45, forwardZ * 0.8 + forwardX * 0.35);
    }

    public FxContext withVictim(FxVictim victim) {
        return new FxContext(anchor, owner, color, viewers, victim, hooks);
    }

    public FxContext withHook(String signal, Runnable hook) {
        Map<String, Runnable> copy = new HashMap<>(hooks);
        copy.put(signal, hook);
        return new FxContext(anchor, owner, color, viewers, victim, copy);
    }
}
