package io.github.carlosliszt.fx.testing;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxBudget;
import io.github.carlosliszt.fx.FxConfig;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxStats;
import io.github.carlosliszt.fx.Scene;
import io.github.carlosliszt.fx.backend.RecordingBackend;
import net.minecraft.server.v1_8_R3.BlockPosition;
import net.minecraft.server.v1_8_R3.WorldData;
import net.minecraft.server.v1_8_R3.WorldProviderNormal;
import net.minecraft.server.v1_8_R3.WorldServer;
import net.minecraft.server.v1_8_R3.WorldSettings;
import net.minecraft.server.v1_8_R3.WorldType;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.spigotmc.SpigotWorldConfig;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * Mundo, jogador e servidor de mentira para rodar efeitos sem servidor, com o {@link RecordingBackend} no lugar dos
 * pacotes. O mundo é um {@link CraftWorld} de verdade criado sem construtor (os atores falsos precisam de um): uma
 * ilha quadrada de pedra (topo de grama em {@link #GROUND}, meia largura {@link #ISLAND}) no meio do void, como um
 * minigame; o {@code WorldServer} por trás só tem o mínimo para criar entidades NMS.
 * <p>
 * Uso: {@link #install()} uma vez, depois {@link #run} para cada efeito.
 */
public final class Headless {

    /** Altura do chão: o topo da ilha (grama) fica em {@code y = GROUND}. */
    public static final int GROUND = 63;
    /** Meia largura da ilha quadrada em volta da origem; fora dela é void. */
    public static final int ISLAND = 24;
    /** Espessura da ilha. */
    public static final int DEPTH = 6;

    private static RecordingBackend backend;

    private Headless() {
    }

    /**
     * Liga o backend de gravação, o {@code fx.yml} em memória e um servidor mínimo no {@link Bukkit}.
     */
    public static synchronized RecordingBackend install() {
        if (backend == null) {
            backend = new RecordingBackend();
            if (Bukkit.getServer() == null) Bukkit.setServer(HeadlessServer.create());
            // Registros de blocos e itens do NMS (o que o servidor faz ao ligar); sem isso, o WorldServer nem carrega.
            net.minecraft.server.v1_8_R3.DispenserRegistry.c();
        }
        backend.clear();
        FxEngine.useBackend(backend);
        FxConfig.load(null);
        return backend;
    }

    /* Execução ---------------------------------------------------------------------------------------------- */

    /**
     * Resultado de rodar um efeito até o fim.
     *
     * @param ticks    ticks do servidor que a cena levou
     * @param finished {@code true} se a cena acabou dentro do limite
     * @param errors   exceções que o efeito jogou (a engine as pega e para a cena)
     */
    public record Run(int ticks, boolean finished, List<Throwable> errors, FxStats stats, long packets) {
    }

    /**
     * Monta e roda a cena como a {@link FxEngine} faria (o tick 0 na montagem, um tick por vez depois), até ela
     * acabar ou passar de {@code limit} ticks. A cena é parada no fim, para os atores serem desfeitos.
     */
    public static Run run(FxAnimation animation, FxContext context, int limit) {
        return run(animation, context, limit, tick -> {});
    }

    /** Observa a saída depois de cada atualização, incluindo a montagem no tick zero. */
    public static Run run(FxAnimation animation, FxContext context, int limit, IntConsumer afterTick) {
        List<Throwable> errors = new ArrayList<>();
        FxEngine.onError(errors::add);
        long before = backend == null ? 0 : backend.sent().size();
        Scene scene = new Scene(animation, context);
        int ticks = 0;
        try {
            try {
                scene.build();
            } catch (Throwable throwable) {
                errors.add(throwable);
                scene.stop();
            }
            FxBudget.newTick();
            boolean running = !scene.isStopped() && scene.update();
            afterTick.accept(ticks);
            while (running && ticks < limit) {
                FxBudget.newTick();
                ticks++;
                running = scene.update();
                afterTick.accept(ticks);
            }
            boolean finished = !running;
            if (!finished) {
                scene.stop();
                afterTick.accept(ticks + 1);
            }
            long packets = backend == null ? 0 : backend.sent().size() - before;
            return new Run(ticks, finished, errors, scene.stats(), packets);
        } finally {
            FxEngine.onError(null);
        }
    }

    /* Mundo ------------------------------------------------------------------------------------------------- */

    /**
     * Mundo com uma ilha de pedra (grama no topo, em {@link #GROUND}) em volta da origem e void no resto.
     */
    public static World world() {
        try {
            HeadlessWorld world = (HeadlessWorld) allocate(HeadlessWorld.class);
            WorldServer handle = (WorldServer) allocate(HeadlessHandle.class);
            handle.worldData = new WorldData(new WorldSettings(1, WorldSettings.EnumGamemode.ADVENTURE,
                    false, false, WorldType.NORMAL), "headless");
            set(net.minecraft.server.v1_8_R3.World.class, handle, "worldProvider", allocate(WorldProviderNormal.class));
            set(net.minecraft.server.v1_8_R3.World.class, handle, "spigotConfig", allocate(SpigotWorldConfig.class));
            set(net.minecraft.server.v1_8_R3.World.class, handle, "random", new java.util.Random(1));
            // Entidades NMS pedem o pedaço ao mudar de lugar (só para carregá-lo): todo pedaço "está carregado".
            set(net.minecraft.server.v1_8_R3.World.class, handle, "chunkProvider", Proxy.newProxyInstance(Headless.class.getClassLoader(),
                    new Class<?>[]{net.minecraft.server.v1_8_R3.IChunkProvider.class}, (proxy, method, args) ->
                            method.getName().equals("isChunkLoaded") ? Boolean.TRUE : defaultValue(method)));
            world.handle = handle;
            world.players = List.of();
            world.id = UUID.randomUUID();
            return world;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("não deu para montar o mundo sem servidor", exception);
        }
    }

    public static void worldPlayers(World world, List<Player> players) {
        ((HeadlessWorld) world).players = List.copyOf(players);
    }

    public static int playerQueries(World world) {
        return ((HeadlessWorld) world).playerQueries;
    }

    /**
     * {@link CraftWorld} criado sem construtor (ver {@link Headless#world()}): só o que os efeitos usam.
     */
    static final class HeadlessWorld extends CraftWorld {

        WorldServer handle;
        UUID id;
        List<Player> players;
        int playerQueries;

        private HeadlessWorld() {
            super(null, null, null);
        }

        @Override
        public WorldServer getHandle() {
            return handle;
        }

        @Override
        public Block getBlockAt(int x, int y, int z) {
            return block(this, x, y, z);
        }

        @Override
        public Block getBlockAt(Location location) {
            return getBlockAt(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        }

        @Override
        public int getHighestBlockYAt(int x, int z) {
            return onIsland(x, z) ? GROUND + 1 : 0;
        }

        @Override
        public int getHighestBlockYAt(Location location) {
            return getHighestBlockYAt(location.getBlockX(), location.getBlockZ());
        }

        @Override
        public Block getHighestBlockAt(int x, int z) {
            return getBlockAt(x, getHighestBlockYAt(x, z), z);
        }

        @Override
        public Block getHighestBlockAt(Location location) {
            return getHighestBlockAt(location.getBlockX(), location.getBlockZ());
        }

        @Override
        public boolean isChunkLoaded(int x, int z) {
            return true;
        }

        @Override
        public Chunk getChunkAt(int x, int z) {
            // Sem pedaços de mapa: quem monta fatias cai para o envio bloco a bloco.
            throw new UnsupportedOperationException("mundo sem servidor não tem pedaços");
        }

        @Override
        public String getName() {
            return "headless";
        }

        @Override
        public UUID getUID() {
            return id;
        }

        @Override
        public Environment getEnvironment() {
            return Environment.NORMAL;
        }

        @Override
        public int getMaxHeight() {
            return 256;
        }

        @Override
        public int getSeaLevel() {
            return 64;
        }

        @Override
        public long getTime() {
            return 6000;
        }

        @Override
        public long getFullTime() {
            return 6000;
        }

        @Override
        public List<Player> getPlayers() {
            playerQueries++;
            return players;
        }

        @Override
        public List<Entity> getEntities() {
            return List.of();
        }

        @Override
        public Collection<Entity> getNearbyEntities(Location location, double x, double y, double z) {
            return List.of();
        }

        @Override
        public boolean equals(Object other) {
            return this == other;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }

        @Override
        public String toString() {
            return "HeadlessWorld";
        }
    }

    /**
     * O {@code WorldServer} por trás do mundo: responde o tipo de bloco pelo mesmo chão do {@link HeadlessWorld}.
     */
    static final class HeadlessHandle extends WorldServer {

        private HeadlessHandle() {
            super(null, null, null, 0, null, null, null);
        }

        @Override
        public BlockPosition getSpawn() {
            return new BlockPosition(0, GROUND + 1, 0);
        }

        @Override
        public net.minecraft.server.v1_8_R3.IBlockData getType(net.minecraft.server.v1_8_R3.BlockPosition position) {
            return net.minecraft.server.v1_8_R3.Block.getById(typeAt(position.getX(), position.getY(), position.getZ()).getId()).getBlockData();
        }

        @Override
        public net.minecraft.server.v1_8_R3.IBlockData getType(net.minecraft.server.v1_8_R3.BlockPosition position, boolean load) {
            return getType(position);
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean onIsland(int x, int z) {
        return Math.abs(x) <= ISLAND && Math.abs(z) <= ISLAND;
    }

    private static Material typeAt(int x, int y, int z) {
        if (y > GROUND || y <= GROUND - DEPTH || !onIsland(x, z)) return Material.AIR;
        return y == GROUND ? Material.GRASS : Material.STONE;
    }

    private static Block block(World world, int x, int y, int z) {
        Material type = typeAt(x, y, z);
        return (Block) Proxy.newProxyInstance(Headless.class.getClassLoader(), new Class<?>[]{Block.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getType" -> type;
            case "getTypeId" -> type.getId();
            case "getData" -> (byte) 0;
            case "getX" -> x;
            case "getY" -> y;
            case "getZ" -> z;
            case "getWorld" -> world;
            case "getLocation" -> {
                if (args == null || args.length == 0) yield new Location(world, x, y, z);
                Location target = (Location) args[0];
                if (target != null) {
                    target.setWorld(world);
                    target.setX(x);
                    target.setY(y);
                    target.setZ(z);
                    target.setYaw(0);
                    target.setPitch(0);
                }
                yield target;
            }
            case "getRelative" -> relative(world, x, y, z, args);
            case "isEmpty" -> type == Material.AIR;
            case "isLiquid" -> false;
            case "getLightLevel", "getLightFromSky" -> (byte) 15;
            case "getLightFromBlocks" -> (byte) 0;
            case "getBiome" -> org.bukkit.block.Biome.PLAINS;
            case "hashCode" -> ((x * 31) + y) * 31 + z;
            case "equals" -> args[0] instanceof Block other && other.getWorld() == world && other.getX() == x
                    && other.getY() == y && other.getZ() == z;
            case "toString" -> "Block(" + type + " " + x + "," + y + "," + z + ")";
            default -> defaultValue(method);
        });
    }

    private static Block relative(World world, int x, int y, int z, Object[] args) {
        if (args[0] instanceof BlockFace face) {
            int distance = args.length > 1 ? (int) args[1] : 1;
            return block(world, x + face.getModX() * distance, y + face.getModY() * distance, z + face.getModZ() * distance);
        }
        return block(world, x + (int) args[0], y + (int) args[1], z + (int) args[2]);
    }

    /* Jogador ----------------------------------------------------------------------------------------------- */

    /**
     * Jogador online parado em {@code at} (olhos 1,62 acima), que recebe pacotes pelo backend. É um
     * {@code CraftPlayer} sem entidade por trás (ver {@link HeadlessPlayer}).
     */
    public static Player player(Location at) {
        return HeadlessPlayer.create(at);
    }

    /* Reflexão ---------------------------------------------------------------------------------------------- */

    static Object defaultValue(Method method) {
        Class<?> type = method.getReturnType();
        if (type == List.class || type == Collection.class) return List.of();
        if (type == java.util.Set.class) return java.util.Set.of();
        if (type == java.util.Map.class) return java.util.Map.of();
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == void.class) return null;
        if (type == double.class) return 0D;
        if (type == float.class) return 0F;
        if (type == long.class) return 0L;
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == char.class) return (char) 0;
        return 0;
    }

    /**
     * Instância de {@code type} sem rodar construtor nenhum (campos zerados), para montar peças do servidor que os
     * testes só precisam que existam.
     */
    public static Object blank(Class<?> type) {
        try {
            return allocate(type);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Object allocate(Class<?> type) throws ReflectiveOperationException {
        Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type);
    }

    static void set(Class<?> owner, Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

}
