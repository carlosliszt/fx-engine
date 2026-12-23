package io.github.carlosliszt.fx;

import lombok.Getter;
import lombok.experimental.Accessors;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tetos de custo. Partículas valem por tick (uma rajada de 30 conta 30); entidades e blocos valem pela cena
 * inteira. O que passa do teto é cortado e contado em {@link FxStats#dropped()}: o efeito fica mais pobre, mas o
 * servidor e o cliente não sofrem. Os valores vêm do {@code fx.yml} (seção {@code budget}).
 */
@Accessors(fluent = true)
public final class FxBudget {

    @Getter
    private static int particlesPerScene = 600;
    @Getter
    private static int particlesPerPlayer = 1500;
    @Getter
    private static int entitiesPerScene = 160;
    @Getter
    private static int blocksPerScene = 6000;

    private static final Map<UUID, Integer> playerParticles = new HashMap<>();
    /** Marca compartilhada por todos os passos da engine no mesmo tick do servidor. */
    @Getter
    private static long tick;

    private FxBudget() {
    }

    public static void configure(int scene, int player, int entities, int blocks) {
        particlesPerScene = Math.max(1, scene);
        particlesPerPlayer = Math.max(1, player);
        entitiesPerScene = Math.max(1, entities);
        blocksPerScene = Math.max(1, blocks);
    }

    /**
     * Novo tick do servidor: zera a conta de partículas por jogador (a da cena é zerada pela própria cena).
     */
    public static void newTick() {
        tick++;
        playerParticles.clear();
    }

    /**
     * Reserva {@code cost} partículas para o jogador neste tick; {@code false} se passaria do teto.
     */
    static boolean takePlayerParticles(Player player, int cost) {
        UUID id = player.getUniqueId();
        int used = playerParticles.getOrDefault(id, 0);
        if (used + cost > particlesPerPlayer) return false;
        playerParticles.put(id, used + cost);
        return true;
    }
}
