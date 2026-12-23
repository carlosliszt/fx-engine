package io.github.carlosliszt.fx;

import com.github.bsideup.jabel.Desugar;
import org.bukkit.Material;

/**
 * Fake block, by {@link Material} or by its numeric 1.8 id.
 *
 * @param material block type; {@code null} when created by id
 * @param id       numeric id; only used without {@code material}
 * @param data     1.8 block data (color, direction...); 0 is the default state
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
     * Data for {@link FxParticle#BLOCK_CRACK} and {@link FxParticle#BLOCK_DUST}.
     */
    public int particleData() {
        if (material != null) throw new IllegalStateException("particleData() precisa de um bloco criado por FxBlock.legacy");
        return id | (data << 12);
    }
}
