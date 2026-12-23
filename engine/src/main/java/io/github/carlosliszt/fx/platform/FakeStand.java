package io.github.carlosliszt.fx.platform;

import io.github.carlosliszt.fx.render.StandActor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/** Nasce invisível e sem gravidade. */
public interface FakeStand extends FakeEntity {

    enum Flag {
        VISIBLE, SMALL, ARMS, BASE_PLATE, MARKER
    }

    void flag(Collection<Player> viewers, Flag flag, boolean value);

    /**
     * Ângulos em graus.
     */
    void pose(Collection<Player> viewers, StandActor.Part part, double x, double y, double z);

    void equip(Collection<Player> viewers, StandActor.Slot slot, ItemStack item);

    /**
     * Nome flutuante; {@code null} ou vazio esconde.
     */
    void name(Collection<Player> viewers, String name);
}
