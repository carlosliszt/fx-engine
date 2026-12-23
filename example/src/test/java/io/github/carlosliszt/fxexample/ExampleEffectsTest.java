/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxexample;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.testing.Headless;
import io.github.carlosliszt.fxexample.effect.HelixEffect;
import io.github.carlosliszt.fxexample.effect.MeteorEffect;
import io.github.carlosliszt.fxexample.effect.RelicsEffect;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs the example effects without a server.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class ExampleEffectsTest {

    private FxContext context;

    @BeforeEach
    void setUp() {
        Headless.install();
        Location anchor = new Location(Headless.world(), 0.5, Headless.GROUND + 1, 0.5);
        Player viewer = Headless.player(anchor);
        context = new FxContext(anchor, viewer, Color.WHITE, List.of(viewer));
    }

    static Stream<FxAnimation> effects() {
        return Stream.of(new HelixEffect(), new MeteorEffect(), new RelicsEffect());
    }

    @ParameterizedTest
    @MethodSource("effects")
    void finishesCleanlyInsideTheBudget(FxAnimation effect) {
        Headless.Run run = Headless.run(effect, context, 400);
        assertTrue(run.errors().isEmpty(), () -> effect.id() + ": " + run.errors());
        assertTrue(run.finished(), effect.id() + " did not finish");
        assertTrue(run.packets() > 0, effect.id() + " sent nothing");
        assertEquals(0, run.stats().dropped(), effect.id() + " went over budget");
        assertEquals(0, run.stats().entities(), effect.id() + " left entities on the client");
        assertEquals(0, run.stats().blocks(), effect.id() + " left blocks on the client");
    }

    @Test
    void meteorSignalsTheImpactOnce() {
        AtomicInteger impacts = new AtomicInteger();
        Headless.run(new MeteorEffect(), context.withHook(MeteorEffect.IMPACT, impacts::incrementAndGet), 400);
        assertEquals(1, impacts.get());
    }
}
