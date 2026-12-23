/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.actor;

/**
 * Something a scene shows to players and removes when it ends. {@link #despawn()} may be called more than once.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public interface Actor {

    void despawn();
}
