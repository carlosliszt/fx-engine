package io.github.carlosliszt.fx.render;

import io.github.carlosliszt.fx.actor.Actor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Atores de cenas persistentes ({@code Timeline.persist()}): ficam no mapa por muito tempo (a partida inteira), então
 * precisam ser mostrados de novo a quem chega perto depois, a quem se afastou e voltou (o cliente descarta o que
 * estava no chunk) e a quem renasceu ou trocou de mundo. A engine chama {@link #refresh()} periodicamente.
 */
public final class PersistentActors {

    /**
     * Longe assim, o ator sai do cliente (o chunk já deve ter saído da memória dele); volta ao chegar no alcance
     * normal dos efeitos. A folga evita mandar e tirar de novo quem fica na borda.
     */
    static final double HIDE_DISTANCE = 64;
    private static final List<Entry> ENTRIES = new ArrayList<>();

    private PersistentActors() {
    }

    /**
     * Registra o ator se ele sabe se mostrar de novo ({@link Persistent}); os outros são ignorados.
     */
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
     * Mostra cada ator a quem está perto e ainda não o tem, e tira de quem foi para longe.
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
     * O cliente de {@code player} perdeu tudo (renasceu, trocou de mundo, saiu): o próximo {@link #refresh()} manda
     * de novo o que estiver perto.
     */
    public static void forget(Player player) {
        for (Entry entry : ENTRIES) {
            entry.actor().forget(player);
        }
    }

    /**
     * Esvazia o registro (o plugin desligou; as cenas já tiraram os atores do cliente).
     */
    public static void clear() {
        ENTRIES.clear();
    }

    private record Entry(Persistent actor, Effects effects) {
    }
}
