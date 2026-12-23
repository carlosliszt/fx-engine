package io.github.carlosliszt.fx;

import lombok.Getter;
import lombok.experimental.Accessors;

import io.github.carlosliszt.fx.backend.FxBackend;
import io.github.carlosliszt.fx.backend.NmsBackend;
import io.github.carlosliszt.fx.render.PersistentActors;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.logging.Level;

/**
 * Roda todas as cenas num único relógio (um tick do servidor) e garante a limpeza: quando o mundo descarrega,
 * quando o dono de uma prévia privada sai e quando o plugin desliga.
 */
public final class FxEngine implements Listener {

    private static final Map<String, FxAnimation> REGISTRY = new LinkedHashMap<>();
    private static FxEngine instance;
    private static Plugin plugin;
    @Getter
    @Accessors(fluent = true)
    private static FxBackend backend = new NmsBackend();
    /**
     * Quem recebe os erros dos efeitos além do log (testes que precisam falhar quando um efeito quebra).
     */
    private static java.util.function.Consumer<Throwable> errorListener;

    private final List<Scene> scenes = new ArrayList<>();
    private BukkitTask task;
    private int ticks;

    private FxEngine() {
        Bukkit.getPluginManager().registerEvents(this, plugin());
    }

    /**
     * Liga a engine ao plugin que a carrega (agendador, eventos, log e o {@code fx.yml} da pasta dele). Chamado
     * uma vez, no onEnable.
     */
    public static void init(Plugin owner) {
        plugin = owner;
        FxConfig.load(new File(owner.getDataFolder(), "fx.yml"));
    }

    public static Plugin plugin() {
        if (plugin == null) throw new IllegalStateException("FxEngine.init(plugin) não foi chamado");
        return plugin;
    }

    /**
     * Troca o backend (testes usam o {@code RecordingBackend}).
     */
    public static void useBackend(FxBackend replacement) {
        backend = replacement == null ? new NmsBackend() : replacement;
    }

    /**
     * Também entrega cada erro de efeito para {@code listener} ({@code null} desliga). Para testes.
     */
    public static void onError(java.util.function.Consumer<Throwable> listener) {
        errorListener = listener;
    }

    public static void log(Throwable throwable) {
        if (errorListener != null) {
            errorListener.accept(throwable);
            return;
        }
        if (plugin != null) {
            plugin.getLogger().log(Level.SEVERE, "[fx] erro num efeito", throwable);
        } else {
            throwable.printStackTrace();
        }
    }

    public static synchronized FxEngine getInstance() {
        if (instance == null) instance = new FxEngine();
        return instance;
    }

    /* Registro ---------------------------------------------------------------------------------------------- */

    public static void register(FxAnimation... animations) {
        for (FxAnimation animation : animations) {
            REGISTRY.put(animation.id().toLowerCase(), animation);
        }
    }

    public static FxAnimation get(String id) {
        return id == null ? null : REGISTRY.get(id.toLowerCase());
    }

    public static Collection<String> ids() {
        return Collections.unmodifiableSet(REGISTRY.keySet());
    }

    /* Cenas ------------------------------------------------------------------------------------------------- */

    /**
     * Começa o efeito agora (o tick 0 roda nesta chamada).
     */
    public Scene play(FxAnimation animation, FxContext context) {
        Scene scene = new Scene(animation, context);
        try {
            scene.build();
        } catch (Throwable throwable) {
            log(throwable);
            scene.stop();
            return scene;
        }
        if (scene.update()) {
            scenes.add(scene);
            start();
        }
        return scene;
    }

    public List<Scene> scenes() {
        return Collections.unmodifiableList(scenes);
    }

    public void stop(Predicate<Scene> filter) {
        for (Scene scene : new ArrayList<>(scenes)) {
            if (filter.test(scene)) scene.stop();
        }
        scenes.removeIf(Scene::isStopped);
    }

    public void stopAll() {
        stop(scene -> true);
    }

    private void start() {
        if (task != null) return;
        task = Bukkit.getScheduler().runTaskTimer(plugin(), this::tick, 1L, 1L);
    }

    /**
     * Para tudo e desfaz o que está no cliente; chamado quando o plugin desliga.
     */
    public static void shutdown() {
        if (instance == null) return;
        instance.stopAll();
        PersistentActors.clear();
        if (instance.task != null) {
            instance.task.cancel();
            instance.task = null;
        }
    }

    private void tick() {
        FxBudget.newTick();
        for (Scene scene : new ArrayList<>(scenes)) {
            if (!scene.update()) scenes.remove(scene);
        }
        // Cenas persistentes: mostra os atores de novo a quem chegou perto (meio segundo de folga basta).
        if (++ticks % 10 == 0) PersistentActors.refresh();
        if (scenes.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        stop(scene -> scene.world() == event.getWorld());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        PersistentActors.forget(player);
        // Prévias privadas de quem saiu não têm mais ninguém para ver.
        stop(scene -> scene.context().viewers() != null && scene.context().viewers().stream().allMatch(viewer -> viewer == player));
    }

    /* O cliente perdeu as entidades falsas: o próximo refresh manda de novo os atores persistentes. */

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        PersistentActors.forget(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangeWorld(PlayerChangedWorldEvent event) {
        PersistentActors.forget(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        // Teleporte longo descarrega os chunks no cliente (e as entidades junto).
        if (event.getFrom().getWorld() != event.getTo().getWorld()
                || event.getFrom().distanceSquared(event.getTo()) > 64 * 64) {
            PersistentActors.forget(event.getPlayer());
        }
    }
}
