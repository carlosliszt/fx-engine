package io.github.carlosliszt.fx.render;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Transformação de blocos em onda: os blocos em volta de um ponto mudam (só no cliente, por {@link FakeBlocks}), do
 * mais perto para o mais longe, e depois voltam ao normal na mesma ordem (ou ao contrário). Serve para efeitos que
 * mexem no cenário: petrificar uma base, transformar tudo em ouro, congelar, apodrecer...
 * <p>
 * Os blocos não mudam de forma (cheio continua cheio), então ninguém fica preso nem cai por causa da transformação.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class BlockMorph {

    /**
     * Bloco de destino; {@code null} deixa aquele bloco como está.
     */
    public record Look(Material material, int data) {
    }

    private final FakeBlocks blocks;
    private final List<Block> targets;
    private int changed, reverted;

    /**
     * Blocos cheios num cilindro em volta de {@code center} ({@code radius} na horizontal, de {@code below} blocos
     * abaixo até {@code above} acima), ordenados do centro para fora.
     */
    public static BlockMorph around(FakeBlocks blocks, Location center, int radius, int below, int above, Predicate<Block> include) {
        World world = center.getWorld();
        List<Block> found = new ArrayList<>();
        int cx = center.getBlockX(), cy = center.getBlockY(), cz = center.getBlockZ();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x * x + z * z > radius * radius) continue;
                for (int y = -below; y <= above; y++) {
                    Block block = world.getBlockAt(cx + x, cy + y, cz + z);
                    Material type = block.getType();
                    if (type == Material.AIR || !type.isOccluding() || !include.test(block)) continue;
                    found.add(block);
                }
            }
        }
        found.sort((a, b) -> Double.compare(distance(a, center), distance(b, center)));
        return new BlockMorph(blocks, found);
    }

    private static double distance(Block block, Location center) {
        double dx = block.getX() + 0.5 - center.getX(), dy = (block.getY() + 0.5 - center.getY()) * 1.5, dz = block.getZ() + 0.5 - center.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    public int size() {
        return targets.size();
    }

    public List<Block> blocks() {
        return Collections.unmodifiableList(targets);
    }

    /**
     * Transforma até a fração {@code progress} (0 a 1) dos blocos, do centro para fora. Devolve os que mudaram agora
     * (para soltar partículas neles).
     */
    public List<Block> spread(double progress, Function<Block, Look> look) {
        int target = (int) Math.ceil(targets.size() * Math.max(0, Math.min(1, progress)));
        List<Block> now = new ArrayList<>();
        for (; changed < target; changed++) {
            Block block = targets.get(changed);
            Look to = look.apply(block);
            if (to == null) continue;
            blocks.set(block, to.material(), to.data());
            now.add(block);
        }
        if (!now.isEmpty()) blocks.flush();
        return now;
    }

    /**
     * Desfaz até a fração {@code progress} dos blocos transformados; {@code outsideIn} começa pelas bordas.
     */
    public List<Block> recede(double progress, boolean outsideIn) {
        int target = (int) Math.ceil(changed * Math.max(0, Math.min(1, progress)));
        List<Block> now = new ArrayList<>();
        for (; reverted < target; reverted++) {
            int index = outsideIn ? changed - 1 - reverted : reverted;
            now.add(targets.get(index));
        }
        if (!now.isEmpty()) blocks.revert(now).flush();
        return now;
    }
}
