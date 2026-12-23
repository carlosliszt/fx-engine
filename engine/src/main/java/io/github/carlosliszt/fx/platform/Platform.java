package io.github.carlosliszt.fx.platform;

import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxParticle;
import io.github.carlosliszt.fx.FxSkin;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.backend.FxBackend;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Operações que dependem da versão do servidor. Ver {@link Platforms}.
 */
public interface Platform {

    FxBackend createBackend();

    default void start(Plugin plugin) {
    }

    default void tick() {
    }

    default void close() {
    }

    FxSkin skin(Player player);

    /**
     * {@code null} se a partícula não existir nesta versão.
     */
    Consumer<Player> particle(Location location, FxParticle particle, int count, float spreadX, float spreadY,
                              float spreadZ, float speed, int... data);

    Consumer<Player> dust(Location location, Color color);

    String soundKey(FxSound sound);

    void blockAction(Collection<Player> viewers, Location location, Material block, int action, int value);

    void lightning(Collection<Player> viewers, Location location);

    /**
     * @param viewers quem vê; {@code null} para todos em volta
     */
    void firework(Collection<Player> viewers, Location location, FireworkEffect effect);

    /**
     * Aplica na hora o horário de {@code setPlayerTime}.
     */
    void syncTime(Collection<Player> viewers, World world, long time);

    // As entidades só aparecem depois de FakeEntity.show.

    FakeStand stand(Location location);

    /**
     * {@code null} se o tipo não for uma criatura.
     */
    FakeEntity mob(Location location, EntityType type);

    FakeItem item(Location location, ItemStack item);

    /**
     * @param base centro da face de baixo do bloco
     */
    FakeEntity block(Location base, FxBlock block);

    /**
     * @param armor botas, calças, peitoral e capacete; itens podem ser nulos
     */
    FakeBody body(Location location, FxVictim victim, ItemStack[] armor);

    default void remove(Collection<Player> viewers, Collection<? extends FakeEntity> entities) {
        for (FakeEntity entity : entities) entity.remove(viewers);
    }

    /**
     * Textura em base64.
     */
    ItemStack skull(String texture);

    /**
     * {@code null} se o bloco não existir.
     */
    ItemStack blockItem(FxBlock block);

    boolean occluding(FxBlock block);

    /**
     * {@code null} se o bloco não existir.
     */
    Object blockState(FxBlock block);

    Object blockState(Block block);

    int minHeight(World world);

    /**
     * Envia blocos de um mesmo chunk.
     *
     * @param states posição ({@link BlockKey}) e estado de cada bloco
     */
    void sendBlocks(World world, Collection<Player> viewers, int chunkX, int chunkZ, Map<Long, Object> states);

    boolean supportsSections();

    /**
     * Envia seções inteiras de um chunk, com {@code fakes} por cima dos blocos reais.
     *
     * @param mask      um bit por fatia
     * @param fakes     blocos falsos deste chunk; pode ser nulo
     * @param withTiles também manda placas, caveiras e afins dessas fatias
     * @return {@code false} se não deu para montar as fatias (nada foi enviado)
     */
    boolean sendSections(World world, Collection<Player> viewers, int chunkX, int chunkZ, int mask,
                         Map<Long, Object> fakes, boolean withTiles);
}
