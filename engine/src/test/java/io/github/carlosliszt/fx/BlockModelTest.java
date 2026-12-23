/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.render.BlockModel;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Reading and rotating block models.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class BlockModelTest {

    /**
     * Minimal schematic: 3 wide (x), 1 high, 2 long (z). Stone at (0,0,0) and a stair facing
     * north (data 3) at (2,0,1).
     */
    private static InputStream tiny() throws IOException {
        int width = 3, height = 1, length = 2;
        byte[] blocks = new byte[width * height * length], data = new byte[blocks.length];
        blocks[0] = 1;
        int stair = (0 * length + 1) * width + 2;
        blocks[stair] = (byte) 134;
        data[stair] = 3;

        return schematic(width, height, length, blocks, data);
    }

    private static byte[] filled(int size) {
        byte[] blocks = new byte[size];
        Arrays.fill(blocks, (byte) 1);
        return blocks;
    }

    private static InputStream schematic(int width, int height, int length, byte[] blocks, byte[] data) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(raw))) {
            out.writeByte(10);
            out.writeUTF("Schematic");
            out.writeByte(2); out.writeUTF("Width"); out.writeShort(width);
            out.writeByte(2); out.writeUTF("Height"); out.writeShort(height);
            out.writeByte(2); out.writeUTF("Length"); out.writeShort(length);
            out.writeByte(8); out.writeUTF("Materials"); out.writeUTF("Alpha");
            out.writeByte(7); out.writeUTF("Blocks"); out.writeInt(blocks.length); out.write(blocks);
            out.writeByte(7); out.writeUTF("Data"); out.writeInt(data.length); out.write(data);
            out.writeByte(9); out.writeUTF("Entities"); out.writeByte(10); out.writeInt(0);
            out.writeByte(0);
        }
        return new ByteArrayInputStream(raw.toByteArray());
    }

    @Test
    void loadsCellsWithoutAir() throws IOException {
        BlockModel model = BlockModel.load(tiny());
        assertEquals(3, model.width());
        assertEquals(2, model.length());
        assertEquals(2, model.cells().size());
        assertEquals(new BlockModel.Cell(0, 0, 0, 1, 0), model.cells().get(0));
        assertEquals(new BlockModel.Cell(2, 0, 1, 134, 3), model.cells().get(1));
    }

    @Test
    void rotatesPositionsAndFacing() throws IOException {
        BlockModel turned = BlockModel.load(tiny()).rotate(1);
        // Width and length are swapped.
        assertEquals(2, turned.width());
        assertEquals(3, turned.length());
        // (x, z) -> (length - 1 - z, x): (0,0) goes to (1,0); (2,1) goes to (0,2).
        assertTrue(turned.cells().contains(new BlockModel.Cell(1, 0, 0, 1, 0)));
        // The stair facing north (3) now faces east (0).
        assertTrue(turned.cells().contains(new BlockModel.Cell(0, 0, 2, 134, 0)));
    }

    @Test
    void fourTurnsAreTheIdentity() throws IOException {
        BlockModel model = BlockModel.load(tiny());
        BlockModel full = model.rotate(1).rotate(1).rotate(1).rotate(1);
        assertEquals(model.cells(), full.cells());
        assertSame(model, model.rotate(4));
    }

    @Test
    void picksTheQuarterThatFacesADirection() {
        assertEquals(0, BlockModel.quartersToFace(0, -1));   // north
        assertEquals(1, BlockModel.quartersToFace(1, 0));    // east
        assertEquals(2, BlockModel.quartersToFace(0.2, 1));  // south
        assertEquals(3, BlockModel.quartersToFace(-1, 0.3)); // west
    }

    @Test
    void replacesLightSourcesWithoutLosingBlocks() throws IOException {
        // 5x5x5 stone cube with still lava in the center.
        byte[] blocks = filled(125);
        blocks[62] = 11;
        BlockModel cube = BlockModel.load(schematic(5, 5, 5, blocks, new byte[125]));
        assertEquals(1, cube.cells().stream().filter(cell -> BlockModel.emitsLight(cell.id())).count());

        BlockModel dark = cube.withoutLightSources();
        assertEquals(125, dark.cells().size());
        assertEquals(0, dark.cells().stream().filter(cell -> BlockModel.emitsLight(cell.id())).count());
    }

    @Test
    void keepsOnlyTheShellOfASolidModel() throws IOException {
        BlockModel solid = BlockModel.load(schematic(5, 5, 5, filled(125), new byte[125]));
        BlockModel shell = solid.withoutHiddenCells();
        assertEquals(125 - 27, shell.cells().size());
        assertTrue(solid.cells().containsAll(shell.cells()));
        assertEquals(125, solid.rotate(1).cells().size());
    }

    @Test
    void lightSourcesAreReplacedInPlace() throws IOException {
        BlockModel model = BlockModel.load(tiny());
        // The small model has no light source: it stays the same.
        assertEquals(model.cells(), model.withoutLightSources().cells());
        assertTrue(BlockModel.emitsLight(90));
        assertTrue(BlockModel.emitsLight(11));
        assertFalse(BlockModel.emitsLight(95));
    }
}
