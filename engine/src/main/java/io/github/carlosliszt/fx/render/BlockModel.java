/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.render;

import com.github.bsideup.jabel.Desugar;
import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.platform.Platform;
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


/**
 * Structure from an MCEdit {@code .schematic}. Entities and tile entities are ignored.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
@Accessors(fluent = true)
public final class BlockModel {

    /**
     * Block in local coordinates, already rotated.
     */
    @Desugar
    public record Cell(int x, int y, int z, int id, int data) {
    }

    @Getter
    private final int width, height, length;
    /** Without air, from bottom to top. */
    @Getter
    private final List<Cell> cells;

    public static BlockModel load(InputStream input) throws IOException {
        Map<String, Object> root;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(input)))) {
            int type = in.readByte();
            if (type != 10) throw new IOException("Invalid schematic: the root is not a compound");
            in.readUTF();
            @SuppressWarnings("unchecked") Map<String, Object> read = (Map<String, Object>) readTag(in, type);
            root = read;
        }
        int width = number(root, "Width"), height = number(root, "Height"), length = number(root, "Length");
        byte[] blocks = bytes(root, "Blocks"), data = bytes(root, "Data");
        byte[] add = root.get("AddBlocks") instanceof byte[] extra ? extra : new byte[0];
        if (blocks.length != width * height * length || data.length != blocks.length) {
            throw new IOException("Invalid schematic: size does not match the blocks");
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
     * Rotates clockwise in 90° steps.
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
            // (x, z) -> (length - 1 - z, x): the north edge becomes the east edge.
            rotated.add(new Cell(length - 1 - cell.z(), cell.y(), cell.x(), cell.id(), rotateData(cell.id(), cell.data())));
        }
        return new BlockModel(length, height, width, Collections.unmodifiableList(rotated));
    }

    /**
     * On 1.8, each of these makes the client recalculate the light around it.
     */
    public static boolean emitsLight(int id) {
        return switch (id) {
            case 10, 11, 50, 51, 62, 74, 76, 89, 90, 91, 94, 119, 124, 130, 138, 169 -> true;
            default -> false;
        };
    }

    /**
     * Swaps light-emitting blocks for similar ones, so large structures don't freeze the client.
     */
    public BlockModel withoutLightSources() {
        List<Cell> result = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            if (!emitsLight(cell.id())) {
                result.add(cell);
                continue;
            }
            int[] substitute = switch (cell.id()) {
                case 90 -> new int[]{95, 10};           // portal -> purple glass
                case 10, 11 -> new int[]{152, 0};       // lava -> redstone block
                case 89, 169 -> new int[]{159, 4};      // glowstone / sea lantern -> yellow clay
                case 91 -> new int[]{86, cell.data()};  // jack o'lantern -> pumpkin
                case 124 -> new int[]{123, 0};          // lit lamp -> unlit
                case 62 -> new int[]{61, cell.data()};  // lit furnace -> unlit
                case 74 -> new int[]{73, 0};            // lit redstone ore -> unlit
                case 76 -> new int[]{75, cell.data()};  // lit redstone torch -> unlit
                case 94 -> new int[]{93, cell.data()};  // powered repeater -> unpowered
                case 138 -> new int[]{20, 0};           // beacon -> glass
                default -> null;                        // torch, fire, end portal, ender chest: removed
            };
            if (substitute != null) result.add(new Cell(cell.x(), cell.y(), cell.z(), substitute[0], substitute[1]));
        }
        return new BlockModel(width, height, length, Collections.unmodifiableList(result));
    }

    /**
     * Removes blocks surrounded by opaque blocks on all six sides.
     */
    public BlockModel withoutHiddenCells() {
        Platform platform = FxEngine.platform();
        Set<Long> opaque = new HashSet<>();
        for (Cell cell : cells) {
            if (platform.occluding(FxBlock.legacy(cell.id(), cell.data()))) opaque.add(pack(cell.x(), cell.y(), cell.z()));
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
     * Turns needed for the north side to face {@code (dx, dz)}.
     */
    public static int quartersToFace(double dx, double dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? 1 : 3;
        return dz > 0 ? 2 : 0;
    }

    /**
     * Block data after a 90° turn.
     */
    static int rotateData(int id, int data) {
        return switch (id) {
            // Stairs: 0 east, 1 west, 2 south, 3 north; bit 4 = upside down.
            case 53, 67, 108, 109, 114, 128, 134, 135, 136, 156, 163, 164, 180 ->
                    (data & 0x4) | switch (data & 0x3) {
                        case 0 -> 2;   // east -> south
                        case 2 -> 1;   // south -> west
                        case 1 -> 3;   // west -> north
                        default -> 0;  // north -> east
                    };
            // Fence gates: 0 south, 1 west, 2 north, 3 east (clockwise); the other bits mean open.
            case 107, 183, 184, 185, 186, 187 -> (data & ~0x3) | ((data + 1) & 0x3);
            // Trapdoors: 0 south, 1 north, 2 east, 3 west; bits 4 and 8 are open and top half.
            case 96, 167 -> (data & ~0x3) | switch (data & 0x3) {
                case 0 -> 3;   // south -> west
                case 3 -> 1;   // west -> north
                case 1 -> 2;   // north -> east
                default -> 0;  // east -> south
            };
            // Wall-mounted (ladder, sign, furnace, chest, wall skull, hopper): 2 north, 3 south,
            // 4 west, 5 east.
            case 65, 68, 61, 62, 23, 54, 130, 146, 158, 144, 154 -> (data & ~0x7) | facing(data & 0x7);
            // Torches: 1 east, 2 west, 3 south, 4 north.
            case 50, 75, 76 -> switch (data) {
                case 1 -> 3;
                case 3 -> 2;
                case 2 -> 4;
                case 4 -> 1;
                default -> data;
            };
            // Standing sign: 16 positions.
            case 63 -> (data + 4) & 0xF;
            // Logs: swaps the axis in bits 4/8 (x/z).
            case 17, 162 -> switch (data & 0xC) {
                case 0x4 -> (data & 0x3) | 0x8;
                case 0x8 -> (data & 0x3) | 0x4;
                default -> data;
            };
            // Portal: 1 x axis, 2 z axis.
            case 90 -> data == 2 ? 1 : 2;
            default -> data;
        };
    }

    private static int facing(int value) {
        return switch (value) {
            case 2 -> 5;   // north -> east
            case 5 -> 3;   // east -> south
            case 3 -> 4;   // south -> west
            case 4 -> 2;   // west -> north
            default -> value;
        };
    }

    private static int number(Map<String, Object> root, String key) throws IOException {
        if (!(root.get(key) instanceof Number number)) throw new IOException("Schematic is missing the tag " + key);
        return number.intValue();
    }

    private static byte[] bytes(Map<String, Object> root, String key) throws IOException {
        if (!(root.get(key) instanceof byte[] value)) throw new IOException("Schematic is missing the tag " + key);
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
            default: throw new IOException("Unknown NBT tag: " + type);
        }
    }
}
