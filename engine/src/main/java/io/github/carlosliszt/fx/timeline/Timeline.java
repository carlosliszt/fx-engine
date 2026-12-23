package io.github.carlosliszt.fx.timeline;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import io.github.carlosliszt.fx.render.Effects;
import io.github.carlosliszt.fx.render.FakeBlocks;
import io.github.carlosliszt.fx.FxContext;
import io.github.carlosliszt.fx.FxParams;
import io.github.carlosliszt.fx.Scene;
import io.github.carlosliszt.fx.actor.Actor;
import io.github.carlosliszt.fx.math.Ease;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Montagem de uma cena: quando cada coisa acontece. Todos os tempos são em ticks a partir do início da cena.
 * Atores criados com {@link #spawn} e {@link #blocks()} são removidos sozinhos quando a cena termina.
 */
@RequiredArgsConstructor
public final class Timeline {

    /**
     * Passo de um trecho: {@code progress} vai de quase 0 no primeiro tick até exatamente 1 no último.
     */
    @FunctionalInterface
    public interface Step {
        void run(Scene scene, double progress);
    }

    /**
     * Um trecho registrado. O nome (de {@link Phase#named}) só serve para a depuração.
     */
    @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
    static final class Cue {
        final int from, to, interval;
        final Step step;
        String name;
    }

    private final Scene scene;
    private final List<Cue> cues = new ArrayList<>();
    private int length = -1;

    /**
     * Uma vez, no tick {@code tick}.
     */
    public Phase at(int tick, Consumer<Scene> action) {
        return add(tick, tick + 1, 1, (s, p) -> action.accept(s));
    }

    /**
     * Todo tick de {@code from} (incluso) até {@code to} (excluso).
     */
    public Phase during(int from, int to, Step step) {
        return add(from, to, 1, step);
    }

    /**
     * Todo tick de {@code from} até {@code to}, com o progresso passado pela curva: {@code t.during(0, 20, Ease.OUT,
     * (s, p) -> ...)} recebe {@code p} rápido no começo e devagar no fim, ainda de quase 0 até exatamente 1.
     */
    public Phase during(int from, int to, Ease ease, Step step) {
        return add(from, to, 1, (s, p) -> step.run(s, ease.apply(p)));
    }

    /**
     * A cada {@code interval} ticks entre {@code from} e {@code to}, começando em {@code from}.
     */
    public Phase every(int from, int to, int interval, Step step) {
        return add(from, to, Math.max(1, interval), step);
    }

    /**
     * Uma vez, {@code delay} ticks depois do fim de {@code phase}.
     */
    public Phase after(Phase phase, int delay, Consumer<Scene> action) {
        return at(phase.end() + delay, action);
    }

    /**
     * Dispara um sinal (dos {@code hooks} do contexto) no tick indicado.
     */
    public Phase signal(int tick, String signal) {
        return at(tick, s -> s.signal(signal));
    }

    /**
     * Duração total da cena. Sem isso, ela dura até o fim do último trecho.
     */
    /**
     * Valor com nome guardado na cena (no lugar dos arrays de um elemento), visível no {@code /fx stats}. Pedir o
     * mesmo nome duas vezes devolve o mesmo valor.
     */
    public <T> Ref<T> ref(String name) {
        return scene.ref(name);
    }

    public <T> Ref<T> ref(String name, T initial) {
        Ref<T> ref = scene.ref(name);
        if (!ref.isSet()) ref.set(initial);
        return ref;
    }

    public Timeline length(int ticks) {
        this.length = ticks;
        return this;
    }

    /**
     * A cena não termina sozinha: os atores ficam no mapa até ela ser parada (o mundo da partida descarregar) e
     * aparecem de novo para quem chega perto depois. Para coisas que duram a partida toda, como uma lápide.
     */
    public Timeline persist() {
        scene.persist();
        return length(Integer.MAX_VALUE);
    }

    public <A extends Actor> A spawn(A actor) {
        return scene.track(actor);
    }

    /**
     * Camada de blocos falsos da cena, desfeita no fim.
     */
    public FakeBlocks blocks() {
        return scene.track(scene.fx().fakeBlocks(scene.context().anchor().getWorld()));
    }

    public Effects fx() {
        return scene.fx();
    }

    /**
     * Valores ajustáveis deste efeito no {@code fx.yml}.
     */
    public FxParams params() {
        return scene.params();
    }

    public FxContext context() {
        return scene.context();
    }

    private Phase add(int from, int to, int interval, Step step) {
        if (from < 0 || to <= from) {
            throw new IllegalArgumentException("Trecho inválido: " + from + " -> " + to);
        }
        Cue cue = new Cue(from, to, interval, step);
        cues.add(cue);
        return new Phase(from, to, cue);
    }

    public int length() {
        if (length >= 0) return length;
        int end = 0;
        for (Cue cue : cues) end = Math.max(end, cue.to);
        return end;
    }

    List<Cue> cues() {
        return Collections.unmodifiableList(cues);
    }

    /**
     * Nomes das fases ({@link Phase#named}) que cobrem o tick, na ordem em que foram criadas.
     */
    public List<String> phasesAt(int tick) {
        List<String> names = new ArrayList<>();
        for (Cue cue : cues) {
            if (cue.name != null && tick >= cue.from && tick < cue.to && !names.contains(cue.name)) names.add(cue.name);
        }
        return names;
    }

    /**
     * Roda o que está marcado para este tick.
     */
    public void run(int tick) {
        for (Cue cue : cues) {
            if (tick < cue.from || tick >= cue.to || (tick - cue.from) % cue.interval != 0) continue;
            double progress = (tick - cue.from + 1) / (double) (cue.to - cue.from);
            cue.step.run(scene, Math.min(1, progress));
        }
    }
}
