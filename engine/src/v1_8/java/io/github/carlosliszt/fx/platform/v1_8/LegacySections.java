/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.v1_8;

import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.platform.BlockKey;
import net.minecraft.server.v1_8_R3.Block;
import net.minecraft.server.v1_8_R3.Chunk;
import net.minecraft.server.v1_8_R3.ChunkCoordIntPair;
import net.minecraft.server.v1_8_R3.ChunkSection;
import net.minecraft.server.v1_8_R3.PacketPlayOutMapChunk;
import net.minecraft.server.v1_8_R3.PacketPlayOutMultiBlockChange;
import net.minecraft.server.v1_8_R3.TileEntity;
import org.bukkit.World;
import org.bukkit.craftbukkit.v1_8_R3.CraftChunk;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Sends many block changes at once, in block change and chunk packets.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class LegacySections {

    private static final Field CHUNK_FIELD;
    private static final Field CHANGES_FIELD;

    private static final Field[] MAP_FIELDS = new Field[4];

    static {
        try {
            for (int i = 0; i < MAP_FIELDS.length; i++) {
                MAP_FIELDS[i] = PacketPlayOutMapChunk.class.getDeclaredField(String.valueOf((char) ('a' + i)));
                MAP_FIELDS[i].setAccessible(true);
            }
            CHUNK_FIELD = PacketPlayOutMultiBlockChange.class.getDeclaredField("a");
            CHANGES_FIELD = PacketPlayOutMultiBlockChange.class.getDeclaredField("b");
            CHUNK_FIELD.setAccessible(true);
            CHANGES_FIELD.setAccessible(true);
        } catch (NoSuchFieldException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private LegacySections() {
    }

    static void sendBlocks(Collection<Player> viewers, int chunkX, int chunkZ, Map<Long, Object> states) {
        PacketPlayOutMultiBlockChange packet = new PacketPlayOutMultiBlockChange();
        PacketPlayOutMultiBlockChange.MultiBlockChangeInfo[] changes = new PacketPlayOutMultiBlockChange.MultiBlockChangeInfo[states.size()];
        int index = 0;
        for (Map.Entry<Long, Object> change : states.entrySet()) {
            long key = change.getKey();
            short position = (short) ((BlockKey.x(key) & 15) << 12 | (BlockKey.z(key) & 15) << 8 | BlockKey.y(key));
            changes[index++] = packet.new MultiBlockChangeInfo(position, Block.getByCombinedId((Integer) change.getValue()));
        }
        try {
            CHUNK_FIELD.set(packet, new ChunkCoordIntPair(chunkX, chunkZ));
            CHANGES_FIELD.set(packet, changes);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
        Packets.send(viewers, packet);
    }

    static boolean sendSections(World world, Collection<Player> viewers, int chunkX, int chunkZ, int mask,
                                Map<Long, Object> fakes, boolean withTiles) {
        if (!world.isChunkLoaded(chunkX, chunkZ)) return false;
        List<Object> packets = new ArrayList<>();
        try {
            Chunk chunk = ((CraftChunk) world.getChunkAt(chunkX, chunkZ)).getHandle();
            Object map = sectionPacket(world, chunk, chunkX, chunkZ, mask, fakes);
            if (map == null) return false;
            packets.add(map);
            if (withTiles) {
                for (TileEntity tile : chunk.getTileEntities().values()) {
                    if ((mask & (1 << (tile.getPosition().getY() >> 4))) == 0) continue;
                    Object update = tile.getUpdatePacket();
                    if (update != null) packets.add(update);
                }
            }
        } catch (Throwable error) {
            return false;
        }
        for (Player player : viewers) {
            for (Object packet : packets) FxEngine.backend().send(player, packet);
        }
        return true;
    }

    /**
     * Sections without blocks are sent empty, with sky light. {@code null} if the format is unknown.
     */
    private static Object sectionPacket(World world, Chunk chunk, int chunkX, int chunkZ, int mask, Map<Long, Object> fakes)
            throws IllegalAccessException {
        ChunkSection[] sections = chunk.getSections();
        boolean sky = world.getEnvironment() == World.Environment.NORMAL;

        int existing = 0;
        for (int section = 0; section < 16; section++) {
            if ((mask & (1 << section)) != 0 && sections[section] != null) existing |= 1 << section;
        }
        byte[] real = new byte[0];
        if (existing != 0) {
            PacketPlayOutMapChunk.ChunkMap map = PacketPlayOutMapChunk.a(chunk, false, sky, existing);
            if (map.b != existing) return null;
            real = map.a;
        }
        int realCount = Integer.bitCount(existing), count = Integer.bitCount(mask);
        int perSection = 8192 + 2048 + (sky ? 2048 : 0);
        if (real.length < realCount * perSection) return null;

        byte[] data = new byte[count * perSection];
        int index = 0, realIndex = 0;
        for (int section = 0; section < 16; section++) {
            if ((mask & (1 << section)) == 0) continue;
            if ((existing & (1 << section)) != 0) {
                System.arraycopy(real, realIndex * 8192, data, index * 8192, 8192);
                System.arraycopy(real, realCount * 8192 + realIndex * 2048, data, count * 8192 + index * 2048, 2048);
                if (sky) {
                    System.arraycopy(real, realCount * 10240 + realIndex * 2048, data, count * 10240 + index * 2048, 2048);
                }
                realIndex++;
            } else if (sky) {
                Arrays.fill(data, count * 10240 + index * 2048, count * 10240 + (index + 1) * 2048, (byte) 0xFF);
            }
            index++;
        }

        // 2 bytes per block (id << 4 | data), in y, z, x order.
        if (fakes != null) {
            int[] slot = new int[16];
            for (int section = 0, at = 0; section < 16; section++) {
                slot[section] = (mask & (1 << section)) != 0 ? at++ : -1;
            }
            for (Map.Entry<Long, Object> fake : fakes.entrySet()) {
                long key = fake.getKey();
                int y = BlockKey.y(key), at = slot[y >> 4];
                if (at < 0) continue;
                int combined = (Integer) fake.getValue();
                int value = ((combined & 0xFFF) << 4) | ((combined >> 12) & 0xF);
                int offset = at * 8192 + ((((y & 15) << 8) | ((BlockKey.z(key) & 15) << 4) | (BlockKey.x(key) & 15)) << 1);
                data[offset] = (byte) (value & 0xFF);
                data[offset + 1] = (byte) ((value >> 8) & 0xFF);
            }
        }
        return mapPacket(chunkX, chunkZ, mask, data);
    }

    static PacketPlayOutMapChunk mapPacket(int chunkX, int chunkZ, int mask, byte[] data) throws IllegalAccessException {
        PacketPlayOutMapChunk.ChunkMap map = new PacketPlayOutMapChunk.ChunkMap();
        map.a = data;
        map.b = mask;
        PacketPlayOutMapChunk packet = new PacketPlayOutMapChunk();
        MAP_FIELDS[0].set(packet, chunkX);
        MAP_FIELDS[1].set(packet, chunkZ);
        MAP_FIELDS[2].set(packet, map);
        MAP_FIELDS[3].set(packet, false);
        return packet;
    }
}
