package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Material;

/**
 * Bloco falso, por {@link Material} ou pelo id numérico da 1.8.
 *
 * @param material tipo do bloco; {@code null} quando veio por id
 * @param id       id numérico; só vale sem {@code material}
 * @param data     dado do bloco como no 1.8 (cor, direção...); 0 é o estado padrão
 */
@Desugar
public record FxBlock(Material material, int id, int data) {

    public static FxBlock of(Material material) {
        return new FxBlock(material, 0, 0);
    }

    public static FxBlock of(Material material, int data) {
        return new FxBlock(material, 0, data);
    }

    public static FxBlock legacy(int id, int data) {
        return new FxBlock(null, id, data);
    }

    /**
     * Dado usado por {@link FxParticle#BLOCK_CRACK} e {@link FxParticle#BLOCK_DUST}.
     */
    public int particleData() {
        if (material != null) throw new IllegalStateException("particleData() precisa de um bloco criado por FxBlock.legacy");
        return id | (data << 12);
    }
}
