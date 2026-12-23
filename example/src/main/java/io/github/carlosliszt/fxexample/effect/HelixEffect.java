/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxexample.effect;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxColors;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxParticle;
import io.github.carlosliszt.fx.FxSound;
import io.github.carlosliszt.fx.math.Ease;
import io.github.carlosliszt.fx.math.Shapes;
import io.github.carlosliszt.fx.timeline.Phase;
import io.github.carlosliszt.fx.timeline.Timeline;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * Two helices that end in rings.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class HelixEffect implements FxAnimation {

    @Override
    public String id() {
        return "helix";
    }

    @Override
    public void build(Timeline t, FxContext c) {
        double radius = t.params().num("radius", 1.2), height = t.params().num("height", 4);
        int riseTicks = Math.max(1, t.params().integer("rise-ticks", 40));
        Color first = t.fx().color("first-color", FxColors.rgb(0xF5D033));
        Color second = t.fx().color("second-color", FxColors.rgb(0xC41E1E));
        Location base = c.anchor();
        List<Vector> points = Shapes.helix(radius, height, 3, 120);

        int[] drawn = {0};
        Phase rise = t.during(0, riseTicks, Ease.OUT, (scene, progress) -> {
            int until = (int) Math.round(points.size() * progress);
            for (; drawn[0] < until; drawn[0]++) {
                Vector point = points.get(drawn[0]);
                scene.fx().dust(base.clone().add(point), first);
                scene.fx().dust(base.clone().add(-point.getX(), point.getY(), -point.getZ()), second);
            }
        }).named("rise");
        t.every(0, riseTicks, 5, (scene, progress) ->
                scene.fx().sound(base, FxSound.NOTE_PLING, 0.6F, (float) (0.6 + progress)));

        Location top = base.clone().add(0, height, 0);
        t.after(rise, 0, scene -> {
            scene.fx().burst(top, FxParticle.FIREWORKS_SPARK, 40, 0.2F, 0.15F);
            scene.fx().sound(top, FxSound.LEVEL_UP, 1F, 1.4F);
        });
        t.during(rise.end(), rise.end() + 10, Ease.OUT_CUBIC, (scene, progress) ->
                scene.fx().dustRing(top, 0.3 + progress * 2.5, 36, progress < 0.5 ? first : second)).named("ring");
    }
}
