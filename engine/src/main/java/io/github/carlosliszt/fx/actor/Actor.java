package io.github.carlosliszt.fx.actor;

/**
 * Something a scene shows to players and removes when it ends. {@link #despawn()} may be called more than once.
 */
public interface Actor {

    void despawn();
}
