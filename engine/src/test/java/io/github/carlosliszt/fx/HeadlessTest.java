/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.render.Effects;
import io.github.carlosliszt.fx.testing.Headless;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * What {@link io.github.carlosliszt.fx.testing.Headless} reports about an effect.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class HeadlessTest {

    private FxContext context;

    @BeforeEach
    void setUp() {
        Headless.install();
        World world = Headless.world();
        Location anchor = new Location(world, 0, Headless.GROUND + 1, 0);
        Player viewer = Headless.player(anchor);
        context = new FxContext(anchor, viewer, Color.WHITE, List.of(viewer));
    }

    @Test
    void cleanEffectFinishesWithoutErrors() {
        Headless.Run run = Headless.run(Fakes.animation("ok", (t, c) -> {
            Effects fx = t.fx();
            t.during(0, 10, (s, p) -> fx.dust(c.anchor(), Color.RED));
            t.at(5, s -> fx.stand(c.eye()));
        }), context, 100);

        assertTrue(run.errors().isEmpty(), () -> "errors: " + run.errors());
        assertTrue(run.finished());
        assertEquals(0, run.stats().dropped());
        assertTrue(run.packets() > 0, "the effect should have sent packets");
    }

    @Test
    void scansPlayersOncePerServerTickAndKeepsViewersOfDistantEffects() {
        Location anchor = context.anchor();
        World world = anchor.getWorld();
        Location distant = anchor.clone().add(150, 0, 0);
        Player near = Headless.player(anchor);
        Player edge = Headless.player(anchor.clone().add(48, 0, 0));
        Player far = Headless.player(distant);
        Headless.worldPlayers(world, List.of(near, edge, far));
        FxContext publicContext = new FxContext(anchor, near, Color.WHITE, null);
        Scene scene = new Scene(Fakes.animation("audience", (t, c) -> t.length(20)), publicContext);
        scene.build();
        Effects fx = scene.fx();

        FxBudget.newTick();
        for (int index = 0; index < 50; index++) {
            assertEquals(List.of(near, edge), fx.viewersAt(anchor));
        }
        assertEquals(List.of(far), fx.viewersAt(distant));
        assertEquals(1, Headless.playerQueries(world));

        edge.teleport(anchor.clone().add(49, 0, 0));
        far.teleport(anchor);
        FxBudget.newTick();
        assertEquals(List.of(near, far), fx.viewersAt(anchor));
        assertEquals(2, Headless.playerQueries(world));
        scene.stop();
    }

    @Test
    void reportsExceptions() {
        Headless.Run run = Headless.run(Fakes.animation("boom", (t, c) -> t.at(3, s -> {
            throw new IllegalStateException("broken");
        })), context, 100);
        assertEquals(1, run.errors().size());
        assertEquals("broken", run.errors().get(0).getMessage());
    }

    @Test
    void reportsScenesThatDoNotEnd() {
        Headless.Run run = Headless.run(Fakes.animation("forever", (t, c) ->
                t.fx().repeat(1, Integer.MAX_VALUE, step -> true)), context, 50);
        assertFalse(run.finished());
    }

    @Test
    void reportsBudgetOverflow() {
        Headless.Run run = Headless.run(Fakes.animation("flood", (t, c) -> t.at(0, s ->
                t.fx().burst(c.anchor(), FxParticle.FLAME, FxBudget.particlesPerScene() + 1, 0F, 0F))), context, 10);
        assertTrue(run.stats().droppedParticles() > 0);
    }
}
