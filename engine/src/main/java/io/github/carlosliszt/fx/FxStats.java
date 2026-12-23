package io.github.carlosliszt.fx;

import lombok.Getter;
import lombok.experimental.Accessors;

import org.bukkit.entity.Player;

/**
 * Custo de uma cena: o que ela mandou, quanto foi cortado pelo {@link FxBudget} e o pico. Aparece no
 * {@code /fx stats}.
 */
@Accessors(fluent = true)
public final class FxStats {

    private int particlesThisTick;
    @Getter
    private int particlesLastTick;
    private int peakParticles;
    @Getter
    private long totalParticles, droppedParticles, droppedEntities, droppedBlocks;
    @Getter
    private int entities, peakEntities, blocks;
    @Getter
    private int sounds;
    private int blockLimit = -1;

    /**
     * Fecha o tick: o que foi enviado vira "último tick".
     */
    void rollTick() {
        particlesLastTick = particlesThisTick;
        peakParticles = Math.max(peakParticles, particlesThisTick);
        particlesThisTick = 0;
    }

    /**
     * Reserva {@code cost} partículas para um jogador: respeita o teto da cena e o do jogador.
     */
    public boolean takeParticles(Player player, int cost) {
        if (particlesThisTick + cost > FxBudget.particlesPerScene() || !FxBudget.takePlayerParticles(player, cost)) {
            droppedParticles += cost;
            return false;
        }
        particlesThisTick += cost;
        totalParticles += cost;
        return true;
    }

    /**
     * Reserva {@code count} entidades falsas para a cena inteira.
     */
    public boolean takeEntities(int count) {
        if (entities + count > FxBudget.entitiesPerScene()) {
            droppedEntities += count;
            return false;
        }
        entities += count;
        peakEntities = Math.max(peakEntities, entities);
        return true;
    }

    public void releaseEntities(int count) {
        entities = Math.max(0, entities - count);
    }

    /**
     * Reserva um bloco falso novo; {@code false} se a cena já mudou blocos demais.
     */
    public boolean takeBlock() {
        if (blocks >= (blockLimit >= 0 ? blockLimit : FxBudget.blocksPerScene())) {
            droppedBlocks++;
            return false;
        }
        blocks++;
        return true;
    }

    /**
     * Teto de blocos falsos só desta cena (efeitos que constroem estruturas grandes); negativo usa o do
     * {@link FxBudget}.
     */
    public void limitBlocks(int max) {
        blockLimit = max;
    }

    public void releaseBlocks(int count) {
        blocks = Math.max(0, blocks - count);
    }

    public void countSound() {
        sounds++;
    }

    public int peakParticles() {
        return Math.max(peakParticles, particlesThisTick);
    }

    /**
     * Tudo o que os tetos cortaram: partículas, entidades e blocos.
     */
    public long dropped() {
        return droppedParticles + droppedEntities + droppedBlocks;
    }
}
