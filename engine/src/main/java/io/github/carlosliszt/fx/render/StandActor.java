package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.platform.FakeStand;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.Collections;

/**
 * Armor stand com pose e equipamento. Nasce invisível e sem gravidade; ângulos em graus.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class StandActor implements Actor, Persistent {

    public enum Part {
        HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG
    }

    /**
     * Na ordem do pacote da 1.8.
     */
    public enum Slot {
        HAND, BOOTS, LEGGINGS, CHESTPLATE, HELMET
    }

    private final Effects effects;
    private final Collection<Player> viewers;
    private final FakeStand stand;
    @Getter(onMethod_ = @Override)
    private boolean removed;

    static StandActor spawn(Effects effects, Location location) {
        return spawn(effects, location, location);
    }

    /**
     * @param audienceAt quem estiver perto deste ponto vê o stand (para modelos que nascem longe, no céu)
     */
    static StandActor spawn(Effects effects, Location location, Location audienceAt) {
        StandActor actor = new StandActor(effects, effects.audience(audienceAt), effects.platform().stand(location));
        actor.stand.show(actor.viewers);
        return actor;
    }

    /**
     * Id da entidade no cliente; {@code -1} se ela não existir agora.
     */
    public int entityId() {
        return stand.entityId();
    }

    public StandActor pose(Part part, double x, double y, double z) {
        if (!removed) stand.pose(viewers, part, x, y, z);
        return this;
    }

    public StandActor equip(Slot slot, ItemStack item) {
        if (!removed) stand.equip(viewers, slot, item);
        return this;
    }

    public StandActor visible(boolean visible) {
        return flag(FakeStand.Flag.VISIBLE, visible);
    }

    public StandActor small(boolean small) {
        return flag(FakeStand.Flag.SMALL, small);
    }

    public StandActor arms(boolean arms) {
        return flag(FakeStand.Flag.ARMS, arms);
    }

    public StandActor basePlate(boolean basePlate) {
        return flag(FakeStand.Flag.BASE_PLATE, basePlate);
    }

    /**
     * Sem caixa de colisão; o nome fica na altura dos pés.
     */
    public StandActor marker(boolean marker) {
        return flag(FakeStand.Flag.MARKER, marker);
    }

    private StandActor flag(FakeStand.Flag flag, boolean value) {
        if (!removed) stand.flag(viewers, flag, value);
        return this;
    }

    /**
     * {@code null} esconde o nome.
     */
    public StandActor name(String name) {
        if (!removed) stand.name(viewers, name);
        return this;
    }

    public StandActor moveTo(Location location) {
        if (!removed) stand.move(viewers, location);
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        effects.releaseEntities(1);
        stand.remove(viewers);
    }

    @Override
    public Location where() {
        return stand.location();
    }

    @Override
    public boolean shownTo(Player player) {
        return viewers.contains(player);
    }

    @Override
    public void showTo(Player player) {
        if (removed || viewers.contains(player)) return;
        viewers.add(player);
        stand.show(Collections.singletonList(player));
    }

    @Override
    public void hideFrom(Player player) {
        if (viewers.remove(player)) stand.hide(Collections.singletonList(player));
    }

    @Override
    public void forget(Player player) {
        viewers.remove(player);
    }
}
