package io.github.carlosliszt.fx.platform.modern;

import io.github.carlosliszt.fx.FxEngine;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;

/**
 * Visibilidade das entidades por jogador. Antes da 1.18 não há como escondê-las.
 */
final class Visibility {

    private static final Api.Call SHOW = Api.method(Player.class, "showEntity", Plugin.class, Entity.class);
    private static final Api.Call HIDE = Api.method(Player.class, "hideEntity", Plugin.class, Entity.class);
    private static final Api.Call BY_DEFAULT = Api.method(Entity.class, "setVisibleByDefault", boolean.class);

    private Visibility() {
    }

    /**
     * Antes de a entidade entrar no mundo.
     */
    static void prepare(Entity entity) {
        if (SHOW.exists()) BY_DEFAULT.on(entity, false);
    }

    /**
     * Logo depois de ela entrar no mundo.
     */
    static void spawned(Entity entity, Collection<Player> viewers) {
        if (!SHOW.exists()) return;
        if (BY_DEFAULT.exists()) {
            for (Player viewer : viewers) show(viewer, entity);
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!viewers.contains(player)) hide(player, entity);
        }
    }

    static void show(Player player, Entity entity) {
        if (player.isOnline()) SHOW.on(player, FxEngine.plugin(), entity);
    }

    static void hide(Player player, Entity entity) {
        if (player.isOnline()) HIDE.on(player, FxEngine.plugin(), entity);
    }

    /**
     * Nessas versões, quem entra no servidor precisa ter as entidades privadas escondidas.
     */
    static boolean hidesFromNewcomers() {
        return HIDE.exists() && !BY_DEFAULT.exists();
    }
}
