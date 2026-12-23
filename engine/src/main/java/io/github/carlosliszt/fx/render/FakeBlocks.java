package io.github.carlosliszt.fx.render;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import net.minecraft.server.v1_8_R3.ChunkCoordIntPair;
import net.minecraft.server.v1_8_R3.IBlockData;
import net.minecraft.server.v1_8_R3.PacketPlayOutMapChunk;
import net.minecraft.server.v1_8_R3.PacketPlayOutMultiBlockChange;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.util.*;
import java.util.function.Supplier;

/**
 * Blocks that only exist on the clients of an audience. Used by the celebrations that change the map (tsunami,
 * ice age...): the world itself is never modified and everything can be reverted by sending the real blocks.
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class FakeBlocks implements io.github.carlosliszt.fx.actor.Actor {

    private static final Field CHUNK_FIELD;
    private static final Field CHANGES_FIELD;

    /** Campos do pacote de pedaço de mapa: x, z, conteúdo e "coluna inteira" (o Spigot não tem setters). */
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

    private final Effects effects;
    private final World world;
    private final Supplier<Collection<Player>> audience;

    /**
     * Pending changes, by chunk: block key -> combined id (id | data << 12).
     */
    private final Map<Long, Map<Long, Integer>> pending = new HashMap<>();

    /**
     * O que cada posição mudada mostra agora, por pedaço (para montar pedaços de mapa com os blocos falsos).
     */
    private final Map<Long, Map<Long, Integer>> current = new HashMap<>();

    /**
     * Every position changed so far, so it can be reverted.
     */
    private final Set<Long> touched = new HashSet<>();

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    private static int keyX(long key) {
        return (int) (key >> 38) << 6 >> 6;
    }

    private static int keyY(long key) {
        return (int) (key & 0xFFF);
    }

    private static int keyZ(long key) {
        return (int) (key << 26 >> 38);
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    @SuppressWarnings("deprecation")
    public FakeBlocks set(int x, int y, int z, Material material, int data) {
        if (y < 0 || y > 255) return this;
        long key = key(x, y, z);
        // Posição nova conta no orçamento de blocos da cena; passando do teto, o bloco não muda.
        if (!touched.contains(key) && !effects.takeBlock()) return this;
        touched.add(key);
        int combined = material.getId() | (data << 12);
        long chunk = chunkKey(x >> 4, z >> 4);
        pending.computeIfAbsent(chunk, ignored -> new HashMap<>()).put(key, combined);
        current.computeIfAbsent(chunk, ignored -> new HashMap<>()).put(key, combined);
        return this;
    }

    /**
     * Pelo id numérico do bloco (estruturas lidas de schematic).
     */
    @SuppressWarnings("deprecation")
    public FakeBlocks set(int x, int y, int z, int id, int data) {
        Material material = Material.getMaterial(id);
        return material == null ? this : set(x, y, z, material, data);
    }

    public FakeBlocks set(Block block, Material material, int data) {
        return set(block.getX(), block.getY(), block.getZ(), material, data);
    }

    public boolean isTouched(int x, int y, int z) {
        return touched.contains(key(x, y, z));
    }

    /**
     * Sends the real block back for these positions.
     */
    @SuppressWarnings("deprecation")
    public FakeBlocks revert(Collection<Block> blocks) {
        for (Block block : blocks) {
            long key = key(block.getX(), block.getY(), block.getZ());
            if (touched.remove(key)) {
                effects.releaseBlocks(1);
                long chunk = chunkKey(block.getX() >> 4, block.getZ() >> 4);
                pending.computeIfAbsent(chunk, ignored -> new HashMap<>()).put(key, block.getTypeId() | (block.getData() << 12));
                Map<Long, Integer> fakes = current.get(chunk);
                if (fakes != null) fakes.remove(key);
            }
        }
        return this;
    }

    /**
     * Sends the real blocks back for every changed position.
     */
    @SuppressWarnings("deprecation")
    public FakeBlocks revertAll() {
        for (long key : touched) {
            Block block = world.getBlockAt(keyX(key), keyY(key), keyZ(key));
            pending.computeIfAbsent(chunkKey(block.getX() >> 4, block.getZ() >> 4), ignored -> new HashMap<>())
                    .put(key, block.getTypeId() | (block.getData() << 12));
        }
        effects.releaseBlocks(touched.size());
        touched.clear();
        current.clear();
        return this;
    }

    /**
     * A partir de quantos blocos mudados o fim da cena devolve pedaços inteiros do mapa em vez de bloco a bloco.
     */
    public static final int SECTION_RESTORE_THRESHOLD = 512;

    /**
     * Fim da cena: devolve os blocos reais a quem viu. Com muitos blocos mudados, reenvia os pedaços do mapa
     * ({@link #restoreSections()}), que chegam com a luz pronta e não fazem o cliente recalcular nada.
     */
    @Override
    public void despawn() {
        if (touched.size() >= SECTION_RESTORE_THRESHOLD) {
            restoreSections();
        } else {
            revertAll().flush();
        }
    }

    /**
     * Devolve o mundo real de uma vez: um pacote de pedaço de mapa (só as fatias de 16 blocos de altura que foram
     * mudadas) por coluna, já com a iluminação do servidor, mais os dados de placas, caveiras e afins dessas fatias.
     * Bem mais leve para o cliente que milhares de blocos avulsos, que fazem ele recalcular a luz um por um. Fatias
     * que no servidor são só ar vão vazias (senão o que estava ali ficaria no cliente para sempre).
     */
    @SuppressWarnings("deprecation")
    public FakeBlocks restoreSections() {
        Map<Long, Integer> masks = new HashMap<>();
        for (long key : touched) {
            masks.merge(chunkKey(keyX(key) >> 4, keyZ(key) >> 4), 1 << (keyY(key) >> 4), (a, b) -> a | b);
        }
        Set<Long> keys = new HashSet<>(touched);
        effects.releaseBlocks(touched.size());
        touched.clear();
        current.clear();
        pending.clear();

        List<Player> viewers = viewers();
        if (viewers.isEmpty()) return this;

        for (Map.Entry<Long, Integer> entry : masks.entrySet()) {
            int chunkX = (int) (entry.getKey() >> 32), chunkZ = (int) (long) entry.getKey();
            int mask = entry.getValue();
            Object packet = world.isChunkLoaded(chunkX, chunkZ) ? sectionPacket(chunkX, chunkZ, mask) : null;
            if (packet == null) {
                // Sem como montar o pedaço: bloco a bloco (ar, se o pedaço nem está carregado).
                for (long key : keys) {
                    if (chunkKey(keyX(key) >> 4, keyZ(key) >> 4) != entry.getKey()) continue;
                    int combined = 0;
                    if (world.isChunkLoaded(chunkX, chunkZ)) {
                        Block block = world.getBlockAt(keyX(key), keyY(key), keyZ(key));
                        combined = block.getTypeId() | (block.getData() << 12);
                    }
                    pending.computeIfAbsent(entry.getKey(), ignored -> new HashMap<>()).put(key, combined);
                }
                continue;
            }
            List<Object> packets = new ArrayList<>();
            packets.add(packet);
            net.minecraft.server.v1_8_R3.Chunk chunk = ((org.bukkit.craftbukkit.v1_8_R3.CraftChunk) world.getChunkAt(chunkX, chunkZ)).getHandle();
            for (net.minecraft.server.v1_8_R3.TileEntity tile : chunk.getTileEntities().values()) {
                if ((mask & (1 << (tile.getPosition().getY() >> 4))) == 0) continue;
                Object update = tile.getUpdatePacket();
                if (update != null) packets.add(update);
            }
            for (Player player : viewers) {
                for (Object each : packets) io.github.carlosliszt.fx.FxEngine.backend().send(player, each);
            }
        }
        flush();
        return this;
    }

    /**
     * Como {@link #flush()}, mas cada pedaço mudado vai como fatias inteiras de mapa (com os blocos falsos já dentro
     * e a luz do servidor), em vez de bloco a bloco. O cliente troca a fatia inteira sem recalcular a luz de cada
     * bloco: para estruturas grandes (milhares de blocos no ar) é o que evita o travamento. Custa mais rede (cada
     * fatia tem uns 12 KB antes da compressão), então serve para lotes grandes, não para poucos blocos.
     */
    public void flushAsSections() {
        if (pending.isEmpty()) return;
        List<Player> viewers = viewers();
        Map<Long, Map<Long, Integer>> leftover = new HashMap<>();
        for (Map.Entry<Long, Map<Long, Integer>> chunk : pending.entrySet()) {
            int chunkX = (int) (chunk.getKey() >> 32), chunkZ = (int) (long) chunk.getKey();
            int mask = 0;
            for (long key : chunk.getValue().keySet()) mask |= 1 << (keyY(key) >> 4);
            Object packet = world.isChunkLoaded(chunkX, chunkZ) ? sectionPacket(chunkX, chunkZ, mask) : null;
            if (packet == null) {
                leftover.put(chunk.getKey(), chunk.getValue());
                continue;
            }
            for (Player player : viewers) io.github.carlosliszt.fx.FxEngine.backend().send(player, packet);
        }
        pending.clear();
        // O que não deu para montar como fatia vai bloco a bloco.
        if (!leftover.isEmpty()) {
            pending.putAll(leftover);
            flush();
        }
    }

    private List<Player> viewers() {
        List<Player> viewers = new ArrayList<>();
        for (Player player : audience.get()) {
            if (player.isOnline() && player.getWorld() == world) viewers.add(player);
        }
        return viewers;
    }

    /**
     * Pacote de pedaço de mapa com as fatias {@code mask} da coluna: blocos e luz do servidor, com os blocos falsos
     * atuais por cima. Fatias que não existem no servidor (só ar) vão vazias e com luz do céu cheia. {@code null} se
     * o formato não for o esperado (aí quem chamou manda bloco a bloco).
     */
    private Object sectionPacket(int chunkX, int chunkZ, int mask) {
        try {
            net.minecraft.server.v1_8_R3.Chunk chunk = ((org.bukkit.craftbukkit.v1_8_R3.CraftChunk) world.getChunkAt(chunkX, chunkZ)).getHandle();
            net.minecraft.server.v1_8_R3.ChunkSection[] sections = chunk.getSections();
            boolean sky = world.getEnvironment() == World.Environment.NORMAL;

            int existing = 0;
            for (int section = 0; section < 16; section++) {
                if ((mask & (1 << section)) != 0 && sections[section] != null) existing |= 1 << section;
            }
            byte[] real = new byte[0];
            if (existing != 0) {
                net.minecraft.server.v1_8_R3.PacketPlayOutMapChunk.ChunkMap map =
                        net.minecraft.server.v1_8_R3.PacketPlayOutMapChunk.a(chunk, false, sky, existing);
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

            // Os blocos falsos por cima: 2 bytes por bloco (id << 4 | dado), na ordem y, z, x.
            Map<Long, Integer> fakes = current.get(chunkKey(chunkX, chunkZ));
            if (fakes != null) {
                int[] slot = new int[16];
                for (int section = 0, at = 0; section < 16; section++) {
                    slot[section] = (mask & (1 << section)) != 0 ? at++ : -1;
                }
                for (Map.Entry<Long, Integer> fake : fakes.entrySet()) {
                    long key = fake.getKey();
                    int y = keyY(key), at = slot[y >> 4];
                    if (at < 0) continue;
                    int combined = fake.getValue();
                    int value = ((combined & 0xFFF) << 4) | ((combined >> 12) & 0xF);
                    int offset = at * 8192 + ((((y & 15) << 8) | ((keyZ(key) & 15) << 4) | (keyX(key) & 15)) << 1);
                    data[offset] = (byte) (value & 0xFF);
                    data[offset + 1] = (byte) ((value >> 8) & 0xFF);
                }
            }

            return mapPacket(chunkX, chunkZ, mask, data);
        } catch (Throwable error) {
            return null;
        }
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

    public int touchedCount() {
        return touched.size();
    }

    /**
     * Sends the pending changes, one packet per chunk.
     */
    public void flush() {

        if (pending.isEmpty()) {
            return;
        }

        List<PacketPlayOutMultiBlockChange> packets = new ArrayList<>();

        for (Map.Entry<Long, Map<Long, Integer>> chunk : pending.entrySet()) {

            int chunkX = (int) (chunk.getKey() >> 32);
            int chunkZ = (int) (long) chunk.getKey();

            PacketPlayOutMultiBlockChange packet = new PacketPlayOutMultiBlockChange();
            PacketPlayOutMultiBlockChange.MultiBlockChangeInfo[] changes = new PacketPlayOutMultiBlockChange.MultiBlockChangeInfo[chunk.getValue().size()];

            int index = 0;

            for (Map.Entry<Long, Integer> change : chunk.getValue().entrySet()) {
                long key = change.getKey();
                short position = (short) ((keyX(key) & 15) << 12 | (keyZ(key) & 15) << 8 | keyY(key));
                IBlockData data = net.minecraft.server.v1_8_R3.Block.getByCombinedId(change.getValue());
                changes[index++] = packet.new MultiBlockChangeInfo(position, data);
            }

            try {
                CHUNK_FIELD.set(packet, new ChunkCoordIntPair(chunkX, chunkZ));
                CHANGES_FIELD.set(packet, changes);
            } catch (IllegalAccessException exception) {
                continue;
            }

            packets.add(packet);
        }

        pending.clear();

        for (Player player : audience.get()) {
            if (player.isOnline() && player.getWorld() == world) {
                for (PacketPlayOutMultiBlockChange packet : packets) {
                    io.github.carlosliszt.fx.FxEngine.backend().send(player, packet);
                }
            }
        }
    }
}
