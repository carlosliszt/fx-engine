package io.github.carlosliszt.fxexample;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxConfig;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxParams;
import io.github.carlosliszt.fx.FxStats;
import io.github.carlosliszt.fx.Scene;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Bancada de teste: toca um efeito no bloco para onde você olha, em laço, devagar ou tick a tick. */
final class FxCommand implements CommandExecutor, TabCompleter {

    private static final String PREFIX = "§6[fx] §7";
    private static final List<String> ACTIONS = List.of(
            "list", "play", "loop", "stop", "pause", "resume", "step", "speed", "set", "stats", "reload");

    private static final class Bench {
        private Scene scene;
        private double speed = 1;
        /** Muda a cada play, loop e stop, para uma volta antiga do laço não recomeçar. */
        private int session;
    }

    private final Plugin plugin;
    private final Map<UUID, Bench> benches = new HashMap<>();

    FxCommand(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Use este comando no jogo.");
            return true;
        }
        if (args.length == 0) return false;
        Bench bench = benches.computeIfAbsent(player.getUniqueId(), id -> new Bench());
        String value = args.length > 1 ? args[1] : null;

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> player.sendMessage(PREFIX + "Efeitos: §f" + String.join("§7, §f", FxEngine.ids()));
            case "play", "loop" -> {
                FxAnimation animation = FxEngine.get(value);
                if (animation == null) {
                    player.sendMessage(PREFIX + "§cEfeito não encontrado. Veja /fx list.");
                    return true;
                }
                stop(bench);
                play(player, bench, animation, target(player), args[0].equalsIgnoreCase("loop"));
                player.sendMessage(PREFIX + "Tocando §f" + animation.id() + "§7.");
            }
            case "stop" -> {
                stop(bench);
                player.sendMessage(PREFIX + "Parado.");
            }
            case "speed" -> {
                Double speed = number(player, value);
                if (speed == null) return true;
                bench.speed = Math.max(0.05, Math.min(4, speed));
                if (bench.scene != null) bench.scene.setSpeed(bench.speed);
                player.sendMessage(PREFIX + "Velocidade §f" + bench.speed + "x§7.");
            }
            case "set" -> set(player, args);
            case "reload" -> player.sendMessage(PREFIX + (FxConfig.reload()
                    ? "fx.yml relido." : "§cO fx.yml tem um erro; os valores anteriores continuam."));
            case "pause", "resume", "step", "stats" -> control(player, bench, args[0].toLowerCase(Locale.ROOT), value);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void control(Player player, Bench bench, String action, String value) {
        Scene scene = bench.scene;
        if (scene == null || scene.isStopped()) {
            player.sendMessage(PREFIX + "§cNenhum efeito tocando.");
            return;
        }
        switch (action) {
            case "pause" -> scene.pause();
            case "resume" -> scene.resume();
            case "step" -> {
                Double ticks = value == null ? Double.valueOf(1) : number(player, value);
                if (ticks == null) return;
                scene.step(ticks.intValue());
            }
            default -> {
            }
        }
        FxStats stats = scene.stats();
        player.sendMessage(PREFIX + "Tick §f" + scene.tick() + "/" + scene.length() + " §7fases §f" + scene.phases()
                + " §7pico de partículas §f" + stats.peakParticles() + " §7entidades §f" + stats.entities()
                + " §7blocos §f" + stats.blocks() + " §7cortado §f" + stats.dropped());
    }

    /** {@code /fx set <efeito>} lista os valores; com chave e valor, troca um deles. */
    private void set(Player player, String[] args) {
        FxAnimation animation = args.length > 1 ? FxEngine.get(args[1]) : null;
        if (animation == null) {
            player.sendMessage(PREFIX + "§cUse /fx set <efeito> [chave] [valor].");
            return;
        }
        FxParams params = FxConfig.params(animation.id());
        if (args.length < 4) {
            if (params.keys().isEmpty()) player.sendMessage(PREFIX + "Toque o efeito uma vez para ver os valores dele.");
            for (String key : params.keys()) player.sendMessage(PREFIX + key + ": §f" + params.raw(key));
            return;
        }
        try {
            params.set(args[2], String.join(" ", List.of(args).subList(3, args.length)));
            player.sendMessage(PREFIX + args[2] + ": §f" + params.raw(args[2]));
        } catch (IllegalArgumentException exception) {
            player.sendMessage(PREFIX + "§c" + exception.getMessage());
        }
    }

    private void play(Player player, Bench bench, FxAnimation animation, Location anchor, boolean loop) {
        int session = bench.session;
        Scene scene = FxEngine.getInstance().play(animation, new FxContext(anchor, player, Color.WHITE, null));
        scene.setSpeed(bench.speed);
        bench.scene = scene;
        if (!loop) return;
        scene.onEnd(() -> {
            if (!plugin.isEnabled()) return;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (bench.session == session && player.isOnline()) play(player, bench, animation, anchor, true);
            }, 20L);
        });
    }

    private static void stop(Bench bench) {
        bench.session++;
        Scene scene = bench.scene;
        bench.scene = null;
        if (scene != null) FxEngine.getInstance().stop(candidate -> candidate == scene);
    }

    /** Em cima do bloco para onde o jogador olha, ou nos pés dele se não houver bloco perto. */
    private static Location target(Player player) {
        Block block = player.getTargetBlock((Set<Material>) null, 40);
        return block == null || block.getType() == Material.AIR ? player.getLocation() : block.getLocation().add(0.5, 1, 0.5);
    }

    private static Double number(Player player, String value) {
        try {
            double number = value == null ? Double.NaN : Double.parseDouble(value.replace(',', '.'));
            if (Double.isFinite(number)) return number;
        } catch (NumberFormatException ignored) {
            // Cai na mensagem abaixo.
        }
        player.sendMessage(PREFIX + "§cInforme um número.");
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return matching(ACTIONS, args[0]);
        if (args.length == 2 && List.of("play", "loop", "set").contains(args[0].toLowerCase(Locale.ROOT))) {
            return matching(FxEngine.ids(), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("set") && FxEngine.get(args[1]) != null) {
            return matching(FxConfig.params(FxEngine.get(args[1]).id()).keys(), args[2]);
        }
        return List.of();
    }

    private static List<String> matching(Collection<String> options, String prefix) {
        return options.stream().filter(option -> option.startsWith(prefix.toLowerCase(Locale.ROOT))).toList();
    }
}
