package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.FakeStand;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Modelo de cabeças em armor stands, que gira em torno do centro.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class HeadModel implements Actor, Persistent {

    /**
     * Altura da cabeça em relação aos pés do armor stand.
     */
    private static final double HEAD_HEIGHT = 1.7;

    /**
     * Tamanho de um bloco usado como capacete.
     */
    public static final double CUBE = 0.625;

    private final Effects effects;
    private final Collection<Player> viewers;
    private final List<FakeStand> stands;
    private final double[][] offsets;
    @Getter(onMethod_ = @Override)
    private boolean removed;

    /**
     * @param anchor  onde o efeito acontece: define quem vê o modelo.
     * @param center  posição inicial do centro do modelo.
     * @param head    o que cada armor stand leva na cabeça: uma cabeça com textura ou um bloco.
     * @param offsets posição de cada cabeça (x, y, z) em relação ao centro.
     */
    static HeadModel spawn(Effects effects, Location anchor, Location center, ItemStack head, double[][] offsets) {
        List<FakeStand> stands = new ArrayList<>(offsets.length);
        for (double[] offset : offsets) {
            FakeStand stand = effects.platform().stand(at(center, 0F, offset));
            stand.equip(Collections.emptyList(), StandActor.Slot.HELMET, head);
            stands.add(stand);
        }
        HeadModel model = new HeadModel(effects, effects.audience(anchor), stands, offsets);
        for (FakeStand stand : stands) stand.show(model.viewers);
        return model;
    }

    public void moveTo(Location center, float yaw) {
        if (removed) return;
        for (int i = 0; i < offsets.length; i++) stands.get(i).move(viewers, at(center, yaw, offsets[i]));
    }

    private static Location at(Location center, float yaw, double[] offset) {
        double radians = Math.toRadians(yaw), cos = Math.cos(radians), sin = Math.sin(radians);
        return new Location(center.getWorld(),
                center.getX() + offset[0] * cos - offset[2] * sin,
                center.getY() + offset[1] - HEAD_HEIGHT,
                center.getZ() + offset[0] * sin + offset[2] * cos, yaw, 0F);
    }

    @Override
    public void despawn() {
        remove();
    }

    public void remove() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(stands.size());
        effects.platform().remove(viewers, stands);
    }

    @Override
    public Location where() {
        return stands.get(0).location().add(0, HEAD_HEIGHT, 0);
    }

    @Override
    public boolean shownTo(Player player) {
        return viewers.contains(player);
    }

    @Override
    public void showTo(Player player) {
        if (removed || viewers.contains(player)) return;
        viewers.add(player);
        for (FakeStand stand : stands) stand.show(Collections.singletonList(player));
    }

    @Override
    public void hideFrom(Player player) {
        if (!viewers.remove(player)) return;
        for (FakeStand stand : stands) stand.hide(Collections.singletonList(player));
    }

    @Override
    public void forget(Player player) {
        viewers.remove(player);
    }
}
