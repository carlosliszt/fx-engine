/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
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

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The {@code /fx} command, which plays and controls the effects.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class FxCommand implements CommandExecutor, TabCompleter {

    private static final String PREFIX = "§6[fx] §7";
    private static final List<String> ACTIONS = Arrays.asList(
            "list", "play", "loop", "stop", "pause", "resume", "step", "speed", "set", "stats", "reload");

    private static final class Bench {
        private Scene scene;
        private double speed = 1;
        /** Invalidates the previous loop. */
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
            sender.sendMessage("Use this command in game.");
            return true;
        }
        if (args.length == 0) return false;
        Bench bench = benches.computeIfAbsent(player.getUniqueId(), id -> new Bench());
        String value = args.length > 1 ? args[1] : null;

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> player.sendMessage(PREFIX + "Effects: §f" + String.join("§7, §f", FxEngine.ids()));
            case "play", "loop" -> {
                FxAnimation animation = FxEngine.get(value);
                if (animation == null) {
                    player.sendMessage(PREFIX + "§cEffect not found. See /fx list.");
                    return true;
                }
                stop(bench);
                play(player, bench, animation, target(player), args[0].equalsIgnoreCase("loop"));
                player.sendMessage(PREFIX + "Playing §f" + animation.id() + "§7.");
            }
            case "stop" -> {
                stop(bench);
                player.sendMessage(PREFIX + "Stopped.");
            }
            case "speed" -> {
                Double speed = number(player, value);
                if (speed == null) return true;
                bench.speed = Math.max(0.05, Math.min(4, speed));
                if (bench.scene != null) bench.scene.setSpeed(bench.speed);
                player.sendMessage(PREFIX + "Speed §f" + bench.speed + "x§7.");
            }
            case "set" -> set(player, args);
            case "reload" -> player.sendMessage(PREFIX + (FxConfig.reload()
                    ? "fx.yml reloaded." : "§cfx.yml has an error; the previous values were kept."));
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
            player.sendMessage(PREFIX + "§cNo effect is playing.");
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
        player.sendMessage(PREFIX + "Tick §f" + scene.tick() + "/" + scene.length() + " §7phases §f" + scene.phases()
                + " §7peak particles §f" + stats.peakParticles() + " §7entities §f" + stats.entities()
                + " §7blocks §f" + stats.blocks() + " §7dropped §f" + stats.dropped());
    }

    private void set(Player player, String[] args) {
        FxAnimation animation = args.length > 1 ? FxEngine.get(args[1]) : null;
        if (animation == null) {
            player.sendMessage(PREFIX + "§cUse /fx set <effect> [key] [value].");
            return;
        }
        FxParams params = FxConfig.params(animation.id());
        if (args.length < 4) {
            if (params.keys().isEmpty()) player.sendMessage(PREFIX + "Play the effect once to see its values.");
            for (String key : params.keys()) player.sendMessage(PREFIX + key + ": §f" + params.raw(key));
            return;
        }
        try {
            params.set(args[2], String.join(" ", Arrays.asList(args).subList(3, args.length)));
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

    private static Location target(Player player) {
        Block block = player.getTargetBlock((Set<Material>) null, 40);
        return block == null || block.getType() == Material.AIR ? player.getLocation() : block.getLocation().add(0.5, 1, 0.5);
    }

    private static Double number(Player player, String value) {
        try {
            double number = value == null ? Double.NaN : Double.parseDouble(value.replace(',', '.'));
            if (Double.isFinite(number)) return number;
        } catch (NumberFormatException ignored) {
        }
        player.sendMessage(PREFIX + "§cEnter a number.");
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return matching(ACTIONS, args[0]);
        if (args.length == 2 && Arrays.asList("play", "loop", "set").contains(args[0].toLowerCase(Locale.ROOT))) {
            return matching(FxEngine.ids(), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("set") && FxEngine.get(args[1]) != null) {
            return matching(FxConfig.params(FxEngine.get(args[1]).id()).keys(), args[2]);
        }
        return Collections.emptyList();
    }

    private static List<String> matching(Collection<String> options, String prefix) {
        return options.stream().filter(option -> option.startsWith(prefix.toLowerCase(Locale.ROOT))).collect(Collectors.toList());
    }
}
