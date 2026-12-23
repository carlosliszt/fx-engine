/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.timeline;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * Interval in ticks, with an exclusive {@code end}.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
@Accessors(fluent = true)
public final class Phase {

    @Getter
    private final int start, end;
    private final Timeline.Cue cue;

    public Phase(int start, int end) {
        this(start, end, null);
    }

    public int length() {
        return end - start;
    }

    /**
     * The name shows up in {@code /fx stats}.
     */
    public Phase named(String name) {
        if (cue != null) cue.name = name;
        return this;
    }

    public String name() {
        return cue == null ? null : cue.name;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Phase phase && phase.start == start && phase.end == end;
    }

    @Override
    public int hashCode() {
        return 31 * start + end;
    }

    @Override
    public String toString() {
        String name = name();
        return (name == null ? "Phase" : name) + "[" + start + ", " + end + ")";
    }
}
