package io.github.carlosliszt.fx.render;

import lombok.Getter;

import io.github.carlosliszt.fx.actor.Actor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Texto flutuante de uma ou mais linhas (armor stands marcadores com nome visível). A posição é a da primeira
 * linha; as outras ficam abaixo, a cada {@link #LINE_SPACING} blocos.
 */
public final class Hologram implements Actor, Persistent {

    public static final double LINE_SPACING = 0.27;

    private final List<StandActor> lines = new ArrayList<>();
    private Location location;
    @Getter(onMethod_ = @Override)
    private boolean removed;

    private Hologram(Location location) {
        this.location = location.clone();
    }

    static Hologram spawn(Effects effects, Location location, String... text) {
        // As linhas já foram contadas no Effects.hologram; os suportes não passam pelo orçamento de novo.
        Hologram hologram = new Hologram(location);
        for (int i = 0; i < Math.max(1, text.length); i++) {
            StandActor line = StandActor.spawn(effects, hologram.lineAt(i));
            line.marker(true).name(i < text.length ? text[i] : "");
            hologram.lines.add(line);
        }
        return hologram;
    }

    private Location lineAt(int index) {
        return location.clone().subtract(0, index * LINE_SPACING, 0);
    }

    /**
     * Troca o texto de uma linha que já existe.
     */
    public Hologram line(int index, String text) {
        if (!removed && index >= 0 && index < lines.size()) lines.get(index).name(text);
        return this;
    }

    public int size() {
        return lines.size();
    }

    public Hologram moveTo(Location target) {
        if (removed) return this;
        location = target.clone();
        for (int i = 0; i < lines.size(); i++) {
            lines.get(i).moveTo(lineAt(i));
        }
        return this;
    }

    @Override
    public void despawn() {
        if (removed) return;
        removed = true;
        for (StandActor line : lines) line.despawn();
    }

    /* Persistente ----------------------------------------------------------------------------------------- */

    @Override
    public Location where() {
        return location.clone();
    }

    @Override
    public boolean shownTo(Player player) {
        return !lines.isEmpty() && lines.get(0).shownTo(player);
    }

    @Override
    public void showTo(Player player) {
        if (removed) return;
        for (StandActor line : lines) line.showTo(player);
    }

    @Override
    public void hideFrom(Player player) {
        for (StandActor line : lines) line.hideFrom(player);
    }

    @Override
    public void forget(Player player) {
        for (StandActor line : lines) line.forget(player);
    }
}
