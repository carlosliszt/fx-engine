/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxexample.effect;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxBlock;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxParticle;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.math.Ease;
import io.github.carlosliszt.fx.math.Shapes;
import io.github.carlosliszt.fx.render.BlockMorph;
import io.github.carlosliszt.fx.render.HeadModel;
import io.github.carlosliszt.fx.timeline.Phase;
import io.github.carlosliszt.fx.timeline.Ref;
import io.github.carlosliszt.fx.timeline.Timeline;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Collections;
import java.util.Set;

/**
 * Meteor that burns the ground when it lands. Use {@link #IMPACT} to react to the impact.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class MeteorEffect implements FxAnimation {

    public static final String IMPACT = "meteor.impact";

    @Override
    public String id() {
        return "meteor";
    }

    @Override
    public Set<String> signals() {
        return Collections.singleton(IMPACT);
    }

    @Override
    public void build(Timeline t, FxContext c) {
        double height = t.params().num("height", 22), drift = t.params().num("drift", 9);
        int fallTicks = Math.max(1, t.params().integer("fall-ticks", 30));
        int radius = Math.max(1, t.params().integer("crater-radius", 4));
        Location ground = c.anchor();
        Location sky = ground.clone().add(drift, height, 0);

        Ref<HeadModel> meteor = t.ref("meteor");
        t.at(0, scene -> meteor.set(scene.fx().cubes(ground, sky, FxBlock.of(Material.NETHERRACK), Shapes.headBall(0.6, 0.4))));
        Phase fall = t.during(0, fallTicks, Ease.IN, (scene, progress) -> {
            Location now = sky.clone().add((ground.getX() - sky.getX()) * progress, -height * progress, 0);
            if (meteor.isSet()) meteor.get().moveTo(now, (float) (progress * 540));
            scene.fx().burst(now, FxParticle.FLAME, 8, 0.4F, 0.02F);
            scene.fx().burst(now, FxParticle.SMOKE_LARGE, 4, 0.4F, 0.01F);
        }).named("fall");

        t.after(fall, 0, scene -> {
            if (meteor.isSet()) meteor.get().despawn();
            scene.fx().burst(ground, FxParticle.EXPLOSION_LARGE, 6, 1.2F, 0F);
            scene.fx().burst(ground, FxParticle.LAVA, 25, 0.8F, 0F);
            scene.fx().sound(ground, FxSound.EXPLODE, 1.5F, 0.7F);
            scene.signal(IMPACT);
        });

        BlockMorph crater = BlockMorph.around(t.blocks(), ground.clone().subtract(0, 1, 0), radius, 1, 0, block -> true);
        Phase burn = t.during(fall.end(), fall.end() + 8, (scene, progress) ->
                crater.spread(progress, block -> new BlockMorph.Look(
                        (block.getX() * 31 + block.getZ() * 17) % 3 == 0 ? Material.COAL_BLOCK : Material.NETHERRACK, 0))).named("crater");
        t.every(burn.end(), burn.end() + 40, 4, (scene, progress) ->
                scene.fx().burst(ground, FxParticle.SMOKE_NORMAL, 10, radius / 2F, 0.02F));
        t.during(burn.end() + 40, burn.end() + 60, (scene, progress) -> crater.recede(progress, true)).named("restore");
    }
}
