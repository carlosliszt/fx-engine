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

class BlockModelTest {

    /**
     * Schematic mínimo: 3 de largura (x), 1 de altura, 2 de comprimento (z). Pedra em (0,0,0) e uma escada virada
     * para o norte (dado 3) em (2,0,1).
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
        // Largura e comprimento trocam.
        assertEquals(2, turned.width());
        assertEquals(3, turned.length());
        // (x, z) -> (comprimento - 1 - z, x): (0,0) vai para (1,0); (2,1) vai para (0,2).
        assertTrue(turned.cells().contains(new BlockModel.Cell(1, 0, 0, 1, 0)));
        // A escada virada para o norte (3) passa a apontar para o leste (0).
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
        assertEquals(0, BlockModel.quartersToFace(0, -1));   // norte
        assertEquals(1, BlockModel.quartersToFace(1, 0));    // leste
        assertEquals(2, BlockModel.quartersToFace(0.2, 1));  // sul
        assertEquals(3, BlockModel.quartersToFace(-1, 0.3)); // oeste
    }

    @Test
    void replacesLightSourcesWithoutLosingBlocks() throws IOException {
        // Cubo de pedra 5x5x5 com lava parada no centro.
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
        // O modelo pequeno não tem fonte de luz: continua igual.
        assertEquals(model.cells(), model.withoutLightSources().cells());
        assertTrue(BlockModel.emitsLight(90));
        assertTrue(BlockModel.emitsLight(11));
        assertFalse(BlockModel.emitsLight(95));
    }
}
