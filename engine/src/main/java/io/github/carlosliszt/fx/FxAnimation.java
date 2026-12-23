package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.timeline.Timeline;

import java.util.Set;

/**
 * Um efeito da engine. {@link #build} monta a linha do tempo uma vez por execução; quem roda, pausa, acelera e
 * limpa é a {@link FxEngine}.
 *
 * <pre>{@code
 * public void build(Timeline t, FxContext c) {
 *     Phase rise = t.during(0, 20, (scene, p) -> scene.fx().dust(c.anchor().add(0, p * 3, 0), Color.RED));
 *     t.after(rise, 5, scene -> scene.fx().sound(c.anchor(), Sound.LEVEL_UP, 1F, 1F));
 * }
 * }</pre>
 */
public interface FxAnimation {

    /**
     * Id usado no {@code /fx} e no registro, como {@code "bed.meteor"}.
     */
    String id();

    void build(Timeline timeline, FxContext context);

    /**
     * Sinais (qualquer texto, como {@code "meteor.impact"}) que o efeito dispara por conta própria. A engine garante que cada um é disparado
     * uma vez: se a cena acabar ou for interrompida antes, ela dispara os que faltam.
     */
    default Set<String> signals() {
        return Set.of();
    }
}
