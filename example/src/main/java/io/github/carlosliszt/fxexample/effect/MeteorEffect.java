package io.github.carlosliszt.fxexample.effect;

import io.github.carlosliszt.fx.FxAnimation;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.math.Ease;
import io.github.carlosliszt.fx.math.Shapes;
import io.github.carlosliszt.fx.render.BlockMorph;
import io.github.carlosliszt.fx.render.HeadModel;
import io.github.carlosliszt.fx.timeline.Phase;
import io.github.carlosliszt.fx.timeline.Ref;
import io.github.carlosliszt.fx.timeline.Timeline;
import net.minecraft.server.v1_8_R3.EnumParticle;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;

import java.util.Set;

/**
 * Um meteoro cai, queima o chão e o chão volta ao normal. Mostra modelo de blocos, blocos falsos e um sinal: quem
 * toca o efeito pode reagir ao impacto (dano, quebrar algo) com {@code context.withHook(MeteorEffect.IMPACT, ...)}.
 */
public final class MeteorEffect implements FxAnimation {

    public static final String IMPACT = "meteor.impact";

    @Override
    public String id() {
        return "meteor";
    }

    @Override
    public Set<String> signals() {
        return Set.of(IMPACT);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void build(Timeline t, FxContext c) {
        double height = t.params().num("height", 22), drift = t.params().num("drift", 9);
        int fallTicks = Math.max(1, t.params().integer("fall-ticks", 30));
        int radius = Math.max(1, t.params().integer("crater-radius", 4));
        Location ground = c.anchor();
        Location sky = ground.clone().add(drift, height, 0);

        Ref<HeadModel> meteor = t.ref("meteor");
        t.at(0, scene -> meteor.set(scene.fx().cubes(ground, sky, Material.NETHERRACK.getId(), 0, Shapes.headBall(0.6, 0.4))));
        Phase fall = t.during(0, fallTicks, Ease.IN, (scene, progress) -> {
            Location now = sky.clone().add((ground.getX() - sky.getX()) * progress, -height * progress, 0);
            if (meteor.isSet()) meteor.get().moveTo(now, (float) (progress * 540));
            scene.fx().burst(now, EnumParticle.FLAME, 8, 0.4F, 0.02F);
            scene.fx().burst(now, EnumParticle.SMOKE_LARGE, 4, 0.4F, 0.01F);
        }).named("queda");

        t.after(fall, 0, scene -> {
            if (meteor.isSet()) meteor.get().despawn();
            scene.fx().burst(ground, EnumParticle.EXPLOSION_LARGE, 6, 1.2F, 0F);
            scene.fx().burst(ground, EnumParticle.LAVA, 25, 0.8F, 0F);
            scene.fx().sound(ground, Sound.EXPLODE, 1.5F, 0.7F);
            scene.signal(IMPACT);
        });

        BlockMorph crater = BlockMorph.around(t.blocks(), ground.clone().subtract(0, 1, 0), radius, 1, 0, block -> true);
        Phase burn = t.during(fall.end(), fall.end() + 8, (scene, progress) ->
                crater.spread(progress, block -> new BlockMorph.Look(
                        (block.getX() * 31 + block.getZ() * 17) % 3 == 0 ? Material.COAL_BLOCK : Material.NETHERRACK, 0))).named("cratera");
        t.every(burn.end(), burn.end() + 40, 4, (scene, progress) ->
                scene.fx().burst(ground, EnumParticle.SMOKE_NORMAL, 10, radius / 2F, 0.02F));
        t.during(burn.end() + 40, burn.end() + 60, (scene, progress) -> crater.recede(progress, true)).named("volta");
    }
}
