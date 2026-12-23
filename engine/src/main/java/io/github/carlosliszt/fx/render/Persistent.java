package io.github.carlosliszt.fx.render;

import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Ator que pode ser reenviado a quem se afastou, renasceu ou trocou de mundo.
 */
interface Persistent {

    Location where();

    boolean shownTo(Player player);

    void showTo(Player player);

    void hideFrom(Player player);

    /**
     * O cliente já descartou o ator; não envia nada.
     */
    void forget(Player player);

    boolean isRemoved();
}
