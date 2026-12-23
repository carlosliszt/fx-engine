package io.github.carlosliszt.fx.platform;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Entidade de um efeito. Guarda o próprio estado para ser mostrada a outros jogadores depois.
 */
public interface FakeEntity {

    /**
     * Id da entidade no cliente; {@code -1} se ela não existir agora.
     */
    int entityId();

    Location location();

    void show(Collection<Player> players);

    void hide(Collection<Player> players);

    void move(Collection<Player> viewers, Location location);

    void remove(Collection<Player> viewers);
}
