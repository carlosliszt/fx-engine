package io.github.carlosliszt.fx.render;

import lombok.Getter;
import lombok.experimental.Accessors;

import io.github.carlosliszt.fx.FxBudget;
import io.github.carlosliszt.fx.FxColors;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxStats;
import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.Scene;
import io.github.carlosliszt.fx.actor.Actor;
import net.minecraft.server.v1_8_R3.*;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftFirework;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

/**
 * Ferramentas visuais dos efeitos: nada muda no mundo e ninguém leva dano. Tudo vai para quem está perto do
 * efeito ou só para um público fixo.
 * <p>
 * Um {@code Effects} criado dentro de uma {@link Scene} (pela própria cena ou por {@link #of} enquanto ela roda)
 * fica preso a ela: {@link #repeat} e os atrasos andam no relógio da cena (param, pausam e ficam lentos junto),
 * o que ele cria é removido quando a cena acaba e tudo conta no orçamento dela ({@link FxStats}). Fora de uma
 * cena, funciona sozinho pelo agendador do Bukkit, como antes.
 */
public final class Effects {

    /**
     * Quantas noites de efeito cada jogador está vendo agora (para só voltar ao dia quando a última acabar).
     */
    private static final java.util.Map<java.util.UUID, Integer> NIGHTS = new java.util.HashMap<>();

    private static final double VIEW_DISTANCE = 48;
    private static final double AUDIENCE_MARGIN = 64;
    private static final double ANCHOR_RADIUS = VIEW_DISTANCE + AUDIENCE_MARGIN;

    private record Audience(Location anchor, List<Player> worldPlayers, List<Player> nearAnchor) {
    }

    private final Collection<Player> viewers;
    @Getter
    @Accessors(fluent = true)
    private final Scene scene;
    /**
     * Quem, entre os que estariam no público, recebe os efeitos; {@code null} para todos.
     */
    private final Predicate<Player> filter;
    private final java.util.Map<World, Audience> audienceByWorld = new java.util.IdentityHashMap<>();
    private long audienceTick = Long.MIN_VALUE;
    private final java.util.Map<String, Color> colors = new java.util.HashMap<>();

    private Effects(Collection<Player> viewers, Scene scene, Predicate<Player> filter) {
        this.viewers = viewers;
        this.scene = scene;
        this.filter = filter;
    }

    /**
     * @param viewers quem vê os efeitos; {@code null} para todos perto de cada efeito
     */
    public static Effects of(Collection<Player> viewers) {
        return new Effects(viewers, Scene.current(), null);
    }

    /**
     * O {@code Effects} de uma cena (usado pela própria cena).
     */
    public static Effects forScene(Collection<Player> viewers, Scene scene) {
        return new Effects(viewers, scene, null);
    }

    /* Variantes por público ------------------------------------------------------------------------------- */

    /**
     * O mesmo público, só com quem passa em {@code filter}. Serve para um efeito ter variantes por cliente: a
     * versão nova para quem a enxerga e a de 1.8 para o resto.
     *
     * <pre>{@code
     * Predicate<Player> glow = player -> supportsGlow(player);
     * scene.fx().only(glow).mob(...);      // quem vê o contorno
     * scene.fx().except(glow).dust(...);   // os outros
     * }</pre>
     * <p>
     * O que ele cria (atores, blocos falsos) também só vai para esse público, inclusive quando a cena é persistente
     * e manda os atores de novo a quem chega perto. Filtros encadeados se somam.
     */
    public Effects only(Predicate<Player> filter) {
        if (filter == null) return this;
        return new Effects(viewers, scene, this.filter == null ? filter : this.filter.and(filter));
    }

    /**
     * O mesmo público, sem quem passa em {@code filter}: o complemento de {@link #only}.
     */
    public Effects except(Predicate<Player> filter) {
        return filter == null ? this : only(filter.negate());
    }

    private boolean accepts(Player player) {
        return filter == null || filter.test(player);
    }

    private FxStats stats() {
        return scene == null ? null : scene.stats();
    }

    /* Público e envio ------------------------------------------------------------------------------------- */

    Collection<Player> audience(Location location) {
        List<Player> players = new ArrayList<>();

        if (location == null || location.getWorld() == null) {
            return players;
        }

        Collection<? extends Player> candidates = viewers != null ? viewers
                : scene == null ? location.getWorld().getPlayers() : scene.fx().audienceCandidates(location);

        for (Player player : candidates) {
            if (player.isOnline() && player.getWorld() == location.getWorld()
                    && player.getLocation().distanceSquared(location) <= VIEW_DISTANCE * VIEW_DISTANCE
                    && accepts(player)) {
                players.add(player);
            }
        }

        return players;
    }

    private List<Player> audienceCandidates(Location location) {
        long tick = FxBudget.tick();
        if (audienceTick != tick) {
            audienceTick = tick;
            audienceByWorld.clear();
        }

        World world = location.getWorld();
        Audience audience = audienceByWorld.computeIfAbsent(world, this::scanAudience);
        Location anchor = audience.anchor();
        // Um palco distante usa a lista já consultada, sem limitar a visão pela posição da âncora.
        if (anchor.getWorld() != world || anchor.distanceSquared(location) > AUDIENCE_MARGIN * AUDIENCE_MARGIN) {
            return audience.worldPlayers();
        }
        return audience.nearAnchor();
    }

    private Audience scanAudience(World world) {
        Location anchor = scene.context().anchor();
        List<Player> players = new ArrayList<>(world.getPlayers());
        List<Player> nearby = new ArrayList<>();
        if (anchor.getWorld() == world) {
            for (Player player : players) {
                if (player.getWorld() == world && player.getLocation().distanceSquared(anchor) <= ANCHOR_RADIUS * ANCHOR_RADIUS) {
                    nearby.add(player);
                }
            }
        }
        return new Audience(anchor, players, nearby);
    }

    /**
     * Quem veria algo neste ponto agora.
     */
    public Collection<Player> viewersAt(Location location) {
        return audience(location);
    }

    void send(Location location, Packet<?>... packets) {
        sendTo(audience(location), packets);
    }

    void sendTo(Collection<Player> audience, Packet<?>... packets) {
        for (Player player : audience) {
            if (!player.isOnline()) continue;
            for (Packet<?> packet : packets) {
                FxEngine.backend().send(player, packet);
            }
        }
    }

    /**
     * Partículas passam pelo orçamento: quem já recebeu demais neste tick fica sem.
     */
    private void sendParticles(Location location, Packet<?> packet, int cost) {
        FxStats stats = stats();
        for (Player player : audience(location)) {
            if (stats != null && !stats.takeParticles(player, cost)) continue;
            FxEngine.backend().send(player, packet);
        }
    }

    /**
     * Reserva entidades falsas no orçamento da cena; fora de cena sempre pode.
     */
    boolean takeEntities(int count) {
        FxStats stats = stats();
        return stats == null || stats.takeEntities(count);
    }

    void releaseEntities(int count) {
        FxStats stats = stats();
        if (stats != null) stats.releaseEntities(count);
    }

    boolean takeBlock() {
        FxStats stats = stats();
        return stats == null || stats.takeBlock();
    }

    void releaseBlocks(int count) {
        FxStats stats = stats();
        if (stats != null) stats.releaseBlocks(count);
    }

    private <A extends Actor> A track(A actor) {
        return scene == null || actor == null ? actor : scene.track(actor, this);
    }

    /* Partículas e sons ----------------------------------------------------------------------------------- */

    public void burst(Location location, EnumParticle particle, int count, float spread, float speed) {
        burst(location, particle, count, spread, spread, spread, speed);
    }

    public void burst(Location location, EnumParticle particle, int count, float spreadX, float spreadY, float spreadZ, float speed, int... data) {
        if (location == null || location.getWorld() == null) return;
        sendParticles(location, new PacketPlayOutWorldParticles(particle, true,
                (float) location.getX(), (float) location.getY(), (float) location.getZ(),
                spreadX, spreadY, spreadZ, speed, count, data), Math.max(1, count));
    }

    /** Resolve a cor personalizada no fx.yml quando o desenho pertence a uma cena. */
    public Color color(String key, java.awt.Color fallback) {
        if (scene == null) return FxColors.bukkit(fallback);
        return colors.computeIfAbsent(key, ignored -> FxColors.bukkit(scene.params().color(key, fallback)));
    }

    /** Lê uma paleta na ordem dos padrões, numerando as chaves a partir de 1. */
    public Color[] colors(String key, java.awt.Color[] defaults) {
        Color[] colors = new Color[defaults.length];
        for (int index = 0; index < defaults.length; index++) {
            colors[index] = color(key + "-" + (index + 1), defaults[index]);
        }
        return colors;
    }

    public void dust(Location location, java.awt.Color color) {
        dust(location, FxColors.bukkit(color));
    }

    /**
     * Uma partícula de pó colorido (a cor vai nos deslocamentos da partícula de redstone).
     */
    public void dust(Location location, Color color) {
        if (location == null || location.getWorld() == null) return;
        float red = Math.max(0.001F, color.getRed() / 255F);
        sendParticles(location, new PacketPlayOutWorldParticles(EnumParticle.REDSTONE, true,
                (float) location.getX(), (float) location.getY(), (float) location.getZ(),
                red, color.getGreen() / 255F, color.getBlue() / 255F, 1F, 0), 1);
    }

    public void ring(Location center, double radius, int points, EnumParticle particle) {
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            burst(center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), particle, 1, 0F, 0F);
        }
    }

    /**
     * Linha de pó colorido de {@code from} até {@code to}, um ponto a cada {@code spacing} blocos.
     */
    public void dustLine(Location from, Location to, double spacing, java.awt.Color color) {
        dustLine(from, to, spacing, FxColors.bukkit(color));
    }

    public void dustLine(Location from, Location to, double spacing, Color color) {
        if (from == null || to == null) return;
        double length = from.distance(to);
        int points = Math.max(1, (int) Math.ceil(length / Math.max(0.05, spacing)));
        for (int i = 0; i <= points; i++) {
            double t = i / (double) points;
            dust(new Location(from.getWorld(), from.getX() + (to.getX() - from.getX()) * t,
                    from.getY() + (to.getY() - from.getY()) * t, from.getZ() + (to.getZ() - from.getZ()) * t), color);
        }
    }

    /**
     * Linha quebrada passando pelos pontos (um raio, por exemplo).
     */
    public void dustPath(org.bukkit.World world, List<org.bukkit.util.Vector> points, double spacing, java.awt.Color color) {
        dustPath(world, points, spacing, FxColors.bukkit(color));
    }

    public void dustPath(org.bukkit.World world, List<org.bukkit.util.Vector> points, double spacing, Color color) {
        for (int i = 1; i < points.size(); i++) {
            dustLine(points.get(i - 1).toLocation(world), points.get(i).toLocation(world), spacing, color);
        }
    }

    public void dustRing(Location center, double radius, int points, java.awt.Color color) {
        dustRing(center, radius, points, FxColors.bukkit(color));
    }

    public void dustRing(Location center, double radius, int points, Color color) {
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            dust(center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), color);
        }
    }

    /**
     * Animação de bloco do cliente (tampa de baú abrindo/fechando, nota de bloco musical, pistão...). O bloco precisa
     * existir no cliente (real ou falso). Para baú: {@code action = 1}, {@code value} = quantos "abriram" (0 fecha).
     */
    @SuppressWarnings("deprecation")
    public void blockAction(Location location, Material block, int action, int value) {
        if (location == null || location.getWorld() == null) return;
        send(location, new PacketPlayOutBlockAction(new BlockPosition(location.getBlockX(), location.getBlockY(), location.getBlockZ()),
                net.minecraft.server.v1_8_R3.Block.getById(block.getId()), action, value));
    }

    public void sound(Location location, Sound sound, float volume, float pitch) {
        FxStats stats = stats();
        for (Player player : audience(location)) {
            FxEngine.backend().sound(player, location, sound, volume, pitch);
            if (stats != null) stats.countSound();
        }
    }

    /**
     * Raio sem dano nem fogo.
     */
    public void lightning(Location location) {
        if (location == null || location.getWorld() == null) return;

        // Raio de verdade só quando todo mundo vê; com público restrito, só no cliente de quem vê.
        if (viewers == null && filter == null) {
            location.getWorld().strikeLightningEffect(location);
            return;
        }

        EntityLightning lightning = new EntityLightning(((CraftWorld) location.getWorld()).getHandle(),
                location.getX(), location.getY(), location.getZ(), true);
        send(location, new PacketPlayOutSpawnEntityWeather(lightning));
        sound(location, Sound.AMBIENCE_THUNDER, 1F, 1F);
    }

    /**
     * Fogo de artifício que estoura na hora (sem voo e sem dano).
     */
    public void firework(Location location, FireworkEffect effect) {
        if (location == null || location.getWorld() == null) return;

        if (viewers == null && filter == null) {
            Firework firework = location.getWorld().spawn(location, Firework.class);
            FireworkMeta meta = firework.getFireworkMeta();
            meta.addEffect(effect);
            meta.setPower(0);
            firework.setFireworkMeta(meta);

            Runnable explode = () -> {
                if (!firework.isDead()) {
                    ((CraftWorld) firework.getWorld()).getHandle().broadcastEntityEffect(((CraftFirework) firework).getHandle(), (byte) 17);
                    firework.remove();
                }
            };
            // Fora do relógio da cena: o foguete é uma entidade real e não pode sobrar se a cena for parada.
            Bukkit.getScheduler().runTaskLater(FxEngine.plugin(), explode, 1L);
            return;
        }

        // Foguete particular: a entidade só existe no cliente de quem vê.
        org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(Material.FIREWORK);
        FireworkMeta meta = (FireworkMeta) item.getItemMeta();
        meta.addEffect(effect);
        meta.setPower(0);
        item.setItemMeta(meta);

        EntityFireworks firework = new EntityFireworks(((CraftWorld) location.getWorld()).getHandle(),
                location.getX(), location.getY(), location.getZ(), CraftItemStack.asNMSCopy(item));

        send(location,
                new PacketPlayOutSpawnEntity(firework, 76),
                new PacketPlayOutEntityMetadata(firework.getId(), firework.getDataWatcher(), true),
                new PacketPlayOutEntityStatus(firework, (byte) 17),
                new PacketPlayOutEntityDestroy(firework.getId()));
    }

    public static FireworkEffect fireworkEffect(java.awt.Color color, FireworkEffect.Type type) {
        return fireworkEffect(FxColors.bukkit(color), type);
    }

    public static FireworkEffect fireworkEffect(Color color, FireworkEffect.Type type) {
        return FireworkEffect.builder().with(type).withColor(color).withFade(Color.WHITE).trail(true).flicker(true).build();
    }

    /**
     * Deixa o céu de noite só para quem vê o efeito, por {@code durationTicks}, e depois volta ao horário do
     * mundo (também se a cena for parada antes).
     */
    public void night(Location location, int durationTicks) {
        if (location == null || location.getWorld() == null) return;
        org.bukkit.World world = location.getWorld();
        // O servidor reenvia o horário a cada segundo; só um pacote seria desfeito nesse reenvio. O horário por
        // jogador (setPlayerTime) é o que o próprio servidor manda nesse reenvio, então a noite fica.
        List<Player> players = new ArrayList<>(viewersAt(location));
        for (Player player : players) {
            if (NIGHTS.merge(player.getUniqueId(), 1, Integer::sum) == 1) player.setPlayerTime(18000L, false);
        }
        // Com o ciclo desligado (false), o cliente fica parado nesse horário já agora.
        send(location, new PacketPlayOutUpdateTime(world.getFullTime(), 18000L, false));

        Actor restore = new Actor() {
            boolean done;

            @Override
            public void despawn() {
                if (done) return;
                done = true;
                for (Player player : players) {
                    // Só volta ao dia quando acabar a última noite que esse jogador está vendo.
                    Integer left = NIGHTS.computeIfPresent(player.getUniqueId(), (id, count) -> count <= 1 ? null : count - 1);
                    if (left == null && player.isOnline()) player.resetPlayerTime();
                }
            }
        };
        track(restore);
        later(Math.max(1, durationTicks), restore::despawn);
    }

    /* Atores ---------------------------------------------------------------------------------------------- */

    /**
     * Modelo da vítima no lugar da morte, removido sozinho depois de {@code durationTicks}.
     * {@code null} sem vítima (ou sem orçamento): o efeito segue sem o modelo.
     */
    public Corpse corpse(FxVictim victim, Location location, Color teamColor, int durationTicks) {
        if (victim == null || location == null || location.getWorld() == null || !takeEntities(1)) {
            return null;
        }
        Corpse corpse = track(Corpse.spawn(this, victim, location, teamColor));
        later(Math.max(1, durationTicks), corpse::remove);
        return corpse;
    }

    /**
     * Modelo de cabeças com textura (um meteoro, por exemplo), visto por quem está perto de {@code anchor}.
     * {@code null} se a cena já passou do teto de entidades.
     */
    public HeadModel heads(Location anchor, Location center, String texture, double[][] offsets) {
        if (anchor == null || anchor.getWorld() == null || center == null || center.getWorld() == null
                || !takeEntities(offsets.length)) {
            return null;
        }
        return track(HeadModel.spawn(this, anchor, center, texture, offsets));
    }

    /**
     * Modelo de blocos em miniatura ({@link HeadModel#CUBE} m de aresta), um por posição de {@code offsets}, como as
     * cabeças de {@link #heads}: serve para formas mais finas que um bloco inteiro (uma lápide, uma placa).
     * {@code null} se a cena já passou do teto de entidades ou se o bloco não existir.
     */
    public HeadModel cubes(Location anchor, Location center, int id, int data, double[][] offsets) {
        if (anchor == null || anchor.getWorld() == null || center == null || center.getWorld() == null
                || net.minecraft.server.v1_8_R3.Block.getById(id) == null
                || net.minecraft.server.v1_8_R3.Block.getById(id) == net.minecraft.server.v1_8_R3.Blocks.AIR
                || !takeEntities(offsets.length)) {
            return null;
        }
        return track(HeadModel.spawnBlocks(this, anchor, center, id, data, offsets));
    }

    /**
     * Armor stand falso (invisível, sem gravidade) para montar modelos com pose e equipamento.
     */
    public StandActor stand(Location location) {
        return stand(location, location);
    }

    /**
     * Armor stand falso visto por quem está perto de {@code audienceAt} (e não do ponto onde nasce): para peças que
     * aparecem longe do efeito, como um satélite no céu.
     */
    public StandActor stand(Location location, Location audienceAt) {
        if (location == null || location.getWorld() == null || audienceAt == null || !takeEntities(1)) return null;
        return track(StandActor.spawn(this, location, audienceAt));
    }

    /**
     * Criatura falsa ({@link MobActor}): o modelo de verdade do jogo, sem IA. {@code null} se o tipo não servir.
     */
    public MobActor mob(Location location, org.bukkit.entity.EntityType type) {
        if (location == null || location.getWorld() == null || type == null || !takeEntities(1)) return null;
        MobActor actor = MobActor.spawn(this, location, type);
        if (actor == null) {
            releaseEntities(1);
            return null;
        }
        return track(actor);
    }

    /**
     * Item flutuando parado (não dá para pegar), preso a um armor stand invisível.
     */
    public ItemActor item(Location location, org.bukkit.inventory.ItemStack item) {
        if (location == null || location.getWorld() == null || item == null || !takeEntities(2)) return null;
        return track(ItemActor.spawn(this, location, item));
    }

    /**
     * Bloco em tamanho real flutuando (com o desenho e a direção de verdade), parado onde for movido. {@code base} é
     * o centro da face de baixo do bloco.
     */
    public BlockActor block(Location base, int id, int data) {
        if (base == null || base.getWorld() == null || id <= 0 || !takeEntities(2)) return null;
        return track(BlockActor.spawn(this, base, id, data));
    }

    /**
     * Texto flutuante; a primeira linha fica em cima.
     */
    public Hologram hologram(Location location, String... lines) {
        if (location == null || location.getWorld() == null || !takeEntities(Math.max(1, lines.length))) return null;
        return track(Hologram.spawn(this, location, lines));
    }

    /**
     * Blocos falsos para o mesmo público dos outros efeitos.
     */
    public FakeBlocks fakeBlocks(org.bukkit.World world) {
        return track(new FakeBlocks(this, world, () -> {
            List<Player> players = viewers != null ? new ArrayList<>(viewers) : new ArrayList<>(world.getPlayers());
            if (filter != null) players.removeIf(player -> !filter.test(player));
            return players;
        }));
    }

    /* Tempo ----------------------------------------------------------------------------------------------- */

    /**
     * Roda {@code step} a cada {@code period} ticks com o índice do passo, até ele devolver {@code false} ou a
     * duração acabar.
     */
    public void repeat(int period, int durationTicks, IntPredicate step) {
        if (scene != null) {
            scene.ticker(period, durationTicks, step);
            return;
        }
        new BukkitRunnable() {
            int index = 0;

            @Override
            public void run() {
                if (index * period >= durationTicks || !step.test(index++)) {
                    cancel();
                }
            }
        }.runTaskTimer(FxEngine.plugin(), 0L, Math.max(1, period));
    }

    /**
     * Roda {@code action} daqui a {@code ticks} ticks (no relógio da cena, se houver).
     */
    public void later(int ticks, Runnable action) {
        if (scene != null) {
            scene.later(ticks, action);
            return;
        }
        Bukkit.getScheduler().runTaskLater(FxEngine.plugin(), action, Math.max(1, ticks));
    }
}
