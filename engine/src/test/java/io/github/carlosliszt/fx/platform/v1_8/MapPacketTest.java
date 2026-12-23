package io.github.carlosliszt.fx.platform.v1_8;

import io.netty.buffer.Unpooled;
import net.minecraft.server.v1_8_R3.PacketDataSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MapPacketTest {

    @Test
    void writesTheChunkSections() throws Exception {
        byte[] data = {1, 2, 3, 4};
        PacketDataSerializer out = new PacketDataSerializer(Unpooled.buffer());
        LegacySections.mapPacket(-3, 7, 0b101, data).b(out);

        assertEquals(-3, out.readInt());
        assertEquals(7, out.readInt());
        assertFalse(out.readBoolean(), "não é a coluna inteira");
        assertEquals(0b101, out.readShort());
        assertArrayEquals(data, out.a());
        assertEquals(0, out.readableBytes());
    }
}
