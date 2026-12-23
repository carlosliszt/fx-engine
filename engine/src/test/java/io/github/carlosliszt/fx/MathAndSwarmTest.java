/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.backend.RecordingBackend;
import io.github.carlosliszt.fx.math.Ease;
import io.github.carlosliszt.fx.math.Path;
import io.github.carlosliszt.fx.math.Shapes;
import io.github.carlosliszt.fx.particle.DustSwarm;
import io.github.carlosliszt.fx.render.Effects;
import net.minecraft.server.v1_8_R3.PacketPlayOutWorldParticles;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Easing curves, paths, shapes and particle physics.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class MathAndSwarmTest {

    @Test
    void easingsStartAtZeroAndEndAtOne() {
        for (Ease ease : Ease.values()) {
            assertEquals(0, ease.apply(0), 1e-9, ease.name());
            assertEquals(1, ease.apply(1), 1e-9, ease.name());
        }
        assertTrue(Ease.IN.apply(0.5) < 0.5);
        assertTrue(Ease.OUT.apply(0.5) > 0.5);
        assertEquals(0, Ease.LINEAR.apply(-3));
        assertEquals(1, Ease.LINEAR.apply(7));
    }

    @Test
    void lineAndArcHitTheirEnds() {
        World world = Fakes.world();
        Location a = new Location(world, 0, 0, 0), b = new Location(world, 10, 4, -2);
        for (Path path : List.of(Path.line(a, b), Path.arc(a, b, 5))) {
            assertEquals(0, path.at(0).distance(a), 1e-9);
            assertEquals(0, path.at(1).distance(b), 1e-9);
        }
        assertTrue(Path.arc(a, b, 5).at(0.5).getY() > Path.line(a, b).at(0.5).getY());
    }

    @Test
    void shapesHaveTheRightSize() {
        for (Vector point : Shapes.ring(2, 16)) assertEquals(2, point.length(), 1e-9);
        for (Vector point : Shapes.sphere(3, 50)) assertEquals(3, point.length(), 1e-9);
        assertEquals(15, Shapes.headBall(0.55, 0.32).length);
        List<Vector> helix = Shapes.helix(1, 4, 2, 20);
        assertEquals(0, helix.get(0).getY(), 1e-9);
        assertEquals(4, helix.get(19).getY(), 1e-9);
    }

    @Test
    void swarmFallsToTheGroundAndStays() {
        RecordingBackend backend = new RecordingBackend();
        FxEngine.useBackend(backend);
        World world = Fakes.world();
        Location origin = new Location(world, 0, 70, 0);
        Player viewer = Fakes.player(world, origin);
        Effects fx = Effects.of(List.of(viewer));

        DustSwarm swarm = new DustSwarm(world).gravity(0.05).drag(1).flutter(0).ground(65).emitEvery(1, 1);
        DustSwarm.Mote mote = swarm.add(new Vector(0, 70, 0), Color.RED, 0);

        swarm.tick(fx, 0);
        assertEquals(70, mote.position().getY(), 1e-9, "a held particle does not fall");

        swarm.release(m -> new Vector(0.1, 0, 0));
        for (int tick = 1; tick < 100; tick++) swarm.tick(fx, tick);

        assertTrue(mote.isGrounded());
        assertEquals(65, mote.position().getY(), 1e-9);
        assertTrue(mote.position().getX() > 1, "moved with its initial velocity");
        assertEquals(100, backend.packets(PacketPlayOutWorldParticles.class));

        swarm.fade(1);
        assertEquals(0, swarm.alive());
        FxEngine.useBackend(null);
    }

    @Test
    void motesAppearOnlyAfterBirth() {
        RecordingBackend backend = new RecordingBackend();
        FxEngine.useBackend(backend);
        World world = Fakes.world();
        Location origin = new Location(world, 0, 70, 0);
        Effects fx = Effects.of(List.of(Fakes.player(world, origin)));

        DustSwarm swarm = new DustSwarm(world).emitEvery(1, 1);
        swarm.add(new Vector(0, 70, 0), Color.RED, 5);
        for (int tick = 0; tick < 5; tick++) swarm.tick(fx, tick);
        assertEquals(0, backend.packets(PacketPlayOutWorldParticles.class));
        swarm.tick(fx, 5);
        assertEquals(1, backend.packets(PacketPlayOutWorldParticles.class));
        FxEngine.useBackend(null);
    }
}
