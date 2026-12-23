/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.particle;

import io.github.carlosliszt.fx.render.Effects;
import lombok.Getter;
import lombok.experimental.Accessors;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/**
 * Colored particles with physics simulated on the server. Dust doesn't move on 1.8, so each particle is
 * sent again every {@link #emitEvery(int)} ticks.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class DustSwarm {

    public static final class Mote {
        private final Vector position;
        private final Vector velocity = new Vector();
        @Getter
        @Accessors(fluent = true)
        private final Color color;
        private final int bornAt;
        private final double phase;
        private boolean pinned = true;
        @Getter
        private boolean grounded;
        private boolean dead;

        private Mote(Vector position, Color color, int bornAt) {
            this.position = position.clone();
            this.color = color;
            this.bornAt = bornAt;
            this.phase = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        }

        public Vector position() {
            return position.clone();
        }

    }

    private final World world;
    private final List<Mote> motes = new ArrayList<>();

    private double gravity = 0.005, drag = 0.97, groundY = Double.NaN, groundFriction = 0.75;
    private double flutter = 0.015, jitter = 0.03;
    private Vector wind = new Vector();
    private int emitEvery = 2, groundedEmitEvery = 4;

    public DustSwarm(World world) {
        this.world = world;
    }

    /** In blocks/tick². */
    public DustSwarm gravity(double gravity) {
        this.gravity = gravity;
        return this;
    }

    /** Fraction of the velocity kept each tick. */
    public DustSwarm drag(double drag) {
        this.drag = drag;
        return this;
    }

    public DustSwarm wind(Vector wind) {
        this.wind = wind.clone();
        return this;
    }

    public DustSwarm ground(double y) {
        this.groundY = y;
        return this;
    }

    public DustSwarm flutter(double flutter) {
        this.flutter = flutter;
        return this;
    }

    public DustSwarm jitter(double jitter) {
        this.jitter = jitter;
        return this;
    }

    public DustSwarm emitEvery(int ticks, int groundedTicks) {
        this.emitEvery = Math.max(1, ticks);
        this.groundedEmitEvery = Math.max(1, groundedTicks);
        return this;
    }

    /**
     * Stays at {@code position} until {@link #release}.
     */
    public Mote add(Vector position, Color color, int bornAt) {
        Mote mote = new Mote(position, color, bornAt);
        motes.add(mote);
        return mote;
    }

    /**
     * Particles given a {@code null} velocity stay in place.
     */
    public void release(Function<Mote, Vector> velocity) {
        for (Mote mote : motes) {
            if (!mote.pinned || mote.dead) continue;
            Vector speed = velocity.apply(mote);
            if (speed == null) continue;
            mote.pinned = false;
            mote.velocity.copy(speed);
        }
    }

    /**
     * Removes each particle with the given probability.
     */
    public void fade(double chance) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (Mote mote : motes) {
            if (!mote.dead && random.nextDouble() < chance) mote.dead = true;
        }
    }

    public int alive() {
        int count = 0;
        for (Mote mote : motes) if (!mote.dead) count++;
        return count;
    }

    public List<Mote> motes() {
        return Collections.unmodifiableList(motes);
    }

    public void tick(Effects fx, int tick) {
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int i = 0; i < motes.size(); i++) {
            Mote mote = motes.get(i);
            if (mote.dead || tick < mote.bornAt) continue;

            Vector shown = mote.position;

            if (mote.pinned) {
                shown = mote.position.clone().add(new Vector(random.nextDouble(-jitter, jitter),
                        random.nextDouble(-jitter, jitter), random.nextDouble(-jitter, jitter)));
            } else if (mote.grounded) {
                mote.velocity.multiply(groundFriction).add(wind.clone().multiply(0.3));
                mote.velocity.setY(0);
                mote.position.add(mote.velocity);
            } else {
                mote.velocity.multiply(drag).add(wind).subtract(new Vector(0, gravity, 0));
                double sway = Math.sin(mote.phase + tick * 0.35) * flutter;
                mote.position.add(mote.velocity).add(new Vector(sway, 0, Math.cos(mote.phase + tick * 0.27) * flutter));
                if (!Double.isNaN(groundY) && mote.position.getY() <= groundY) {
                    mote.position.setY(groundY);
                    mote.grounded = true;
                }
            }

            int every = mote.grounded ? groundedEmitEvery : emitEvery;
            if ((tick + i) % every == 0) {
                fx.dust(new Location(world, shown.getX(), shown.getY(), shown.getZ()), mote.color);
            }
        }
    }
}
