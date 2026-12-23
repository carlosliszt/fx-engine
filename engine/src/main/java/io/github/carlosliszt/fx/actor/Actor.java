package io.github.carlosliszt.fx.actor;

/**
 * Algo que a cena mostra ao jogador e remove ao terminar. {@link #despawn()} pode ser chamado mais de uma vez.
 */
public interface Actor {

    void despawn();
}
