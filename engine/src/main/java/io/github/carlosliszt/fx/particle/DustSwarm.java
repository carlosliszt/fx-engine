package io.github.carlosliszt.fx.particle;

import lombok.Getter;
import lombok.experimental.Accessors;

import io.github.carlosliszt.fx.render.Effects;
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
 * Nuvem de partículas coloridas com física simulada no servidor: gravidade, arrasto, vento, balanço e chão.
 * No 1.8 o pó colorido não se move sozinho, então cada partícula é reemitida na posição simulada a cada
 * {@link #emitEvery(int)} ticks (escalonado entre elas para não emitir todas no mesmo tick).
 * <p>
 * Uma partícula nasce "presa" (parada no lugar, só tremendo) até {@link #release} dar uma velocidade a ela.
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

    /* Configuração ----------------------------------------------------------------------------------------- */

    /** Aceleração para baixo por tick (blocos/tick²). */
    public DustSwarm gravity(double gravity) {
        this.gravity = gravity;
        return this;
    }

    /** Fração da velocidade mantida a cada tick (0.97 = perde 3%). */
    public DustSwarm drag(double drag) {
        this.drag = drag;
        return this;
    }

    /** Aceleração constante do vento por tick. */
    public DustSwarm wind(Vector wind) {
        this.wind = wind.clone();
        return this;
    }

    /** Altura do chão: ao chegar nela a partícula para de cair e escorrega com o vento. */
    public DustSwarm ground(double y) {
        this.groundY = y;
        return this;
    }

    /** Balanço lateral de cada partícula (folha caindo). */
    public DustSwarm flutter(double flutter) {
        this.flutter = flutter;
        return this;
    }

    /** Tremida das partículas presas. */
    public DustSwarm jitter(double jitter) {
        this.jitter = jitter;
        return this;
    }

    public DustSwarm emitEvery(int ticks, int groundedTicks) {
        this.emitEvery = Math.max(1, ticks);
        this.groundedEmitEvery = Math.max(1, groundedTicks);
        return this;
    }

    /* Partículas ------------------------------------------------------------------------------------------- */

    /**
     * Partícula presa em {@code position}, visível a partir do tick {@code bornAt}.
     */
    public Mote add(Vector position, Color color, int bornAt) {
        Mote mote = new Mote(position, color, bornAt);
        motes.add(mote);
        return mote;
    }

    /**
     * Solta as partículas presas com a velocidade que {@code velocity} der para cada uma; se ela devolver
     * {@code null}, aquela partícula continua presa (dá para soltar aos poucos, por altura, por exemplo).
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
     * Apaga cada partícula viva com a chance dada (para sumirem aos poucos).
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

    /**
     * Avança a física um tick e emite as partículas da vez.
     */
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
