/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxexample.effect;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxColors;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxMaterials;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.math.Ease;
import io.github.carlosliszt.fx.math.Shapes;
import io.github.carlosliszt.fx.particle.DustSwarm;
import io.github.carlosliszt.fx.render.Hologram;
import io.github.carlosliszt.fx.render.ItemActor;
import io.github.carlosliszt.fx.timeline.Phase;
import io.github.carlosliszt.fx.timeline.Timeline;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * Items that orbit a text and turn into dust.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class RelicsEffect implements FxAnimation {

    private static final Material[] RELICS = {
            Material.DIAMOND_SWORD, Material.GOLDEN_APPLE, Material.NETHER_STAR, Material.BLAZE_ROD,
            FxMaterials.of("ENDER_EYE", "EYE_OF_ENDER")};

    @Override
    public String id() {
        return "relics";
    }

    @Override
    public void build(Timeline t, FxContext c) {
        double radius = t.params().num("radius", 1.8);
        int orbitTicks = Math.max(1, t.params().integer("orbit-ticks", 80));
        String title = t.params().text("title", "§6§lRELICS");
        Color dust = t.fx().color("dust-color", FxColors.rgb(0xF5D033));
        Location center = c.anchor().add(0, 1.2, 0);

        List<ItemActor> items = new ArrayList<>();
        Hologram[] text = new Hologram[1];
        t.at(0, scene -> {
            for (int i = 0; i < RELICS.length; i++) {
                ItemActor item = scene.fx().item(orbit(center, radius, i, 0), new ItemStack(RELICS[i]));
                if (item != null) items.add(item);
            }
            text[0] = scene.fx().hologram(center.clone().add(0, 1.2, 0), title);
        });
        Phase orbit = t.during(0, orbitTicks, Ease.IN, (scene, progress) -> {
            for (int i = 0; i < items.size(); i++) items.get(i).moveTo(orbit(center, radius * (1 - progress * 0.7), i, progress * 4));
        }).named("orbit");

        DustSwarm swarm = new DustSwarm(center.getWorld()).ground(c.anchor().getY() + 0.05);
        t.after(orbit, 0, scene -> {
            items.forEach(ItemActor::despawn);
            if (text[0] != null) text[0].despawn();
            for (Vector point : Shapes.sphere(0.6, 80)) swarm.add(center.toVector().add(point), dust, 0);
            swarm.release(mote -> mote.position().subtract(center.toVector()).multiply(0.35));
            scene.fx().sound(center, FxSound.GLASS_BREAK, 1F, 1.2F);
        });
        t.during(orbit.end() + 1, orbit.end() + 50, (scene, progress) -> {
            if (progress > 0.6) swarm.fade(0.15);
            swarm.tick(scene.fx(), scene.tick());
        }).named("dust");
    }

    private static Location orbit(Location center, double radius, int index, double turns) {
        double angle = Math.PI * 2 * (turns + index / (double) RELICS.length);
        return center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }
}
