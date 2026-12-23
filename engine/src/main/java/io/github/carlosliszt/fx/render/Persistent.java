package io.github.carlosliszt.fx.render;

import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Ator que sabe se mostrar de novo a um jogador, no estado em que está agora. Usado pelas cenas persistentes
 * ({@link PersistentActors}): o cliente perde as entidades falsas quando o chunk sai da memória, quando o jogador
 * renasce ou troca de mundo, e quem chega depois nunca as recebeu.
 */
interface Persistent {

    /**
     * Onde o ator está (define quem está perto o bastante para vê-lo).
     */
    Location where();

    /**
     * {@code true} se {@code player} já recebeu o ator.
     */
    boolean shownTo(Player player);

    /**
     * Manda o ator inteiro (posição, aparência, equipamento) a quem ainda não o tem.
     */
    void showTo(Player player);

    /**
     * Tira o ator do cliente de {@code player}.
     */
    void hideFrom(Player player);

    /**
     * Esquece que {@code player} tem o ator, sem mandar nada: o cliente já o perdeu (renasceu, trocou de mundo).
     */
    void forget(Player player);

    boolean isRemoved();
}
