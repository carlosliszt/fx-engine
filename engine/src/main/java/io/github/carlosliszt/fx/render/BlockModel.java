package io.github.carlosliszt.fx.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import org.bukkit.Material;

/**
 * Estrutura de blocos lida de um {@code .schematic} (formato do MCEdit, ids do 1.8), para construir com
 * {@link FakeBlocks}. Pode ser girada em passos de 90° no sentido horário (visto de cima); a direção de escadas,
 * portões, alçapões, escadas de mão, funis, caveiras, troncos e do portal acompanha o giro.
 * <p>
 * Só lê o que precisa (tamanho, blocos e dados); entidades e tile entities são ignoradas. Não exige as tags de
 * deslocamento do WorldEdit, que muitos exportadores não gravam.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
@Accessors(fluent = true)
public final class BlockModel {

    /**
     * Um bloco da estrutura, em coordenadas locais já giradas (x para leste, z para sul, y para cima).
     */
    public record Cell(int x, int y, int z, int id, int data) {
    }

    @Getter
    private final int width, height, length;
    /** Blocos (sem ar), de baixo para cima. */
    @Getter
    private final List<Cell> cells;

    /**
     * Lê um {@code .schematic} (comprimido em gzip).
     */
    public static BlockModel load(InputStream input) throws IOException {
        Map<String, Object> root;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(input)))) {
            int type = in.readByte();
            if (type != 10) throw new IOException("Schematic inválido: a raiz não é um compound");
            in.readUTF();
            @SuppressWarnings("unchecked") Map<String, Object> read = (Map<String, Object>) readTag(in, type);
            root = read;
        }
        int width = number(root, "Width"), height = number(root, "Height"), length = number(root, "Length");
        byte[] blocks = bytes(root, "Blocks"), data = bytes(root, "Data");
        byte[] add = root.get("AddBlocks") instanceof byte[] extra ? extra : new byte[0];
        if (blocks.length != width * height * length || data.length != blocks.length) {
            throw new IOException("Schematic inválido: tamanho não bate com os blocos");
        }

        List<Cell> cells = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    int index = (y * length + z) * width + x;
                    int id = blocks[index] & 0xFF;
                    if ((index >> 1) < add.length) {
                        id |= ((index & 1) == 0 ? add[index >> 1] & 0x0F : (add[index >> 1] & 0xF0) >> 4) << 8;
                    }
                    if (id == 0) continue;
                    cells.add(new Cell(x, y, z, id, data[index] & 0x0F));
                }
            }
        }
        return new BlockModel(width, height, length, Collections.unmodifiableList(cells));
    }

    /**
     * A mesma estrutura girada {@code quarters} vezes 90° no sentido horário (visto de cima): o que apontava para
     * o norte passa a apontar para o leste.
     */
    public BlockModel rotate(int quarters) {
        int turns = Math.floorMod(quarters, 4);
        if (turns == 0) return this;
        BlockModel model = this;
        for (int i = 0; i < turns; i++) model = model.rotateOnce();
        return model;
    }

    private BlockModel rotateOnce() {
        List<Cell> rotated = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            // (x, z) -> (comprimento - 1 - z, x): a borda norte vira a borda leste.
            rotated.add(new Cell(length - 1 - cell.z(), cell.y(), cell.x(), cell.id(), rotateData(cell.id(), cell.data())));
        }
        return new BlockModel(length, height, width, Collections.unmodifiableList(rotated));
    }

    /**
     * Blocos que emitem luz. No 1.8 cada um deles faz o cliente recalcular a luz em volta (até ~15 blocos) na hora
     * em que chega, na thread principal: em estruturas grandes isso trava.
     */
    public static boolean emitsLight(int id) {
        return switch (id) {
            case 10, 11, 50, 51, 62, 74, 76, 89, 90, 91, 94, 119, 124, 130, 138, 169 -> true;
            default -> false;
        };
    }

    /**
     * A mesma estrutura sem blocos que emitem luz, cada um trocado por um parecido que não emite: portal vira vidro
     * roxo, lava vira bloco de redstone, pedra luminosa vira argila amarela, tochas somem. O efeito pode imitar o
     * brilho com partículas.
     */
    public BlockModel withoutLightSources() {
        List<Cell> result = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            if (!emitsLight(cell.id())) {
                result.add(cell);
                continue;
            }
            int[] substitute = switch (cell.id()) {
                case 90 -> new int[]{95, 10};           // portal -> vidro roxo
                case 10, 11 -> new int[]{152, 0};       // lava -> bloco de redstone
                case 89, 169 -> new int[]{159, 4};      // pedra luminosa / lanterna do mar -> argila amarela
                case 91 -> new int[]{86, cell.data()};  // abóbora acesa -> abóbora
                case 124 -> new int[]{123, 0};          // lâmpada acesa -> apagada
                case 62 -> new int[]{61, cell.data()};  // fornalha acesa -> apagada
                case 74 -> new int[]{73, 0};            // minério de redstone aceso -> apagado
                case 76 -> new int[]{75, cell.data()};  // tocha de redstone acesa -> apagada
                case 94 -> new int[]{93, cell.data()};  // repetidor ligado -> desligado
                case 138 -> new int[]{20, 0};           // sinalizador -> vidro
                default -> null;                        // tocha, fogo, portal do fim, baú do fim: some
            };
            if (substitute != null) result.add(new Cell(cell.x(), cell.y(), cell.z(), substitute[0], substitute[1]));
        }
        return new BlockModel(width, height, length, Collections.unmodifiableList(result));
    }

    /**
     * A mesma estrutura sem os blocos que ninguém vê: os cercados nos seis lados por blocos opacos e inteiros do
     * próprio modelo. Por fora fica igual, e o cliente recebe (e ilumina) bem menos blocos.
     */
    @SuppressWarnings("deprecation")
    public BlockModel withoutHiddenCells() {
        Set<Long> opaque = new HashSet<>();
        for (Cell cell : cells) {
            Material material = Material.getMaterial(cell.id());
            if (material != null && material.isOccluding()) opaque.add(pack(cell.x(), cell.y(), cell.z()));
        }
        List<Cell> result = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            int x = cell.x(), y = cell.y(), z = cell.z();
            boolean hidden = opaque.contains(pack(x, y, z))
                    && opaque.contains(pack(x + 1, y, z)) && opaque.contains(pack(x - 1, y, z))
                    && opaque.contains(pack(x, y + 1, z)) && opaque.contains(pack(x, y - 1, z))
                    && opaque.contains(pack(x, y, z + 1)) && opaque.contains(pack(x, y, z - 1));
            if (!hidden) result.add(cell);
        }
        return new BlockModel(width, height, length, Collections.unmodifiableList(result));
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x + 1024) << 40) | ((long) (y + 1024) << 20) | (z + 1024);
    }

    /**
     * Quantos giros de 90° levam o lado norte do modelo para a direção {@code (dx, dz)} (a mais próxima).
     */
    public static int quartersToFace(double dx, double dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? 1 : 3;
        return dz > 0 ? 2 : 0;
    }

    /**
     * Dado do bloco depois de um giro de 90° no sentido horário (norte → leste → sul → oeste → norte).
     */
    static int rotateData(int id, int data) {
        return switch (id) {
            // Escadas: 0 leste, 1 oeste, 2 sul, 3 norte; bit 4 = de cabeça para baixo.
            case 53, 67, 108, 109, 114, 128, 134, 135, 136, 156, 163, 164, 180 ->
                    (data & 0x4) | switch (data & 0x3) {
                        case 0 -> 2;   // leste -> sul
                        case 2 -> 1;   // sul -> oeste
                        case 1 -> 3;   // oeste -> norte
                        default -> 0;  // norte -> leste
                    };
            // Portões: 0 sul, 1 oeste, 2 norte, 3 leste (no sentido horário); resto são bits de aberto.
            case 107, 183, 184, 185, 186, 187 -> (data & ~0x3) | ((data + 1) & 0x3);
            // Alçapões: 0 sul, 1 norte, 2 leste, 3 oeste; bits 4 e 8 são aberto e metade de cima.
            case 96, 167 -> (data & ~0x3) | switch (data & 0x3) {
                case 0 -> 3;   // sul -> oeste
                case 3 -> 1;   // oeste -> norte
                case 1 -> 2;   // norte -> leste
                default -> 0;  // leste -> sul
            };
            // Presos na parede (escada de mão, placa, fornalha, baú, caveira na parede, funil): 2 norte, 3 sul,
            // 4 oeste, 5 leste.
            case 65, 68, 61, 62, 23, 54, 130, 146, 158, 144, 154 -> (data & ~0x7) | facing(data & 0x7);
            // Tochas: 1 leste, 2 oeste, 3 sul, 4 norte.
            case 50, 75, 76 -> switch (data) {
                case 1 -> 3;
                case 3 -> 2;
                case 2 -> 4;
                case 4 -> 1;
                default -> data;
            };
            // Placa no chão: 16 posições.
            case 63 -> (data + 4) & 0xF;
            // Troncos: eixo nos bits 4/8 (x/z) trocam.
            case 17, 162 -> switch (data & 0xC) {
                case 0x4 -> (data & 0x3) | 0x8;
                case 0x8 -> (data & 0x3) | 0x4;
                default -> data;
            };
            // Portal: 1 eixo x, 2 eixo z.
            case 90 -> data == 2 ? 1 : 2;
            default -> data;
        };
    }

    private static int facing(int value) {
        return switch (value) {
            case 2 -> 5;   // norte -> leste
            case 5 -> 3;   // leste -> sul
            case 3 -> 4;   // sul -> oeste
            case 4 -> 2;   // oeste -> norte
            default -> value;
        };
    }

    /* NBT ---------------------------------------------------------------------------------------------------- */

    private static int number(Map<String, Object> root, String key) throws IOException {
        if (!(root.get(key) instanceof Number number)) throw new IOException("Schematic sem a tag " + key);
        return number.intValue();
    }

    private static byte[] bytes(Map<String, Object> root, String key) throws IOException {
        if (!(root.get(key) instanceof byte[] value)) throw new IOException("Schematic sem a tag " + key);
        return value;
    }

    private static Object readTag(DataInputStream in, int type) throws IOException {
        switch (type) {
            case 1: return in.readByte();
            case 2: return in.readShort();
            case 3: return in.readInt();
            case 4: return in.readLong();
            case 5: return in.readFloat();
            case 6: return in.readDouble();
            case 7: {
                byte[] value = new byte[in.readInt()];
                in.readFully(value);
                return value;
            }
            case 8: return in.readUTF();
            case 9: {
                int elementType = in.readByte();
                int size = in.readInt();
                List<Object> list = new ArrayList<>(Math.max(0, size));
                for (int i = 0; i < size; i++) list.add(readTag(in, elementType));
                return list;
            }
            case 10: {
                Map<String, Object> compound = new LinkedHashMap<>();
                while (true) {
                    int childType = in.readByte();
                    if (childType == 0) break;
                    String name = in.readUTF();
                    compound.put(name, readTag(in, childType));
                }
                return compound;
            }
            case 11: {
                int size = in.readInt();
                int[] value = new int[size];
                for (int i = 0; i < size; i++) value[i] = in.readInt();
                return value;
            }
            default: throw new IOException("Tag NBT desconhecida: " + type);
        }
    }
}
