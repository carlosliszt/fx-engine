package io.github.carlosliszt.fx.actor;

/**
 * Algo que uma cena coloca no cliente (entidade falsa, blocos falsos, modelo) e que precisa sumir quando ela acaba.
 * A cena chama {@link #despawn()} sozinha no fim, ao ser interrompida ou quando o plugin desliga; chamar antes é
 * permitido e chamar de novo não faz nada.
 */
public interface Actor {

    void despawn();
}
