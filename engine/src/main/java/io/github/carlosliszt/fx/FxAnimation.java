package io.github.carlosliszt.fx;

import io.github.carlosliszt.fx.timeline.Timeline;

import java.util.Collections;
import java.util.Set;

/**
 * Um efeito. {@link #build} monta a linha do tempo a cada execução.
 *
 * <pre>{@code
 * public void build(Timeline t, FxContext c) {
 *     Phase rise = t.during(0, 20, (scene, p) -> scene.fx().dust(c.anchor().add(0, p * 3, 0), Color.RED));
 *     t.after(rise, 5, scene -> scene.fx().sound(c.anchor(), FxSound.LEVEL_UP, 1F, 1F));
 * }
 * }</pre>
 */
public interface FxAnimation {

    /**
     * Id do efeito, como {@code "meteor"}.
     */
    String id();

    void build(Timeline timeline, FxContext context);

    /**
     * Sinais que o efeito dispara. Os que faltarem são disparados quando a cena termina.
     */
    default Set<String> signals() {
        return Collections.emptySet();
    }
}
