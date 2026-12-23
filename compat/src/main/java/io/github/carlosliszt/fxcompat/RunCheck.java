/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxcompat;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxEngine;
import io.github.carlosliszt.fx.FxParticle;
import io.github.carlosliszt.fx.FxSkin;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.FxVictim;
import io.github.carlosliszt.fx.Scene;
import io.github.carlosliszt.fx.math.Shapes;
import io.github.carlosliszt.fx.render.BlockActor;
import io.github.carlosliszt.fx.render.Corpse;
import io.github.carlosliszt.fx.render.Effects;
import io.github.carlosliszt.fx.render.ItemActor;
import io.github.carlosliszt.fx.render.MobActor;
import io.github.carlosliszt.fx.render.StandActor;
import io.github.carlosliszt.fx.timeline.Timeline;
import io.github.carlosliszt.fxexample.effect.HelixEffect;
import io.github.carlosliszt.fxexample.effect.MeteorEffect;
import io.github.carlosliszt.fxexample.effect.RelicsEffect;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

/**
 * Runs the effects against the API of each version.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class RunCheck {

    private static final String TEXTURE = Base64.getEncoder().encodeToString(
            "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/abc\"}}}".getBytes(StandardCharsets.UTF_8));

    private static final List<String> problems = new ArrayList<>();

    private RunCheck() {
    }

    public static void main(String[] args) throws Exception {
        FakeServer server = new FakeServer();
        FxEngine.onError(error -> {
            problems.add(String.valueOf(error));
            error.printStackTrace(System.out);
        });
        FxEngine.init(server.plugin);
        Location anchor = server.viewer.getLocation();

        names();
        for (FxAnimation effect : new FxAnimation[]{new HelixEffect(), new MeteorEffect(), new RelicsEffect(), animation("tools", RunCheck::everyTool)}) {
            for (Collection<Player> viewers : Arrays.asList(null, Collections.singletonList(server.viewer))) {
                play(server, effect, new FxContext(anchor, server.viewer, Color.RED, viewers));
            }
        }
        for (String call : new String[]{"World.spawn", "World.dropItem", "Player.spawnParticle", "Player.playSound", "Player.sendBlockChange"}) {
            check(server.calls.containsKey(call), "nothing called " + call);
        }
        boolean canHide = privacy(server, anchor);
        surviveUnload(server, anchor);
        protectItems(server, anchor);

        FxEngine.shutdown();
        check(server.alive.isEmpty(), "entities left after shutdown: " + server.alive);

        System.out.println(args[0] + " (Java " + System.getProperty("java.specification.version") + "): "
                + (problems.isEmpty() ? "ok" : problems.size() + " problem(s)")
                + ", " + server.spawned + " entities, " + server.calls.get("Player.spawnParticle") + " particles, "
                + server.calls.get("Player.sendBlockChange") + " blocks, private: " + canHide
                + ", block: " + (server.calls.containsKey("BlockDisplay.isValid") ? "display" : "falling")
                + ", body: " + (server.calls.containsKey("Mannequin.isValid") ? "mannequin" : "armor stand"));
        problems.forEach(problem -> System.out.println("    " + problem));
        if (!problems.isEmpty()) System.exit(1);
    }

    private static void check(boolean ok, String problem) {
        if (!ok) problems.add(problem);
    }

    private static void names() throws ReflectiveOperationException {
        for (Field field : FxParticle.class.getFields()) {
            FxParticle particle = (FxParticle) field.get(null);
            check(Arrays.stream(Particle.class.getEnumConstants()).anyMatch(known -> particle.names().contains(known.name())),
                    "particle " + field.getName());
        }
        for (Field field : FxSound.class.getFields()) {
            String key = FxEngine.platform().soundKey((FxSound) field.get(null));
            try {
                Sound.class.getField(key.toUpperCase(Locale.ROOT).replace('.', '_'));
            } catch (NoSuchFieldException exception) {
                problems.add("sound " + field.getName() + ": " + key);
            }
        }
    }

    private static FxAnimation animation(String id, BiConsumer<Timeline, FxContext> build) {
        return new FxAnimation() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public void build(Timeline timeline, FxContext context) {
                build.accept(timeline, context);
            }
        };
    }

    private static void play(FakeServer server, FxAnimation effect, FxContext context) {
        int before = server.spawned;
        Scene scene = FxEngine.getInstance().play(effect, context);
        for (int tick = 0; tick < 400 && !scene.isStopped() && !FxEngine.getInstance().scenes().isEmpty(); tick++) server.tick();
        for (int tick = 0; tick < 5; tick++) server.tick();
        check(FxEngine.getInstance().scenes().isEmpty(), effect.id() + " did not finish");
        check(scene.stats().dropped() == 0, effect.id() + " went over budget");
        check(server.alive.isEmpty(), effect.id() + " left entities: " + server.alive);
        check(effect.id().equals("helix") || server.spawned > before, effect.id() + " spawned no entities");
    }

    private static void everyTool(Timeline t, FxContext c) {
        Effects fx = t.fx();
        Location at = c.anchor(), up = at.clone().add(0, 2, 0);
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        FxSkin skin = new FxSkin(TEXTURE, null);

        StandActor stand = fx.stand(up);
        stand.visible(true).small(true).arms(true).basePlate(false).marker(true).name("§aTest");
        for (StandActor.Part part : StandActor.Part.values()) stand.pose(part, 10, 20, 30);
        for (StandActor.Slot slot : StandActor.Slot.values()) stand.equip(slot, sword);
        MobActor mob = fx.mob(up, EntityType.ZOMBIE);
        check(mob != null, "zombie did not spawn");
        check(fx.mob(up, EntityType.PLAYER) == null, "player spawned as a creature");
        ItemActor item = fx.item(up, sword);
        BlockActor block = fx.block(at, FxBlock.of(Material.STONE));
        check(fx.block(at, 35, 14) != null, "block by id");
        check(fx.block(at, FxBlock.of(Material.DIAMOND_SWORD)) == null, "item became a block");
        fx.heads(at, up, TEXTURE, Shapes.headBall(0.4, 0.4));
        check(fx.cubes(at, up, FxBlock.of(Material.STONE), new double[][]{{0, 0, 0}}) != null, "cube");
        fx.hologram(up, "a", "b").line(1, "c");

        ItemStack[] armor = {null, null, sword, null};
        Corpse sleeper = fx.corpse(new FxVictim(skin, armor, sword, "Name"), at, Color.RED, 60);
        Corpse fallen = fx.corpse(new FxVictim(null, null, null, ""), at, Color.RED, 60);
        t.at(5, scene -> {
            stand.moveTo(at);
            mob.moveTo(at);
            item.moveTo(at).setItem(new ItemStack(Material.STONE));
            block.moveTo(up);
            sleeper.swing();
            sleeper.hurt();
            sleeper.helmet(Material.STONE);
            sleeper.sleep();
            fallen.ignite();
            fallen.fall();
        });

        fx.fakeBlocks(at.getWorld()).set(0, 63, 0, Material.STONE, 0).set(1, -10, 0, 35, 14).set(2, 63, 0, Material.STONE, 1).flushAsSections();
        FireworkEffect firework = Effects.fireworkEffect(Color.RED, FireworkEffect.Type.BALL);
        fx.firework(up, firework);
        fx.only(player -> true).firework(up, firework);
        fx.lightning(at);
        fx.only(player -> true).lightning(at);
        fx.night(at, 10);
        fx.blockAction(at, Material.CHEST, 1, 1);
        try {
            for (Field field : FxParticle.class.getFields()) fx.burst(up, (FxParticle) field.get(null), 1, 0F, 0F);
            for (Field field : FxSound.class.getFields()) fx.sound(up, (FxSound) field.get(null), 1F, 1F);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
        fx.burst(up, FxParticle.BLOCK_CRACK, 1, 0F, 0F, 0F, 0F, FxBlock.legacy(1, 0).particleData());
        fx.burst(up, FxParticle.of("NOT_A_PARTICLE"), 1, 0F, 0F);
        t.length(60);
    }

    /**
     * Returns whether this version can hide entities.
     */
    private static boolean privacy(FakeServer server, Location anchor) {
        Scene scene = FxEngine.getInstance().play(animation("private", (t, c) -> {
            t.fx().stand(anchor);
            t.fx().item(anchor, new ItemStack(Material.DIAMOND_SWORD));
            t.fx().block(anchor, FxBlock.of(Material.STONE));
            t.fx().mob(anchor, EntityType.ZOMBIE);
            t.length(1000);
        }), new FxContext(anchor, server.viewer, Color.RED, Collections.singletonList(server.viewer)));
        boolean canHide = Arrays.stream(Player.class.getMethods())
                .anyMatch(method -> method.getName().equals("hideEntity"));
        check(server.alive.size() == 4, "not everything spawned");
        for (Entity entity : server.alive) {
            check(server.sees(server.viewer, entity), "the owner can't see " + entity);
            check(server.sees(server.stranger, entity) != canHide, "other player and " + entity);
        }
        FxEngine.getInstance().stop(candidate -> candidate == scene);
        return canHide;
    }

    private static void surviveUnload(FakeServer server, Location anchor) throws Exception {
        StandActor[] stand = new StandActor[1];
        Scene scene = FxEngine.getInstance().play(animation("unload", (t, c) -> {
            stand[0] = t.fx().stand(anchor);
            t.length(1000);
        }), new FxContext(anchor, server.viewer, Color.RED, null));
        check(server.alive.size() == 1, "the stand did not spawn");

        server.chunksLoaded = false;
        fire(server, new ChunkUnloadEvent(server.chunk()));
        check(server.alive.isEmpty(), "the stand stayed in the unloaded chunk");
        stand[0].moveTo(anchor.clone().add(1, 0, 0));
        check(server.alive.isEmpty(), "the stand spawned in an unloaded chunk");

        server.chunksLoaded = true;
        Location back = anchor.clone().add(2, 0, 0);
        stand[0].moveTo(back);
        check(server.alive.size() == 1 && server.alive.get(0).getLocation().equals(back), "the stand did not come back");
        FxEngine.getInstance().stop(candidate -> candidate == scene);
        check(server.alive.isEmpty(), "the stand outlived the scene");
    }

    private static void protectItems(FakeServer server, Location anchor) throws Exception {
        ItemActor[] actor = new ItemActor[1];
        Scene scene = FxEngine.getInstance().play(animation("hopper", (t, c) -> {
            actor[0] = t.fx().item(anchor, new ItemStack(Material.DIAMOND_SWORD));
            t.length(1000);
        }), new FxContext(anchor, server.viewer, Color.RED, null));
        Entity ours = server.alive.get(0);
        InventoryPickupItemEvent event = new InventoryPickupItemEvent(null, (Item) ours);
        fire(server, event);
        check(event.isCancelled(), "the hopper would take the effect's item");

        FxEngine.getInstance().stop(candidate -> candidate == scene);
        InventoryPickupItemEvent other = new InventoryPickupItemEvent(null, (Item) ours);
        fire(server, other);
        check(!other.isCancelled(), "the hopper stayed blocked for normal items");
    }

    private static void fire(FakeServer server, Object event) throws ReflectiveOperationException {
        for (Listener listener : server.listeners) {
            for (Method method : listener.getClass().getMethods()) {
                if (method.getParameterCount() == 1 && method.getParameterTypes()[0] == event.getClass()) {
                    method.setAccessible(true);
                    method.invoke(listener, event);
                }
            }
        }
    }
}
