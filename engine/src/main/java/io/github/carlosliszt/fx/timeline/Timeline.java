/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.timeline;

import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxParams;
import io.github.carlosliszt.fx.Scene;
import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.math.Ease;
import io.github.carlosliszt.fx.render.Effects;
import io.github.carlosliszt.fx.render.FakeBlocks;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Timeline of a scene, in ticks.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor
public final class Timeline {

    /**
     * {@code progress} goes from 0 (exclusive) to 1.
     */
    @FunctionalInterface
    public interface Step {
        void run(Scene scene, double progress);
    }

    @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
    static final class Cue {
        final int from, to, interval;
        final Step step;
        String name;
    }

    private final Scene scene;
    private final List<Cue> cues = new ArrayList<>();
    private int length = -1;

    public Phase at(int tick, Consumer<Scene> action) {
        return add(tick, tick + 1, 1, (s, p) -> action.accept(s));
    }

    /**
     * {@code to} is exclusive.
     */
    public Phase during(int from, int to, Step step) {
        return add(from, to, 1, step);
    }

    /**
     * Applies the curve to the progress.
     */
    public Phase during(int from, int to, Ease ease, Step step) {
        return add(from, to, 1, (s, p) -> step.run(s, ease.apply(p)));
    }

    public Phase every(int from, int to, int interval, Step step) {
        return add(from, to, Math.max(1, interval), step);
    }

    /**
     * {@code delay} ticks after the end of {@code phase}.
     */
    public Phase after(Phase phase, int delay, Consumer<Scene> action) {
        return at(phase.end() + delay, action);
    }

    public Phase signal(int tick, String signal) {
        return at(tick, s -> s.signal(signal));
    }

    /**
     * If not set, the scene lasts until its last segment.
     */
    /**
     * The same name always returns the same value.
     */
    public <T> Ref<T> ref(String name) {
        return scene.ref(name);
    }

    public <T> Ref<T> ref(String name, T initial) {
        Ref<T> ref = scene.ref(name);
        if (!ref.isSet()) ref.set(initial);
        return ref;
    }

    public Timeline length(int ticks) {
        this.length = ticks;
        return this;
    }

    /**
     * Keeps the scene active until stopped, and sends its actors to anyone who arrives later.
     */
    public Timeline persist() {
        scene.persist();
        return length(Integer.MAX_VALUE);
    }

    public <A extends Actor> A spawn(A actor) {
        return scene.track(actor);
    }

    /**
     * Blocks restored when the scene ends.
     */
    public FakeBlocks blocks() {
        return scene.track(scene.fx().fakeBlocks(scene.context().anchor().getWorld()));
    }

    public Effects fx() {
        return scene.fx();
    }

    public FxParams params() {
        return scene.params();
    }

    public FxContext context() {
        return scene.context();
    }

    private Phase add(int from, int to, int interval, Step step) {
        if (from < 0 || to <= from) {
            throw new IllegalArgumentException("Invalid interval: " + from + " -> " + to);
        }
        Cue cue = new Cue(from, to, interval, step);
        cues.add(cue);
        return new Phase(from, to, cue);
    }

    public int length() {
        if (length >= 0) return length;
        int end = 0;
        for (Cue cue : cues) end = Math.max(end, cue.to);
        return end;
    }

    List<Cue> cues() {
        return Collections.unmodifiableList(cues);
    }

    public List<String> phasesAt(int tick) {
        List<String> names = new ArrayList<>();
        for (Cue cue : cues) {
            if (cue.name != null && tick >= cue.from && tick < cue.to && !names.contains(cue.name)) names.add(cue.name);
        }
        return names;
    }

    public void run(int tick) {
        for (Cue cue : cues) {
            if (tick < cue.from || tick >= cue.to || (tick - cue.from) % cue.interval != 0) continue;
            double progress = (tick - cue.from + 1) / (double) (cue.to - cue.from);
            cue.step.run(scene, Math.min(1, progress));
        }
    }
}
