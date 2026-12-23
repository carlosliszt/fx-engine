/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import io.netty.buffer.Unpooled;
import net.minecraft.server.v1_8_R3.PacketDataSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Contents of the 1.8 chunk packet.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
class MapPacketTest {

    @Test
    void writesTheChunkSections() throws Exception {
        byte[] data = {1, 2, 3, 4};
        PacketDataSerializer out = new PacketDataSerializer(Unpooled.buffer());
        LegacySections.mapPacket(-3, 7, 0b101, data).b(out);

        assertEquals(-3, out.readInt());
        assertEquals(7, out.readInt());
        assertFalse(out.readBoolean(), "not the full column");
        assertEquals(0b101, out.readShort());
        assertArrayEquals(data, out.a());
        assertEquals(0, out.readableBytes());
    }
}
