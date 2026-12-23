/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.timeline.Timeline;

import java.util.Collections;
import java.util.Set;

/**
 * An effect. {@link #build} sets up the timeline on every run.
 *
 * <pre>{@code
 * public void build(Timeline t, FxContext c) {
 *     Phase rise = t.during(0, 20, (scene, p) -> scene.fx().dust(c.anchor().add(0, p * 3, 0), Color.RED));
 *     t.after(rise, 5, scene -> scene.fx().sound(c.anchor(), FxSound.LEVEL_UP, 1F, 1F));
 * }
 * }</pre>
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface FxAnimation {

    /**
     * Effect id, such as {@code "meteor"}.
     */
    String id();

    void build(Timeline timeline, FxContext context);

    /**
     * Signals fired by the effect. Any still pending are fired when the scene ends.
     */
    default Set<String> signals() {
        return Collections.emptySet();
    }
}
