/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.backend.RecordingBackend;
import io.github.carlosliszt.fx.render.Effects;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Timing, pausing, errors and cleanup of scenes.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class SceneTest {

    private World world;
    private Location anchor;

    @BeforeEach
    void setUp() {
        FxEngine.useBackend(new RecordingBackend());
        FxConfig.load(null);
        world = Fakes.world();
        anchor = new Location(world, 0, 64, 0);
    }

    private Scene scene(FxAnimation animation) {
        return scene(animation, Map.of());
    }

    private Scene scene(FxAnimation animation, Map<String, Runnable> hooks) {
        Scene scene = new Scene(animation, new FxContext(anchor, null, null, List.of(), null, hooks));
        scene.build();
        return scene;
    }

    @Test
    void cuesRunAtTheirTicksWithProgress() {
        List<String> log = new ArrayList<>();
        Scene scene = scene(Fakes.animation("t", (t, c) -> {
            t.at(0, s -> log.add("at0"));
            t.during(2, 4, (s, p) -> log.add("during" + s.tick() + ":" + p));
            t.every(0, 6, 3, (s, p) -> log.add("every" + s.tick()));
        }));

        int ticks = Fakes.runToEnd(scene, 100);

        // Six ticks (0 to 5): five updates continue the scene, the sixth ends it.
        assertEquals(5, ticks);
        assertEquals(List.of("at0", "every0", "during2:0.5", "during3:1.0", "every3"), log);
    }

    @Test
    void progressReachesOneOnLastTick() {
        List<Double> progress = new ArrayList<>();
        Scene scene = scene(Fakes.animation("t", (t, c) -> t.during(0, 4, (s, p) -> progress.add(p))));
        Fakes.runToEnd(scene, 100);
        assertEquals(List.of(0.25, 0.5, 0.75, 1.0), progress);
    }

    @Test
    void halfSpeedTakesTwiceAsLong() {
        AtomicInteger runs = new AtomicInteger();
        Scene scene = scene(Fakes.animation("t", (t, c) -> t.during(0, 10, (s, p) -> runs.incrementAndGet())));
        scene.setSpeed(0.5);
        int ticks = Fakes.runToEnd(scene, 100);
        assertEquals(10, runs.get());
        assertTrue(ticks >= 19, "took " + ticks + " ticks");
    }

    @Test
    void pauseAndStep() {
        AtomicInteger runs = new AtomicInteger();
        Scene scene = scene(Fakes.animation("t", (t, c) -> t.during(0, 10, (s, p) -> runs.incrementAndGet())));
        scene.pause();
        for (int i = 0; i < 5; i++) scene.update();
        assertEquals(0, runs.get());
        scene.step(3);
        scene.update();
        assertEquals(3, runs.get());
        scene.resume();
        scene.update();
        assertEquals(4, runs.get());
    }

    @Test
    void stopDespawnsActorsInReverseAndFiresPendingSignalsOnce() {
        List<String> order = new ArrayList<>();
        AtomicInteger signal = new AtomicInteger();
        Scene scene = scene(Fakes.animation("t", (t, c) -> {
            t.spawn(named("first", order));
            t.spawn(named("second", order));
            t.during(0, 100, (s, p) -> {
            });
        }, "test.signal"), Map.of("test.signal", signal::incrementAndGet));

        scene.update();
        scene.stop();
        scene.stop();

        assertEquals(List.of("second", "first"), order);
        assertEquals(1, signal.get());
        assertFalse(scene.update());
    }

    @Test
    void signalFiredDuringSceneIsNotFiredAgainOnStop() {
        AtomicInteger signal = new AtomicInteger();
        Scene scene = scene(Fakes.animation("t", (t, c) -> t.at(1, s -> s.signal("test.signal")), "test.signal"),
                Map.of("test.signal", signal::incrementAndGet));
        Fakes.runToEnd(scene, 100);
        assertEquals(1, signal.get());
    }

    @Test
    void errorInStepStopsOnlyThatScene() {
        Scene scene = scene(Fakes.animation("t", (t, c) -> t.at(1, s -> {
            throw new IllegalStateException("boom");
        })));
        scene.update();
        assertFalse(scene.update());
        assertTrue(scene.isStopped());
    }

    @Test
    void legacyRepeatRunsOnSceneClockAndStopsWithScene() {
        AtomicInteger steps = new AtomicInteger();
        Scene scene = scene(Fakes.animation("legacy", (t, c) -> {
            // Uses repeat, without a timeline.
            Effects fx = Effects.of(c.viewers());
            fx.repeat(1, 1000, step -> {
                steps.incrementAndGet();
                return true;
            });
        }));

        for (int i = 0; i < 10; i++) scene.update();
        assertEquals(10, steps.get());
        assertEquals(1, scene.taskCount());

        scene.stop();
        scene.update();
        assertEquals(10, steps.get());
        assertEquals(0, scene.taskCount());
    }

    @Test
    void legacySceneEndsWhenItsRepeatEnds() {
        Scene scene = scene(Fakes.animation("legacy", (t, c) -> Effects.of(c.viewers()).repeat(2, 10, step -> true)));
        int ticks = Fakes.runToEnd(scene, 100);
        assertTrue(scene.isStopped());
        assertTrue(ticks <= 12, "took " + ticks);
    }

    @Test
    void laterRunsAfterDelay() {
        List<Integer> at = new ArrayList<>();
        Scene scene = scene(Fakes.animation("t", (t, c) -> Effects.of(c.viewers()).later(5, () -> at.add(1))));
        int ticks = Fakes.runToEnd(scene, 100);
        assertEquals(List.of(1), at);
        assertTrue(ticks <= 6);
    }

    private static Actor named(String name, List<String> order) {
        return () -> order.add(name);
    }
}
