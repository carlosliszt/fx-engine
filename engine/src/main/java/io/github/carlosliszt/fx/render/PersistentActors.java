package io.github.carlosliszt.fx.render;

import com.github.bsideup.jabel.Desugar;
import io.github.carlosliszt.fx.actor.Actor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Atores das cenas criadas com {@code Timeline.persist()}.
 */
public final class PersistentActors {

    /**
     * Maior que o alcance normal, para o ator não piscar na borda.
     */
    static final double HIDE_DISTANCE = 64;
    private static final List<Entry> ENTRIES = new ArrayList<>();

    private PersistentActors() {
    }

    public static void add(Actor candidate, Effects effects) {
        if (!(candidate instanceof Persistent actor)) return;
        for (Entry entry : ENTRIES) {
            if (entry.actor() == actor) return;
        }
        ENTRIES.add(new Entry(actor, effects));
    }

    public static int size() {
        return ENTRIES.size();
    }

    /**
     * Mostra os atores a quem chegou perto e esconde de quem se afastou.
     */
    public static void refresh() {
        for (Iterator<Entry> iterator = ENTRIES.iterator(); iterator.hasNext(); ) {
            Entry entry = iterator.next();
            Persistent actor = entry.actor();
            if (actor.isRemoved()) {
                iterator.remove();
                continue;
            }
            Location where = actor.where();
            if (where.getWorld() == null) continue;

            for (Player player : where.getWorld().getPlayers()) {
                if (!player.isOnline() || !actor.shownTo(player)) continue;
                if (player.getLocation().distanceSquared(where) > HIDE_DISTANCE * HIDE_DISTANCE) actor.hideFrom(player);
            }
            for (Player player : entry.effects().audience(where)) {
                if (!actor.shownTo(player)) actor.showTo(player);
            }
        }
    }

    /**
     * O próximo {@link #refresh()} reenvia os atores a {@code player}.
     */
    public static void forget(Player player) {
        for (Entry entry : ENTRIES) {
            entry.actor().forget(player);
        }
    }

    public static void clear() {
        ENTRIES.clear();
    }

    @Desugar
    private record Entry(Persistent actor, Effects effects) {
    }
}
